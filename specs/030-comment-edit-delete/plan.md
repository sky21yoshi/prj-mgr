# Implementation Plan: コメントの削除・編集機能の実装

**Branch**: `030-comment-edit-delete` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/030-comment-edit-delete/spec.md`

## Summary

チケット詳細画面の履歴・コメント（`issue_journals`）に対して、権限保持者（投稿者本人・プロジェクト管理者・システム管理者）によるコメント本文のインライン編集（マークダウン編集／プレビュー切替対応）および削除機能を追加する。
`issue_journals` に `updated_at` カラムを追加（`DDL/01_create_tables.sql`＋冪等マイグレーション `DDL/09_add_issue_journal_updated_at.sql`）して編集済み日時を永続化し、削除時はコメントのみの履歴を物理削除、属性変更差分付き履歴は差分を保持したままコメント本文のみを消去する。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.x（Web / Data JPA / Security / Thymeleaf）、Maven、Checkstyle、Spotless
**Storage**: PostgreSQL 18（`issue_journals.updated_at` 追加、冪等マイグレーション `DDL/09_add_issue_journal_updated_at.sql`、テスト時 H2）
**Testing**: JUnit 5、Spring Boot Test（MockMvc / Mockito）
**Target Platform**: Linux コンテナ（Docker Compose：`frontend` + `backend` + `db`）および Windows ローカル開発環境
**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）
**Performance Goals**: 履歴取得時の権限判定をプロジェクト単位 1 回に抑え、N+1 クエリを発生させない
**Constraints**: 監査証跡（属性変更差分）の非破壊保護、既存マークダウンサニタイズの統一適用、CSRF・JWT・権限チェックの厳格維持
**Scale/Scope**: DDL 1 ファイル＋マイグレーション 1 ファイル、Backend 2 エンドポイント追加、Frontend 2 POST ハンドラ＋インライン編集 UI、テスト＋ドキュメント同期

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合状況 | 根拠・対応方針 |
| :--- | :---: | :--- |
| I. バックエンド・フロントエンド分離と REST API 契約 | **PASS** | `frontend` は `BackendApiClient` 経由で `PUT/DELETE /api/issues/{id}/journals/{journalId}`（Bearer JWT 必須）を呼び出す。`docs/02_table_design.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/SCR-12_issues_detail.md` 等を同時更新する。 |
| II. コーディング規約と日本語ドキュメント | **PASS** | Google Java Style（2 スペース・K&R・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを厳守。 |
| III. テスト・品質ゲートの遵守 | **PASS** | Backend 統合テスト・Frontend MockMvc テストを追加し、両モジュールで `mvn test checkstyle:check spotless:check` 全パスを確認。 |
| IV. データベース整合性とマイグレーション規律 | **PASS** | `DDL/01_create_tables.sql` 更新＋既存 DB 向け冪等マイグレーション `DDL/09_add_issue_journal_updated_at.sql`（`ADD COLUMN IF NOT EXISTS`）を追加。破壊的操作なし。 |
| V. 最小変更・既存資産の再利用・セキュリティ衛生 | **PASS** | 既存の `MarkdownRenderer`・`markdown-preview.js`・`AuthorizationService`・`IssueJournalRequest` を再利用し、権限チェックを Backend 側で厳格強制する。 |

**Post-Design Re-check**: Phase 1（`data-model.md`, `contracts/comment-api.md`, `quickstart.md`）完了後もすべてのゲートに違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/030-comment-edit-delete/
├── plan.md                      # 本ファイル
├── research.md                  # Phase 0: 設計判断・監査証跡保護方針
├── data-model.md                # Phase 1: DB カラム追加・DTO・状態遷移ルール
├── quickstart.md                # Phase 1: マイグレーション・検証ガイド
├── contracts/
│   └── comment-api.md           # Phase 1: REST API・フォーム契約
└── checklists/
    └── requirements.md          # 仕様品質チェックリスト
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                                 # 更新: issue_journals に updated_at 追加
└── 09_add_issue_journal_updated_at.sql                  # 新規: 既存 DB 向け冪等マイグレーション

backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── IssueController.java                     # 更新: PUT/DELETE /api/issues/{id}/journals/{journalId} 追加
    │   ├── dto/
    │   │   └── IssueJournalResponse.java                # 更新: updatedAt, editable 追加（後方互換維持）
    │   ├── entity/
    │   │   └── IssueJournal.java                        # 更新: updatedAt フィールド追加
    │   └── service/
    │       ├── AuthorizationService.java                # 更新: hasProjectPermission(projectId, userId, permission) 追加
    │       └── IssueService.java                        # 更新: findJournals の editable 付与、updateJournal / deleteJournal 追加
    └── test/java/org/parfait/prjmgr/backend/
        └── IssueCommentEditDeleteIntegrationTest.java   # 新規: 編集・削除・差分保護・権限マトリクス統合テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java                # 更新: updateJournal / deleteJournal 追加
    │   │   ├── controller/
    │   │   │   └── IssueController.java                 # 更新: POST /issues/{id}/journals/{journalId}/edit, /delete 追加
    │   │   └── dto/
    │   │       └── ApiDtos.java                         # 更新: IssueJournalDto に updatedAt, editable 追加
    │   └── resources/templates/issues/
    │       └── detail.html                              # 更新: 編集済み表示・編集/削除ボタン・インライン編集フォーム追加
    └── test/java/org/parfait/prjmgr/frontend/controller/
        └── IssueCommentEditDeleteTest.java              # 新規: UI 表示・編集／削除 POST・エラーハンドリングテスト

docs/
├── 02_table_design.md                                   # 更新: issue_journals.updated_at 追記
├── 03_interface.md                                      # 更新: PUT/DELETE /api/issues/{id}/journals/{journalId} 追記
├── 04_display.md                                        # 更新: チケット詳細のコメント編集・削除追記
├── 11_use_manual.md                                     # 更新: コメント編集・削除手順追記
└── screens/
    └── SCR-12_issues_detail.md                          # 更新: コメント編集・削除仕様追記
```

**Structure Decision**: 既存の `IssueController` / `IssueService` / `IssueJournal` および `templates/issues/detail.html` への最小限の拡張として実装する。

## Complexity Tracking

Constitution Check に違反はないため該当なし。
