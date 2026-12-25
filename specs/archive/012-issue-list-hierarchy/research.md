# Research: チケット一覧の親子チケット階層表示改善

**Feature**: `012-issue-list-hierarchy` | **Date**: 2026-12-11

## Decision 1: 階層並べ替えの実行層と API 後方互換設計

- **Decision**: バックエンドの既存エンドポイント `GET /api/issues` にオプショナルなクエリパラメータ `hierarchical`（`Boolean`、既定値 `false`）を追加し、`hierarchical=true` 指定時のみフィルタ結果全体に対して親子階層ソートおよび `depth`（表示階層深さ）付与を行ったうえでページング（`PageImpl`）を返す。チケット一覧画面（`frontend` の `IssueController.list`）からのみ `hierarchical=true` を送信し、ダッシュボード「最近のチケット」（`HomeController.index`）など既存呼び出し元は既定のフラット表示を維持する。
- **Rationale**:
  - FR-004 により「フィルタ結果全体に対して親子階層順へ並べ替えたうえで 1 ページ 20 件のページングを適用」する必要があるため、1 ページ分しか受け取らないフロントエンド側では正確な階層ページングを実現できない。
  - `hierarchical` をオプトイン（既定 `false`）にすることで、ダッシュボード等の既存画面や外部 API クライアントに対する後方互換性を完全に保てる（Constitution Principle I / V）。
- **Alternatives considered**:
  - **フロントエンド側で全件取得して並べ替え**: 全件取得用の別 API や大量データ転送が発生し、ページング責務が画面層へ漏れるため却下。
  - **PostgreSQL の再帰 CTE（`WITH RECURSIVE`）で DB 側ソート**: 既存の動的 `Specification<Issue>`（閲覧権限＋10 種以上の任意フィルタ条件）をネイティブ SQL へ二重実装する必要があり、保守性低下および H2 テスト環境との SQL 方言差異リスクが高いため却下。

## Decision 2: ツリー構築・並び替えおよび循環参照対策アルゴリズム

- **Decision**: バックエンド（`IssueService`）において以下の決定論的アルゴリズムを採用する。
  1. 既存の動的 `Specification<Issue>`（閲覧権限＋全検索条件）を用い、`Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"))` で一致チケット全件を取得する。
  2. 一致チケット ID 集合（`matchedIds`）と、`parentId -> List<Issue>` の子リストマップを構築する（取得順のまま追加するため、同一親配下の兄弟チケットも自動的に `updatedAt DESC, id DESC` となる）。
  3. ルート候補（`parent == null`、または `!matchedIds.contains(parentId)`、または `parentId.equals(id)` の自己参照）を取得順（`updatedAt DESC, id DESC`）で走査し、`visited` 集合で訪問管理しながら深さ優先探索（DFS）で「親（depth=0）→ 子（depth=1）→ 孫（depth=2）…」を結果リストへ追加する。
  4. 循環参照（例：`A -> B -> A` のような閉路のみで構成される孤立成分）によりステップ 3 で未訪問のチケットが残った場合、取得順で未訪問チケットを `depth = 0` の起点として追加 DFS 走査を行い、全件を漏れなく 1 回ずつ結果リストへ格納する。
  5. 結果リスト全体に対し `pageable.getOffset()` と `pageable.getPageSize()` で部分リストを切り出し、`PageImpl<IssueResponse>` として返却する。
- **Rationale**:
  - 時間計算量は $O(N \log N)$（DB ソート）+ $O(N)$（ツリー構築・DFS）であり、通常のプロジェクト管理規模（数百〜数千チケット）で十分に高速。
  - FR-004（全件階層化後ページング）、FR-005（親が条件外の子は `depth=0` のトップレベル扱い）、FR-006（全階層で更新日時降順・同値時 ID 降順）、FR-008（循環参照・権限外親でも重複・欠落・無限ループ 0 件）をすべて単一の明確なロジックで満たせる。
- **Alternatives considered**:
  - **再帰メソッドのみによる DFS**: 極端に深い階層でのスタックオーバーフローを避けるため、明示的スタックまたは深さ管理付き探索とする方が安全（本システムでは循環防止済みであり、反復 DFS でも再帰でも可だが、明示的スタックによる反復 DFS を採用すれば深さ耐性も完全）。

## Decision 3: `IssueResponse` / `IssueDto` への `depth` フィールド追加と互換性維持

- **Decision**:
  - Backend の `IssueResponse` record 末尾に `int depth` フィールドを追加する。既存ファクトリ `IssueResponse.from(Issue)` は `depth = 0` を設定し、階層表示用に `IssueResponse.from(Issue, int depth)` を追加する。
  - Frontend の `ApiDtos.IssueDto` record 末尾に `int depth` フィールドを追加し、既存 27 引数コンストラクタ（`depth = 0` を委譲する非正規コンストラクタ）を維持することで、既存テストコードへの波及を最小限に抑える。
- **Rationale**:
  - JSON レスポンスに `"depth": 0` のような数値フィールドが 1 つ増えるだけであり、既存の全フィールド名・型・意味は一切変更されない。
  - Jackson は新規フィールド追加に対して前方・後方互換性が高く、`@JsonIgnoreProperties(ignoreUnknown = true)` 等の既存設定とも自然に整合する。
- **Alternatives considered**:
  - **別 DTO（`HierarchicalIssueResponse`）を新設**: コントローラ・クライアント・テンプレートが二重管理になり、Constitution Principle V（既存資産の再利用・最小変更）に反するため却下。

## Decision 4: フロントエンドのインデント表現と視覚上限

- **Decision**:
  - チケット一覧画面（`issues/list.html`）の題名列において、`depth > 0` の行に `issue-row-child` クラスと `data-depth` 属性を付与し、視覚インデント段数は最大 5 段（`Math.min(depth, 5)`）を上限として `1.25rem` 単位の左余白（最大 `6.25rem`）を設定する。
  - `depth > 0` の題名リンク直前に階層インジケータ記号（`└`、装飾要素として `aria-hidden="true"`）を控えめな色（`var(--muted)`）で表示する。
  - ページ跨ぎで親が前ページにある場合も、FR-004 明確化結果に従い親チケット ID 等の補助ラベルは追加せず、元の `depth` に応じたインデントと `└` 記号のみを維持する。
- **Rationale**:
  - 既存テーブルのチェックボックス列・一括選択 JS（`issue-list-selection.js`）・レスポンシブ幅を一切壊さず、最小限の HTML/CSS 追加で親子関係を一目で識別できる（SC-001, FR-002, FR-003, FR-007）。
- **Alternatives considered**:
  - **全角スペースや文字反復によるインデント**: フォント幅依存で位置が揃わず、題名コピー時にも不要文字が混入するため CSS ベースのインデントを採用。
