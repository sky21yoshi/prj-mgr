[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-14: チケット CSV インポート 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | SCR-14 |
| 画面名 | チケット CSV インポート |
| URL・HTTP メソッド | `GET /issues/import`（フォーム表示） / `POST /issues/import`（インポート実行） / `GET /issues/import/template`（テンプレート CSV ダウンロード） |
| テンプレートパス | `frontend/src/main/resources/templates/issues/import.html` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.IssueController`（`importForm`, `downloadImportTemplate`, `importCsv`）<br>補助サービス: `org.parfait.prjmgr.frontend.service.IssueCsvCodec` |
| 認証・権限要件 | ログイン必須（JWT セッション認証）。取り込み実行時は各行の種別に応じて、新規作成行のプロジェクトに対する `ISSUE_CREATE` 権限、既存更新行のプロジェクトに対する `ISSUE_EDIT` 権限、および親チケット変更・設定時は親チケット所属プロジェクトの `ISSUE_EDIT` 権限が必要。 |
| 概要 | UTF-8（BOM あり／なし両対応）の CSV ファイルをアップロードし、最大 500 行・最大 5 MB のチケットを All-or-Nothing 方式で一括新規作成または新規作成＋既存更新（UPSERT）する画面。テンプレート CSV のダウンロードと列仕様リファレンスを提供する。 |

---

## 2. レイアウト構成

![SCR-14: チケット CSV インポート 詳細設計書](images/SCR-14_issues_import.png)

### 主要セクション解説

1. **アラート・エラー詳細エリア**:
   - 1 件でも行単位のバリデーションエラーや権限エラーが発生した場合、All-or-Nothing で全行ロールバックされ、行番号・列名付きのエラー一覧（`errorDetails`）を表示する。
2. **CSV インポートフォームカード**:
   - ヘッダー右上に `テンプレートCSVをダウンロード` と `チケット一覧へ戻る` ボタンを配置。
   - `multipart/form-data` 形式で CSV ファイル・デフォルトプロジェクト・取り込みモードを送信する。
3. **取り込み結果サマリーカード（条件付き表示）**:
   - インポート成功時（`importResult != null`）のみ表示。合計・新規作成・更新件数と、作成／更新されたチケットの一覧（詳細画面へのリンク付き）を表示する。
4. **CSV 列仕様カード**:
   - 対応する 15 列の日本語ヘッダー・英語キー別名・新規時の必須可否・フォーマット仕様および UPSERT 時の部分更新ルール（列あり空欄＝クリア、列なし＝既存値維持、所属プロジェクト変更不可）を常時表示する。

---

## 3. 項目定義

### 画面入力項目

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| CSV ファイル | `name="file"` / `id="csv-file"` | file | 必須 | なし | `accept=".csv,text/csv"`、`required`。拡張子 `.csv`（大文字小文字無視）、最大 **5 MB**（`5 * 1024 * 1024` バイト）、最大 **500 行**（空行除外）、厳格な UTF-8（BOM あり／なし両対応）、RFC 4180 準拠（ダブルクォート閉じ検証） | 数式インジェクション対策の往復互換として、先頭が `'=` / `'+` / `'-` / `'@` のテキストセルは先頭の `'` 1 文字を自動復元 |
| デフォルトプロジェクト | `name="defaultProjectId"` / `id="csv-default-project"` | select | 任意 | クエリ `projectId`（未指定時は `""`） | 閲覧可能なプロジェクト ID | `projects` を `プロジェクト名 (識別子)` 形式で表示。CSV の「プロジェクト」列が空欄の新規行に適用 |
| 取り込みモード | `name="mode"` | radio | 必須 | `CREATE_ONLY` | `CREATE_ONLY`（新規作成のみ）または `UPSERT`（新規作成および既存チケット更新）。それ以外の値は `CREATE_ONLY` に正規化 | 再表示時は選択状態を維持 |

### CSV 列仕様（15 列＋エクスポート互換 3 列）

| 日本語ヘッダー | 英語キー（別名・小文字正規化対応） | 正規化キー | 必須（新規） | 入力制約・UPSERT 時の挙動 |
| :--- | :--- | :--- | :--- | :--- |
| `ID` | `id`, `issue_id` | `id` | 任意 | `UPSERT` 時のみ解釈（空欄＝新規、正の整数＝既存更新）。同一 CSV 内での更新 ID 重複はエラー |
| `プロジェクト` | `project`, `project_identifier` | `project` | 必須（※） | プロジェクト識別子。新規時空欄は画面のデフォルトプロジェクト適用。既存更新時は所属プロジェクト変更不可 |
| `トラッカー` | `tracker`, `tracker_name` | `tracker` | 必須 | 登録済みトラッカー名。更新時に列あり空欄はエラー |
| `ステータス` | `status`, `status_name` | `status` | 任意 | 登録済みステータス名（新規省略時は既定の未クローズステータス）。更新時に列あり空欄はエラー。**子持ち親は更新スキップ** |
| `優先度` | `priority`, `priority_name` | `priority` | 任意 | 登録済み優先度名（新規省略時は既定優先度）。更新時に列あり空欄はエラー |
| `題名` | `subject`, `title` | `subject` | 必須 | 255 文字以内。更新時に列あり空欄はエラー |
| `説明` | `description` | `description` | 任意 | マークダウン・複数行改行可（ダブルクォート囲み）。更新時に列あり空欄＝クリア、列なし＝維持 |
| `担当者` | `assignee`, `assignee_username` | `assignee` | 任意 | 登録済みユーザー名（`username`）。同一行で `担当グループ` と同時指定はエラー。片方のみ指定時は反対側を自動クリア |
| `担当グループ` | `assignee_group`, `group` | `assigneeGroup` | 任意 | 登録済みグループ名。`担当者` と完全排他 |
| `対象バージョン` | `version`, `version_name` | `version` | 任意 | 対象プロジェクト内のバージョン名 |
| `親チケットID` | `parent_id`, `parent` | `parentId` | 任意 | 既存チケットの正の整数 ID。自分自身の指定は不可。設定／変更時は親チケット所属プロジェクトの `ISSUE_EDIT` 権限が必要 |
| `開始予定日` | `start_date`, `planned_start_date` | `startDate` | 任意 | `YYYY-MM-DD` 形式。期日以前であること |
| `期日` | `due_date` | `dueDate` | 任意 | `YYYY-MM-DD` 形式。開始予定日以降であること |
| `開始日` | `actual_start_date` | `actualStartDate` | 任意 | `YYYY-MM-DD` 形式。完了日以前であること（新規・却下以外で未設定時は当日自動入力、未来日は未入力扱い） |
| `完了日` | `actual_end_date`, `completed_date` | `actualEndDate` | 任意 | `YYYY-MM-DD` 形式。開始日以降であること（完了遷移時は当日自動入力／再完了時上書き、未来日は未入力扱い） |
| `予定工数` | `estimated_hours` | `estimatedHours` | 任意 | 0 以上の数値。**子持ち親は更新スキップ** |
| `進捗率` | `done_ratio` | `doneRatio` | 任意 | 0〜100 の整数（新規省略時は 0）。更新時に列あり空欄はエラー。**子持ち親は更新スキップ** |

> 備考: エクスポート CSV をそのまま再インポートできるよう、`作成者`（`author` / `author_username`）、`作成日時`（`created_at`）、`更新日時`（`updated_at`）ヘッダーも `IssueCsvCodec` で認識されるが、取り込みデータとしては無視される。

---

## 4. ボタン・イベント・画面動作

| 要素 / イベント | トリガー | 処理フロー・JS 動作 | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- |
| 画面初期表示 | `GET /issues/import?projectId=...` | セッション検証後、プロジェクト一覧を取得し、`defaultProjectId=projectId`、`mode="CREATE_ONLY"` で画面を表示する。 | `issues/import` |
| 「テンプレートCSVをダウンロード」ボタン | `GET /issues/import/template?projectId=...` | プロジェクト一覧から `projectId` に一致するプロジェクト識別子（未指定・不一致時は先頭プロジェクト、なければ `demo-project`）を選択し、`IssueCsvCodec.encodeTemplate()` で日本語ヘッダー 15 列＋サンプル 1 行の **UTF-8 BOM 付き CSV** を生成してダウンロード返却する。 | ファイルダウンロード（`issues-import-template.csv`, `text/csv;charset=UTF-8`） |
| 「チケット一覧へ戻る」ボタン | クリック | チケット一覧画面へ遷移する。 | `/issues`（SCR-09） |
| 「CSV をインポート」ボタン | フォーム送信（`POST /issues/import`） | 1. モード正規化・画面共通モデル設定。<br>2. Frontend 事前検証: ファイル未選択・拡張子 `.csv` 以外・5 MB 超過をチェック。<br>3. `IssueCsvCodec.parseImport(bytes)` で UTF-8 厳格デコード・BOM 除去・RFC 4180 パース・日英ヘッダー解決・空行スキップ・500 行上限チェック・数式復元を実施。<br>4. `POST /api/issues/import` を呼び出す。<br>5. 成功時は `importResult` と `successMessage` をモデルへ設定し同画面を再表示。<br>6. 失敗時は `errorMessage`（および `BackendApiException` の `errorDetails`）を設定し同画面を再表示。 | `issues/import`（同画面再表示・JS 制御なし） |
| 取り込み結果の「題名」リンク | クリック | 取り込まれたチケットの詳細画面へ遷移する。 | `/issues/{id}`（SCR-10） |

---

## 5. 連携 API・データ入出力

### 初期表示・テンプレートダウンロード時

| メソッド | エンドポイント | 用途・主要パラメータ | 主要レスポンス項目 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/projects` | デフォルトプロジェクト選択肢およびテンプレート CSV のサンプルプロジェクト識別子取得 | `id`, `name`, `identifier` |

### CSV インポート実行時

| メソッド | エンドポイント | リクエストボディ（`IssueCsvImportRequest`） | レスポンスボディ（`IssueCsvImportResponseDto`） |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/issues/import` | `mode`（`"CREATE_ONLY"` / `"UPSERT"`）, `defaultProjectId`（`Long`, 任意）, `presentColumns`（`Set<String>`: CSV ヘッダーに存在した正規化列名集合）, `rows`（`List<IssueCsvImportRowDto>`: `rowNumber`, `id`, `projectIdentifier`, `trackerName`, `statusName`, `priorityName`, `subject`, `description`, `assigneeUsername`, `assigneeGroupName`, `versionName`, `parentId`, `startDate`, `dueDate`, `estimatedHours`, `doneRatio`） | `totalCount`, `createdCount`, `updatedCount`, `issues`（`List<IssueDto>`） |

> **Backend 側処理の特徴**:
> - **All-or-Nothing**: 全行の権限・マスタ参照・日付整合性・担当者排他・ID 重複を検証し、1 件でもエラーがあれば `BulkValidationException`（HTTP 400）を送出して全行ロールバックする。
> - **子持ち親 3 項目保護**: `UPSERT` の既存更新行で対象チケットに子チケットが存在する場合（`hasChildren == true`）、`status`・`estimatedHours`・`doneRatio` の更新と履歴記録をスキップする。
> - **変更履歴・ロールアップ**: 更新行で差分がある場合は `issue_journals` を記録。全行保存後に影響を受けた親チケット（旧親・新親）の祖先ロールアップを再計算する。

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システム挙動 | メッセージ / 遷移先 |
| :--- | :--- | :--- | :--- |
| ファイル未選択／空ファイル | `file == null \|\| file.isEmpty()` または 0 バイト | Frontend で検知し同画面再表示 | `アップロードするCSVファイルを選択してください。` / `CSVファイルが空です。` |
| 拡張子不正 | ファイル名が `.csv` で終わらない | Frontend で検知し同画面再表示 | `CSV形式（.csv）のファイルをアップロードしてください。` |
| ファイルサイズ超過（5 MB 超） | 5 MB 超過のファイル送信 | Spring の `MaxUploadSizeExceededException` 発生時は `FrontendExceptionHandler` がリダイレクト。通過時は Controller / `IssueCsvCodec` で検知し同画面再表示 | `アップロード可能なファイルサイズ上限（5MB）を超えています。`（`/issues/import` へリダイレクト） / `CSVファイルのサイズが上限（5MB）を超えています。` |
| 文字コード不正 | UTF-8 として不正なバイト列を含む（Shift_JIS 等） | `IssueCsvCodec.decodeStrictUtf8()` で検知し同画面再表示 | `CSVファイルの文字コードが不正です。UTF-8（BOMあり／なし）で保存して再アップロードしてください。` |
| CSV 構文・ヘッダー・行数エラー | ヘッダー認識不可、データ行 0 件、空行を除く 500 行超過、ダブルクォート未閉じ | `IssueCsvCodec.parseImport()` が `IllegalArgumentException` を送出し同画面再表示 | 例: `認識できる列ヘッダーが見つかりません。テンプレートCSVの列名を確認してください。` / `ヘッダー行のみでデータ行が存在しません。` / `CSVのデータ行数が上限（500行）を超えています。` / `行N: ダブルクォートが閉じられていません。CSV形式を確認してください。` |
| 行単位バリデーション・権限エラー（All-or-Nothing） | 必須欠落、存在しないマスタ／ユーザー／グループ／バージョン／チケット、開始日 > 期日、担当者・グループ同時指定、更新 ID 重複、所属プロジェクト変更、`ISSUE_CREATE`/`ISSUE_EDIT` 権限不足 | Backend が全行分のエラーを収集して `400` 返却（全行ロールバック）。画面上部に `errorDetails` リストを表示 | `CSVインポートの内容に誤りがあります` ＋ `行N [列名]: ...` 形式の詳細一覧 |
| 親チケット権限不足（403） | 新規または親変更で指定した親チケットの所属プロジェクトに `ISSUE_EDIT` 権限がない | Backend が `AccessDeniedException`（`403`）を送出し全行ロールバック。同画面にエラー表示 | Backend のアクセス拒否メッセージ |
| セッション切れ / 未認証（401） | セッション未認証または JWT 期限切れ | `FrontendExceptionHandler` がセッションを破棄してログイン画面へリダイレクト（`POST` 実行時の API 401 は `catch` で同画面表示となる場合あり） | `ログインしてください。` / `セッションが切れました。再度ログインしてください。` → `/login` |
| 成功時メッセージ | 取り込み正常完了 | 同画面に成功アラートと「取り込み結果サマリー」カードを表示 | `N 件のチケットを取り込みました（新規作成: X 件 / 更新: Y 件）。` |
