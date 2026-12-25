# Research: 添付ファイル（チケットへの画像・資料添付）機能の追加

**Feature**: `026-issue-attachments`  
**Date**: 2026-12-23

## 1. DB バイナリ保存と JPA エンティティ設計（PostgreSQL / H2 両対応）

- **Decision**: `issue_attachments` テーブルのファイル本体列は PostgreSQL で `BYTEA NOT NULL` とし、JPA エンティティ上は `@Basic(fetch = FetchType.LAZY) @Column(name = "content", nullable = false, columnDefinition = "BYTEA") private byte[] content;` を使用する（`@Lob` は PostgreSQL JDBC で OID/LargeObject 扱いになり `BYTEA` と不整合を起こすため使用しない）。
- **Rationale**:
  - `BYTEA` + `byte[]`（`@Lob` なし）は PostgreSQL 18 とテスト用 H2 の双方で `ddl-auto: validate` / `create-drop` がそのまま動作する最も安定した組み合わせ。
  - 一覧取得（`GET /api/issues/{issueId}/attachments`）では、バイナリ本体 `content` を SELECT しない専用プロジェクション／クエリ（`findMetadataByIssueIdOrderByCreatedAtAscIdAsc`）を用いることで、10 件の添付ファイルがあってもメモリ・通信量を最小限に抑え 2 秒以内（SC-004）を確実に満たせる。
- **Alternatives considered**:
  - `@Lob byte[]` を使う案：PostgreSQL の `OID` 型との型不一致や `autoCommit` 制約が発生しやすいため却下。

## 2. マルチパートサイズ上限とエラーハンドリング

- **Decision**:
  - `backend/src/main/resources/application.yml` および `frontend/src/main/resources/application.yml` に `spring.servlet.multipart.max-file-size: 12MB`、`max-request-size: 12MB` を設定し、業務ロジック側（`IssueAttachmentService`）で厳密に `10MB`（`10 * 1024 * 1024` バイト）および 1 チケット `20` 件上限を検証する。
  - `GlobalExceptionHandler`（backend）および `FrontendExceptionHandler`（frontend）の `MaxUploadSizeExceededException` ハンドラを、添付ファイルアップロード経路（`/issues/{id}/attachments`）からの超過時にも対象チケット詳細画面へ適切な日本語エラー付きで戻るよう拡張する。
- **Rationale**:
  - Spring コンテナ上限を 12MB に設定することで、10MB〜12MB のファイルは業務ロジックで明確な「10MB 以内」エラーを返し、12MB 超の巨大リクエストもコンテナ層で安全に遮断できる。

## 3. セキュリティ対策（拡張子許可リスト・ファイル名無害化・ヘッダー）

- **Decision**:
  - 許可拡張子リスト：`png`, `jpg`, `jpeg`, `gif`, `webp`, `pdf`, `txt`, `md`, `csv`, `json`, `xml`, `log`, `doc`, `docx`, `xls`, `xlsx`, `ppt`, `pptx`, `zip`。それ以外（`html`, `htm`, `svg`, `js`, `exe`, `sh`, `bat`, `jsp`, 拡張子なし等）は `400 Bad Request` で拒否する。
  - ファイル名無害化：パス区切り文字（`/`、`\`）より前のディレクトリ部を除去し、`..` や制御文字を除去した上で 255 文字以内に正規化。
  - ダウンロード／プレビュー応答ヘッダー：
    - 全応答に `X-Content-Type-Options: nosniff` を付与。
    - ダウンロード（`GET /api/issues/{issueId}/attachments/{id}/download`）は `Content-Disposition: attachment; filename*=UTF-8''<encoded>`（RFC 5987 準拠で日本語ファイル名の文字化けを防止）。
    - 画像プレビュー（`?inline=true`、またはフロントエンド `/issues/{issueId}/attachments/{id}/preview`）は `imagePreviewable == true`（`png`/`jpg`/`jpeg`/`gif`/`webp`）の場合のみ `Content-Disposition: inline` を許可し、それ以外は強制的に `attachment` とする。

## 4. 変更履歴（`issue_journals`）および活動タイムラインへの自動連携

- **Decision**: 添付ファイル追加時に `「添付ファイルを追加しました: <ファイル名>」`、削除時に `「添付ファイルを削除しました: <ファイル名>」` を `IssueJournal` として保存する。
- **Rationale**:
  - 既存の `issue_journals` テーブルをそのまま利用するため、チケット詳細の履歴欄だけでなく既存の活動タイムライン（`GET /api/activities` の `ISSUE_UPDATED`）にも追加実装なしで自動的に反映される。
