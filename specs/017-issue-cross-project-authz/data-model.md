# Data Model: チケットの親チケット・バージョン・関連チケット指定におけるプロジェクト認可チェック強化

**Feature**: `017-issue-cross-project-authz`  
**Date**: 2026-12-16

## 1. データベーススキーマ・DTO

データベーススキーマおよび REST API のリクエスト／レスポンス DTO 構造に変更はない。

## 2. 認可・整合性不変条件（Authorization & Integrity Invariants）

| 対象フィールド / 操作 | 適用経路 | 不変条件 | 違反時の応答 |
| :--- | :--- | :--- | :--- |
| `IssueRequest.parentId` | 単体作成（`POST /api/issues`） | 指定時、操作ユーザーが親チケット所属プロジェクトの `ISSUE_EDIT` 権限（またはシステム管理者）を保持すること | `403 Forbidden`（`AccessDeniedException`） |
| `IssueRequest.parentId` | 単体更新（`PUT /api/issues/{id}`） | 新規設定または旧 `parentId` からの変更時、操作ユーザーが新親チケット所属プロジェクトの `ISSUE_EDIT` 権限を保持すること（既存親維持時は検証免除） | `403 Forbidden`（`AccessDeniedException`） |
| `BulkIssueCreateRequest.parentId` | テンプレート一括起票（`POST /api/issue-templates/{id}/bulk-create`） | 指定時、操作ユーザーが親チケット所属プロジェクトの `ISSUE_EDIT` 権限を保持すること（全件作成前に検証） | `403 Forbidden`（0 件登録） |
| `IssueCsvImportRow.parentId` | CSV インポート（`POST /api/issues/import`） | 新規行での指定時、または UPSERT 更新行での新規設定／変更時、操作ユーザーが新親チケット所属プロジェクトの `ISSUE_EDIT` 権限を保持すること | `403 Forbidden`（全件ロールバック） |
| `IssueRequest.versionId` | 単体作成・単体更新（`POST /api/issues`, `PUT /api/issues/{id}`） | 指定時、`version.project.id == targetProject.id` であること（システム管理者にも適用） | `400 Bad Request`（`IllegalArgumentException`） |
| `IssueRelationRequest.issueToId` | 関連チケット追加（`POST /api/issues/{id}/relations`） | 関連元プロジェクトの `ISSUE_EDIT` 権限に加え、操作ユーザーが関連先チケット所属プロジェクトの閲覧権限（公開／メンバー／システム管理者）を保持すること | `403 Forbidden`（`AccessDeniedException`） |
