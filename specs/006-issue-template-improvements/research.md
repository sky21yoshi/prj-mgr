# Research: チケットテンプレートの改善

## 1. 一括起票 API の拡張方針と後方互換性

- **Decision**: 既存の `POST /api/issue-templates/{id}/bulk-create`（`BulkIssueCreateRequest`）を拡張し、任意フィールドとして `createParentChildSet`（Boolean）、`variables`（`Map<String, String>`）、`items`（`List<BulkIssueItemOverride>`）を追加する。
- **Rationale**:
  - `items` や `variables` が `null` の場合は従来通り「テンプレートの全明細を既定値で一括起票する」動作を維持できるため、既存の結合テストや API 利用者との後方互換性を完全に保てる。
  - 明細行の指定は `templateItemId` をキーとして持ち、`included`（起票対象フラグ）、`subject`（上書き題名）、`assigneeId`（上書き担当者）、`estimatedHours`（上書き予定工数）を受け取る。
- **Alternatives considered**:
  - 別エンドポイント（`/bulk-create-v2` 等）を新設する案 → フロントエンド・バックエンド双方で二重管理になり、Constitution V（シンプルさ）に反するため不採用。

## 2. プレースホルダー変数（`{{変数名}}`）の検出・置換仕様

- **Decision**:
  - 変数検出パターンは `\{\{\s*([^\s{}]+)\s*\}\}`（`{{` と `}}` の間に空白・波括弧を含まない 1 文字以上の変数名）とし、出現順（重複排除）で抽出する。
  - フロントエンドではテンプレート選択時に明細の `subject` および `description` から変数を抽出して入力欄を動的生成し、入力に合わせてプレビュー（および単発起票フォームの題名・説明）をリアルタイム更新する。
  - プレビュー行の題名をユーザーが直接手動編集した後は、その行の自動上書きと競合しないよう「手動編集済みフラグ」または再展開ボタン（あるいは未編集行のみ自動反映）で制御し、フォーム送信時には展開済み文字列をそのまま送る。さらにバックエンド側でも `variables` マップが渡された場合は未展開の `{{変数名}}` が残っていれば置換（未指定・空値なら `""` に置換）する安全策を持たせる。
  - 単発起票（`/issues/new`）では、変数入力欄の値をフォームの `subject` / `description` にリアルタイム展開した状態で `POST /issues` へ送信するため、単発起票 API 側の変更は不要。
- **Rationale**:
  - フロントエンドでの即時フィードバック（入力結果の確認）と、バックエンドでの確実な空文字置換（未入力時 `""` 置換）の両方を担保できる。
- **Alternatives considered**:
  - バックエンド専用 API でプレビュー展開結果を都度取得する案 → 入力のたびに HTTP 通信が発生し操作感が重くなるため、フロントエンド側での即時展開＋送信時フォールバックを採用。

## 3. 親子セット同時起票（`createParentChildSet`）の挙動

- **Decision**:
  - 有効（`included == true`）な明細が 1 件以上あることを検証（0 件の場合は `400 Bad Request` / `IllegalArgumentException`）。
  - `createParentChildSet == true` の場合：
    - 1 件目のチケットを作成する際、`parentId` にはリクエスト共通の `request.parentId()`（未指定なら `null`）を設定する。
    - 2 件目以降のチケットを作成する際、`parentId` には「1 件目で作成されたチケットの ID」を設定する。
  - `createParentChildSet == false`（既定）の場合：
    - 全明細の `parentId` に `request.parentId()` を設定する（従来通り）。
- **Rationale**:
  - 明確化セッション（Q4: Option A）の決定に完全一致し、大項目チケット配下への親子セットぶら下げと、単独の親子セット作成の両方を 1 つのシンプルな分岐で実現できる。

## 4. 通常の新規チケット起票画面（`/issues/new`）でのテンプレート適用

- **Decision**:
  - `IssueController.newForm` で、選択中プロジェクトに対して利用可能な有効テンプレート一覧（`apiClient.listIssueTemplates(token, selectedProjectId, true)`）をモデルへ渡す。
  - `issues/form.html` ではテンプレート一覧データを安全な JSON（または `data-*` / `<script th:inline="javascript">`）として埋め込み、上部の「テンプレートから入力」セレクトボックス変更時に、先頭（1件目）の明細から `trackerId`, `statusId`, `priorityId`, `subject`, `description`, `estimatedHours` をフォーム各欄へ自動セットする。
  - プロジェクト変更時は `?projectId=...` へ再遷移して対象プロジェクトの有効テンプレート一覧を再取得する（未入力項目リセット確認またはシンプル再読込）。
- **Rationale**:
  - 追加の Ajax エンドポイントをフロントエンドに増やさずに済み、テンプレート選択から 1 クリック未満の即時反映が可能。

## 5. テンプレート登録・編集・複製の UI/UX 設計

- **Decision**:
  - **複数行説明**: `issue-templates/form.html` の明細テーブル内 `itemDescription` を `<input type="text">` から `<textarea rows="2">` へ変更する。`IssueTemplateItem.description` は JPA `@Column(columnDefinition = "TEXT")`（または文字列型）であり、すでに改行保存に対応している。
  - **明細行の上下移動**: `issue-templates/form.html` の各明細行に「↑」「↓」ボタンを追加し、DOM 上の `<tr>` 要素を前後と入れ替える JS 関数を実装する。送信時は配列順（`itemTrackerId`, `itemSubject` 等）のままバックエンドへ送られ、`displayOrder`（1, 2, 3...）として保存される。
  - **複製して新規作成**: `issue-templates/list.html` に「複製して新規作成」リンク（`GET /issue-templates/new?copyFrom={id}`）を追加する。`IssueTemplateController.newForm` で `copyFrom` が指定された場合、`apiClient.getIssueTemplate(token, copyFrom)` を取得し、テンプレート名に ` (コピー)` を付与・`id` は `null`（新規作成扱い）としてフォームを初期表示する。一般ユーザーが全プロジェクト共通テンプレート（`projectId == null`）を複製する場合は、選択プロジェクトを空にせず編集可能な先頭プロジェクト（または `selectedProjectId`）へフォールバックし、全プロジェクト共通オプションはシステム管理者のみ選択可とする。
- **Rationale**:
  - 明確化セッション（Q3: Option A）の通り、保存前に名前・プロジェクト・明細を確認・修正でき、不要な仮データが DB に残らない。
