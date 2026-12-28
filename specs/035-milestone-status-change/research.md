# Research: マイルストーンのステータス変更機能

**Feature**: `035-milestone-status-change`  
**Date**: 2026-12-28

## 1. ステータス変更 API の設計方針

- **Decision**: 既存の `PUT /api/projects/{projectId}/versions/{versionId}` は全属性更新用として維持しつつ、ステータス専用の部分更新エンドポイント `PATCH /api/projects/{projectId}/versions/{versionId}/status` を新設する。また、`createVersion`・`updateVersion`・`updateVersionStatus` の全経路でステータス値ホワイトリスト（`OPEN` / `LOCKED` / `CLOSED`）を共通検証する。
- **Rationale**:
  - ロードマップ画面やプロジェクト詳細画面の一覧行からステータスのみを変更する際、名称・期日・説明を再送信する必要がなく、FR-004（他属性の完全維持）と SC-003（データ欠損 0 件）を構造的に保証できる。
  - 既存の `VersionRequest` は `@Size(max = 32)` のみで不正値（例: `"INVALID"`）を弾けていなかったため、全経路で `ALLOWED_VERSION_STATUSES = Set.of("OPEN", "LOCKED", "CLOSED")` による検証を統一することで FR-007 を確実に満たせる。
- **Alternatives considered**:
  - 既存の `PUT /api/projects/{projectId}/versions/{versionId}` のみを流用し、フロントエンドから `name` / `description` / `dueDate` を hidden 項目で再送する案：他ユーザーによる名称・期日更新を意図せず上書きするリスク（ロストアップデート）があるため不採用。

## 2. 権限に応じた UI 表示制御の設計方針

- **Decision**: Backend の `RoadmapResponse` に `boolean canManageVersions`、`ProjectResponse` に `boolean canManage` を追加（既存の互換コンストラクタを維持）し、Frontend テンプレート（`projects/roadmap.html`, `projects/detail.html`）での表示制御に利用する。
- **Rationale**:
  - プロジェクト管理権限（`PROJECT_MANAGE` またはシステム管理者）は Backend の `AuthorizationService#hasProjectPermission` が唯一の信頼できる判定元（Single Source of Truth）であり、Frontend 側でロール名文字列を推測するよりも安全で一貫性が高い。
  - UI 非表示（UX）と Backend 側の `requireProjectPermission(..., "PROJECT_MANAGE")`（セキュリティ境界）の二重防御により FR-006・SC-004 を完全に満たす。
- **Alternatives considered**:
  - Frontend の `ProjectController#detail` で `members` リストを走査してロール名 `"管理者"` を判定する案：カスタムロールや権限体系変更に弱く、ロードマップ画面では追加 API 呼び出しが必要になるため不採用。

## 3. ロック／完了マイルストーンへのチケット割当禁止（FR-008）

- **Decision**: Backend 側の全チケット書き込み経路（単票作成・単票更新・テンプレート一括起票・一括編集・CSV インポート）で、新規割当または既存と異なるバージョンへの付け替え時に `!"OPEN".equals(version.getStatus())` を検出し `IllegalArgumentException`（400 Bad Request）を返却する。Frontend 側のチケット書き込みフォームでは `OPEN` バージョンのみを選択肢に表示し、編集時に既存割当が `LOCKED` / `CLOSED` の場合のみ現在値を維持表示する。参照系フィルタ（予実レポート等）は全バージョンを表示する。
- **Rationale**:
  - テンプレート一括起票は内部で `IssueService#createIssue` を呼び出すため、`IssueService`（作成・更新）と `IssueBulkCsvService`（一括編集・CSV インポート）の 2 サービスに共通ヘルパー検証を入れれば全書き込み経路を漏れなくカバーできる。
  - 既存チケット編集時に `versionId` を変更しない更新（例：進捗率やコメントの更新）や、解除（`null`）・別 `OPEN` バージョンへの付け替えは許可することで、完了／ロック済みマイルストーン配下のチケット整理作業を阻害しない。
- **Alternatives considered**:
  - Frontend の `<select>` 非表示のみで制御する案：API 直接呼び出しや CSV インポート・一括編集でバイパス可能なため不採用。

## 4. 確認ダイアログの実装方式（FR-009）

- **Decision**: 静的外部 JS ファイル `frontend/src/main/resources/static/js/milestone-status.js` を新設し、`data-milestone-status-form` 属性を持つフォームの `submit` イベントで選択値が `CLOSED`（かつ元の `data-current-status` が `CLOSED` 以外）の場合に `window.confirm(...)` を表示する。`data-open-issue-count` が 1 以上の場合は「未完了チケットが N 件残っています。マイルストーン「〇〇」を完了にしてもよろしいですか？」を表示する。
- **Rationale**:
  - 既存プロジェクトの CSP 整備方針（インライン `onclick`/`onsubmit` の削減・外部 JS 化）に適合する。
  - サーバー側処理は通常の HTML フォーム送信（CSRF トークン自動付与）のままで完結するため、JavaScript 無効環境や MockMvc テストでも確実に動作検証できる。
- **Alternatives considered**:
  - Thymeleaf テンプレート内のインライン `onsubmit` 属性で記述する案：未完了件数分岐や名称エスケープが煩雑になり CSP 方針にも反するため不採用。

## 5. データベーススキーマへの影響

- **Decision**: DB スキーマ（DDL）の変更は行わない。
- **Rationale**: `DDL/01_create_tables.sql` の `versions.status` はすでに `VARCHAR(32) NOT NULL DEFAULT 'OPEN'` として定義されており、3 状態（`OPEN` / `LOCKED` / `CLOSED`）の格納にそのまま対応可能。
