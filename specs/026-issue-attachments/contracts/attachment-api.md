# Contract: チケット添付ファイル REST API

**Feature**: `026-issue-attachments`  
**Date**: 2026-12-23  
**Base Path**: `/api/issues/{issueId}/attachments`

---

## 1. `GET /api/issues/{issueId}/attachments`

対象チケットに紐づく添付ファイルのメタデータ一覧を登録日時昇順・ID 昇順で返却する（バイナリ本体は含まない）。

- **認証・認可**: Bearer JWT 必須・対象プロジェクト閲覧権限必須（不存在 `404`、非公開非メンバー `403`）
- **レスポンス (`200 OK`, `application/json`)**: `List<IssueAttachmentResponse>`

## 2. `POST /api/issues/{issueId}/attachments`

対象チケットへファイルを添付する（`multipart/form-data`）。

- **認証・認可**: Bearer JWT 必須・対象プロジェクト `ISSUE_EDIT` 権限必須（権限不足 `403`）
- **リクエスト (`multipart/form-data`)**:
  - `file`（必須）: アップロードファイル（1 バイト〜10MB、許可拡張子のみ）
  - `description`（任意）: 説明文（最大 500 文字）
- **レスポンス**: `201 Created`（`IssueAttachmentResponse`）、検証エラー時 `400 Bad Request`
- **副作用**: `issue_journals` に追加履歴を自動記録

## 3. `GET /api/issues/{issueId}/attachments/{attachmentId}/download`

添付ファイルのバイナリ本体を返却する。

- **認証・認可**: Bearer JWT 必須・対象プロジェクト閲覧権限必須（不存在・チケット不一致 `404`、非公開非メンバー `403`）
- **クエリパラメータ**: `inline`（任意、既定 `false` — `true` かつ `imagePreviewable == true` の場合のみ `Content-Disposition: inline`、それ以外は常に `attachment`）
- **レスポンス (`200 OK`)**:
  - `Content-Type`: 保存済み MIME タイプ
  - `X-Content-Type-Options`: `nosniff`
  - `Content-Disposition`: `attachment` または `inline`（RFC 5987 UTF-8 エンコードファイル名付き）

## 4. `DELETE /api/issues/{issueId}/attachments/{attachmentId}`

添付ファイルを削除する。

- **認証・認可**: Bearer JWT 必須・対象プロジェクト `ISSUE_EDIT` 権限必須（権限不足 `403`、不存在・チケット不一致 `404`）
- **レスポンス**: `204 No Content`
- **副作用**: `issue_journals` に削除履歴を自動記録
