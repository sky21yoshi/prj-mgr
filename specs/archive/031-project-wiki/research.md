# Research & Technical Decisions: Wiki（ドキュメント・議事録管理）の実装

**Date**: 2026-12-24
**Feature**: [spec.md](spec.md)

## 1. 権限モデルの既存ロール再利用

- **Decision**: 新規権限マスタを追加せず、既存プロジェクトロール権限へマッピングする（閲覧: `requireProjectView`、作成・編集・復元: `ISSUE_EDIT`、削除: `ISSUE_DELETE` または `PROJECT_MANAGE`、いずれもシステム管理者は許可）。
- **Rationale**: 明確化セッション Q1 の決定に準拠。既存 `DML/01_initial_data.sql` や稼働中 DB のロール定義を破壊せず、「管理者＝作成/編集/削除可」「開発者＝作成/編集可」「閲覧者＝閲覧のみ」の直感的な権限境界を実現できる。
- **Alternatives considered**: `WIKI_EDIT` / `WIKI_DELETE` を新規定義して既存ロールへ付与する案（既存 DB の JSONB 権限配列書き換えマイグレーションが煩雑なため却下）。

## 2. 階層構造・循環参照検証・子ページ保護

- **Decision**: `wiki_pages.parent_id` による自己参照外部キー（`ON DELETE SET NULL`）を採用し、サービス層でも更新時に祖先チェーンを辿る循環参照検証、削除時に `clearParentReference(pageId)` による明示的な親解除を実行する。
- **Rationale**: プロジェクト単位の Wiki ページ数は数百件規模であり、一覧取得時に一括ロードしてメモリ上で DFS による階層ツリー順（深さ `depth` 付き）へ整列すれば、DB 依存の再帰 CTE なしで PostgreSQL 18 と H2 テストの双方で完全に同一動作し、N+1 クエリも発生しない。
- **Alternatives considered**: PostgreSQL 固有の再帰 CTE クエリ（H2 互換性テストの保守コスト増のため却下）。

## 3. 行単位差分比較（Diff）アルゴリズム

- **Decision**: 外部ライブラリを追加せず、標準 Java の動的計画法（LCS: Longest Common Subsequence）による行単位差分計算サービス `WikiDiffService` を実装する。
- **Rationale**: 依存関係を増やさず、Checkstyle・Spotless・テスト実行の安定性を保ちつつ、`EQUAL` / `ADDED` / `REMOVED` と元行番号・先行番号を正確に算出できる。大規模ドキュメント（例: 2,000 行超）に対してもメモリ上限ガードを設けて安全に動作させる。
- **Alternatives considered**: `java-diff-utils` 等の外部依存追加（Pom 依存追加コストとライセンス確認を省けるため不要）。

## 4. `[[ページタイトル]]` Wiki リンク解決と XSS 防御

- **Decision**: Frontend に `WikiLinkPreprocessor` を設け、コードフェンス（```` ``` ````）およびインラインコード（`` `...` ``）の外部にある `[[タイトル]]` を抽出し、同一プロジェクト内のページ一覧（タイトル→ID マップ）で解決して標準マークダウンリンク `[タイトル](/projects/{projectId}/wiki/{pageId})`（未作成時は `[タイトル](/projects/{projectId}/wiki/new?title={encoded})`）へ変換したうえで、既存の `MarkdownRenderer.render(...)` へ渡す。
- **Rationale**: 最終出力が必ず既存の CommonMark パーサー＋Jsoup 許可リストサニタイザーを通過するため、`[[<script>...]]` や悪意ある URL が混入しても XSS を完全に遮断できる。
- **Alternatives considered**: HTML 描画後の文字列置換（タグ破壊や XSS バイパスリスクが高いため却下）。

## 5. 同時編集保護（楽観ロック）と変更なし保存

- **Decision**: `wiki_pages.version`（整数、初期値 1）を業務版番号兼楽観ロックトークンとして扱い、更新リクエストの `expectedVersion` と DB 上の現在 `version` が不一致の場合は `409 Conflict`（`ConflictException`）を返却する。タイトル・本文・親ページがいずれも未変更の場合は新版を作成せず `unchanged = true` を返す。
- **Rationale**: 明確化セッション Q3 および FR-008 に完全一致。JPA `@Version` の内部例外だけでなく業務ロジック上で明確な日本語メッセージ付き `409 Conflict` を制御でき、変更なし保存時の不要なバージョン増加も防げる。
- **Alternatives considered**: 楽観ロックなしの後勝ち保存（無言上書き防止要件に違反するため却下）。

## 6. 活動タイムライン（`ActivityService`）連携

- **Decision**: `ActivityService` に 5 つ目のイベント種別 `WIKI_UPDATED`（ラベル「Wiki更新」）を追加し、`wiki_page_revisions` から指定期間・閲覧可能プロジェクト内のリビジョンを取得してタイムラインへ統合する。`targetId` には `wikiPage.id`、`title` には `<ページタイトル> (v<版番号>)`、`summary` には変更コメント（未入力時は本文先頭抜粋）を設定する。
- **Rationale**: 既存の 4 種別（`ISSUE_CREATED`, `ISSUE_UPDATED`, `TIME_ENTRY`, `COMMIT`）と同じ動的集約アーキテクチャに自然に統合でき、既存の検索条件保存（`SearchFilterSessionStore`）や権限フィルタリングとも完全に整合する。
- **Alternatives considered**: 別の監査テーブル新設（既存 `ActivityService` の設計思想に反するため却下）。
