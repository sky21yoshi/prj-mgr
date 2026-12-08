# Research: チケット一括編集・CSVエクスポート／インポート機能

**Feature**: `009-issue-bulk-edit-csv` | **Date**: 2026-12-08

## 1. Frontend ↔ Backend 間の通信方式（CSV 入出力の責務分担）

- **Decision**:
  - **一括編集**: `POST /api/issues/bulk-edit`（`application/json`）でバックエンドへ送信し、バックエンドが `@Transactional` で全件検証・更新・履歴記録を行う。
  - **CSV エクスポート**: バックエンドは `POST /api/issues/export`（`application/json`）で選択チケット ID 群を受け取り、権限検証済みのエクスポート用 JSON 配列（プロジェクト識別子・ユーザー名等の解決済み属性を含む）を返却する。フロントエンドが UTF-8 BOM 付き RFC 4180 CSV へ変換し、`text/csv; charset=UTF-8` でブラウザへダウンロード応答する。
  - **CSV インポート**: フロントエンドが `multipart/form-data` でアップロードファイルを受信し、文字コード（UTF-8 BOM あり／なし）・ファイルサイズ（5 MB）・データ行数（500 行）・RFC 4180 パース・日英ヘッダー解決・数式インジェクション接頭辞 `'` の復元を行ったうえで、構造化 JSON としてバックエンドの `POST /api/issues/import`（`application/json`）へ送信する。バックエンドが `@Transactional` でマスタ解決・権限確認・整合性検証・一括作成／更新・履歴記録を行う。
- **Rationale**:
  - プロジェクト憲法（Constitution Principle I）の「`frontend` と `backend` 間の通信は REST API（`application/json`、UTF-8）のみで行う（MUST）」を厳守できる。
  - 既存の `BackendApiClient`（`RestClient` + `RestClientLoggingInterceptor` + `ErrorResponse` 共通例外処理）をそのまま再利用できる。
  - トランザクション境界（All-or-Nothing）と権限・マスタ検証をバックエンドのサービス層に集約しつつ、ファイル入出力・HTTP ダウンロードヘッダー制御をフロントエンド Web 層へ綺麗に分離できる。
- **Alternatives considered**:
  - バックエンドが直接 `text/csv` や `multipart/form-data` を扱う案：Constitution Principle I の `application/json` 限定規約に抵触し、`RestClientLoggingInterceptor` のログ出力や `BackendApiClient` のエラー解析もバイナリ／マルチパート対応へ改修が必要になるため不採用。

## 2. CSV パース／生成ライブラリ選定

- **Decision**: 外部ライブラリを追加せず、Java 21 標準ライブラリのみで厳密な RFC 4180 準拠の CSV コーデック（`IssueCsvCodec`）を `frontend` に実装する。
- **Rationale**:
  - RFC 4180（ダブルクォート囲み、クォート内カンマ・改行、`""` エスケープ、CRLF/LF 両対応、UTF-8 BOM 付与／除去）および数式インジェクション対策（エクスポート時 `=`, `+`, `-`, `@` 先頭に `'` 付与、インポート時 `'=`, `'+`, `'-`, `'@` 先頭の `'` を 1 文字除去）は、ステートマシンとして約 120〜150 行で簡潔かつ完全に実装でき、単体テストで全エッジケースを網羅検証できる。
  - `pom.xml` に新規サードパーティ依存を追加しないため、オフライン環境・Docker ビルドでの再現性と Constitution Principle V（最小変更）を最大化できる。
- **Alternatives considered**:
  - `org.apache.commons:commons-csv` の追加：実績あるライブラリだが、数式インジェクションのカスタムルールや BOM・ヘッダー別名解決はいずれにせよ独自層が必要であり、依存追加コストに見合わないため不採用。

## 3. 一括編集の画面遷移・UI 設計と任意項目の「変更しない / 更新 / クリア」表現

- **Decision**:
  - チケット一覧画面（`/issues`）に全選択・個別選択チェックボックスと、選択件数表示付きのアクションバー（「一括編集」「CSVエクスポート」ボタン、未選択時は無効化）、およびヘッダーの「CSVインポート」ボタンを配置する。
  - 「一括編集」は専用画面 `GET /issues/bulk-edit?issueIds=...`（および `POST /issues/bulk-edit`）として実装し、既存の `/issues/bulk-new` や `/issues/{id}/edit` と統一された SSR（Thymeleaf）UX を提供する。
  - 各編集項目は「変更しない（`KEEP`）」「値を指定（`SET`）」「クリア（`CLEAR`、任意項目のみ）」を明確に表現できる JSON 構造（各フィールドごとに操作指定または `clear*` ブール値＋値フィールド）でバックエンドへ送信する。
  - 選択されたチケットがすべて同一プロジェクトに属する場合のみ「対象バージョン」の選択・変更を許可し、複数プロジェクトが混在する場合は対象バージョンの変更 UI を無効化（説明メッセージ表示）する。バックエンド側でも対象バージョン指定時は全対象チケットの所属プロジェクトとバージョンの所属プロジェクト一致を検証する。
- **Rationale**:
  - 「変更しない」と「未設定にクリア（`null`）」を HTTP フォーム送信・JSON 契約の双方で曖昧さなく区別できる。
  - 複数プロジェクト混在時に別プロジェクトのバージョンが誤設定されるデータ不整合を UI とバックエンドの二重で防止できる。
- **Alternatives considered**:
  - チケット一覧画面内にモーダルや折りたたみフォームを埋め込む案：11 項目＋クリア切替＋選択チケットサマリーを一覧画面に詰め込むと画面が煩雑になり、バリデーションエラー時の入力保持も複雑になるため、専用画面方式を採用。

## 4. 一括編集・CSV インポートの All-or-Nothing トランザクションと複数エラー返却

- **Decision**:
  - 一括編集（`POST /api/issues/bulk-edit`）および CSV インポート（`POST /api/issues/import`）は、いずれもバックエンドの `@Transactional` メソッド内で**全対象チケット／全行を事前に全件検証**し、エラーをリストへ収集する。
  - 1 件でもエラーがあれば、DB への保存を一切確定せず（または例外送出によるロールバック）、エラー詳細一覧を `ErrorResponse.details`（または専用の構造化バリデーションエラー例外 `BulkValidationException` → `GlobalExceptionHandler` で HTTP 400 `ErrorResponse` 返却）として全件まとめて返す。
  - 権限エラー（閲覧・作成・編集権限不足）についても、一括編集・CSV エクスポート・CSV インポートで対象権限を厳密に検証し、権限不足時は処理全体を拒否（403 または行単位エラーでロールバック）する。
- **Rationale**:
  - 明確化済み要件（FR-007, FR-017）の「All-or-Nothing かつ検出されたすべてのエラーを一覧表示する」を満たすため、最初の 1 件で即中断するのではなく全件検証して全エラーを返す設計がユーザーの手戻りを最小化する。
  - 既存の `ErrorResponse(status, error, message, details, timestamp)` の `details: List<String>` フィールドをそのまま活用できるため、Constitution Principle I の「API のエラー応答は共通の `ErrorResponse` 形式に統一」に完全準拠する。
- **Alternatives considered**:
  - 最初の 1 行目で `IllegalArgumentException` を投げて即座に終了する案：複数行にエラーがある CSV の修正に何度も再アップロードが必要になり、FR-017（「検出されたすべてのエラーについて該当行番号・対象項目・原因を明示したエラー一覧を表示」）を満たせないため不採用。

## 5. マスタ名称・ユーザー名・プロジェクト識別子の解決ルール（CSV 入出力）

- **Decision**:
  - CSV エクスポートの識別値：
    - `プロジェクト`: プロジェクト識別子（`project.identifier`、DB 上 UNIQUE 制約あり）
    - `トラッカー` / `ステータス` / `優先度`: マスタ名称（`name`、DB 上 UNIQUE 制約あり）
    - `担当者` / `作成者`: ユーザー名（`username`、DB 上 UNIQUE 制約あり）
    - `担当グループ`: グループ名（`name`、DB 上 UNIQUE 制約あり）
    - `対象バージョン`: バージョン名（`name`、DB 上 `UNIQUE(project_id, name)`）
  - CSV インポート時は上記の一意キーでマスタ・ユーザー・プロジェクト・バージョンを解決する。
  - プロジェクト列が空欄の行については、インポート画面で選択された「デフォルトプロジェクト」が指定されていればそれを適用し、どちらも未指定なら必須エラーとする。
  - 新規作成行で任意省略可能なマスタ項目が未指定の場合のデフォルト値：
    - `ステータス` 未指定: `display_order` 最小の未クローズステータス（存在しなければ先頭ステータス）
    - `優先度` 未指定: `is_default = true` の優先度（存在しなければ `display_order` 最小）
    - `進捗率` 未指定: `0`
- **Rationale**:
  - DB 上で一意性が保証された値（`identifier`, `username`, `name`）を使うことで、同名衝突のない確実な往復インポート（エクスポート→編集→再インポート）が可能になる。
- **Alternatives considered**:
  - 表示名（`display_name`）で担当者を指定する案：`users.display_name` は一意制約がなく同姓同名で曖昧になるため、`username` を採用。

## 6. マルチパートアップロード上限設定

- **Decision**: `frontend/src/main/resources/application.yml` に `spring.servlet.multipart.max-file-size: 6MB` / `max-request-size: 6MB` を設定し（アプリ層で厳密に 5 MB 上限を検証して分かりやすい日本語エラーメッセージを返すため、Tomcat/Servlet レベルの上限を 5 MB よりわずかに大きく設定する）、さらに `MaxUploadSizeExceededException` ハンドリングも考慮する。
- **Rationale**:
  - Spring Boot のデフォルト `max-file-size` は `1MB` であるため、5 MB までの CSV を受け付けるには明示的な引き上げが必要。アプリ層で `file.getSize() > 5 * 1024 * 1024` をチェックすることで、ブラウザの接続リセットではなく画面上に親切な上限エラーメッセージを表示できる。
