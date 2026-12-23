# Implementation Plan: 添付ファイル（チケットへの画像・資料添付）機能の追加

**Branch**: `026-issue-attachments` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/026-issue-attachments/spec.md`

## Summary

チケット詳細画面（`/issues/{id}`）に画像・資料の添付ファイル機能を追加する。
DB には新規テーブル `issue_attachments`（PostgreSQL `BYTEA` バイナリ保存・`issues(id) ON DELETE CASCADE`）を追加し、バックエンドに `IssueAttachmentController` / `IssueAttachmentService` を新設して一覧（メタデータのみ取得）・アップロード（10MB / 20 件 / 許可拡張子 / ファイル名無害化）・ダウンロード／画像インラインプレビュー（`X-Content-Type-Options: nosniff`・RFC 5987 日本語ファイル名）・削除、および追加／削除時の `issue_journals` 自動記録を実装する。
フロントエンドでは `BackendApiClient`・`IssueController`・`templates/issues/detail.html` を拡張し、サムネイルプレビュー付き添付ファイル一覧・アップロードフォーム・ダウンロード／プレビュー中継・削除を提供する。

## Technical Context

**Language/Version**: Java 21（`backend` / `frontend`）  
**Primary Dependencies**: Spring Boot 3（Web / Data JPA / Security / Thymeleaf / RestClient）、Jackson  
**Storage**: PostgreSQL 18（新規テーブル `issue_attachments`：`DDL/01_create_tables.sql` 更新＋`DDL/08_create_issue_attachments.sql` 冪等マイグレーション追加。テスト時は H2 インメモリ DB）  
**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）、JaCoCo  
**Target Platform**: Linux コンテナ（Docker Compose）およびデスクトップ Web ブラウザ  
**Project Type**: 2 モジュール構成の Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR Web UI）  
**Performance Goals**: 10 件の添付ファイルを持つチケット詳細画面が 2 秒以内（メタデータ一覧クエリでは `content` バイナリを SELECT しない）（SC-004）  
**Constraints**: 1 ファイル最大 10MB・1 チケット最大 20 件、許可拡張子限定（HTML/SVG/実行形式拒否）、パストラバーサル無害化、閲覧＝プロジェクト閲覧権限・変更＝`ISSUE_EDIT` 権限、追加／削除時の `issue_journals` 自動記録  
**Scale/Scope**: 新規テーブル 1 つ、新規 REST エンドポイント 4 件（`/api/issues/{issueId}/attachments/**`）、既存チケット詳細画面拡張、関連設計ドキュメント同期更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合性 | 確認内容（Phase 0 事前 / Phase 1 設計後） |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient` 経由で `/api/issues/{issueId}/attachments/**`（Bearer JWT 必須）を呼び出す。`docs/02_table_design.md`・`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/SCR-12_issues_detail.md` 等を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | Google Java Style Guide（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | `IssueAttachmentServiceTest`・`IssueAttachmentControllerIntegrationTest`・`IssueControllerTest`（添付テスト追加）を実施し、`mvn test checkstyle:check spotless:check` を両モジュールでパスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | `DDL/01_create_tables.sql` へ `issue_attachments` を追記し、既存 DB 向けに冪等な `DDL/08_create_issue_attachments.sql`（`CREATE TABLE IF NOT EXISTS`）を追加する。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | `AuthorizationService`・`IssueJournalRepository`・既存 `IssueController` / `detail.html` を再利用し、許可拡張子チェック・ファイル名無害化・`nosniff`・SVG 非プレビューで安全性を担保する。 |

**Post-Design Gate Result**: 全 5 原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/026-issue-attachments/
├── plan.md              # 本実装計画書
├── research.md          # Phase 0 技術調査・設計判断
├── data-model.md        # Phase 1 テーブル・DTO・業務制約定義
├── quickstart.md        # Phase 1 検証・動作確認ガイド
├── contracts/
│   ├── attachment-api.md # /api/issues/{issueId}/attachments/** REST API 契約
│   └── attachment-ui.md  # チケット詳細画面 添付ファイル UI 契約
└── tasks.md             # Phase 2 タスク分解（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                                    # 更新: issue_attachments テーブル・インデックス追記
└── 08_create_issue_attachments.sql                         # 新規: 既存 DB 向け冪等マイグレーション SQL

backend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/backend/
    │   │   ├── controller/
    │   │   │   └── IssueAttachmentController.java          # 新規: GET/POST/download/DELETE /api/issues/{issueId}/attachments/**
    │   │   ├── dto/
    │   │   │   └── IssueAttachmentResponse.java            # 新規: 添付ファイルメタデータ DTO
    │   │   ├── entity/
    │   │   │   └── IssueAttachment.java                    # 新規: issue_attachments エンティティ（BYTEA 遅延ロード）
    │   │   ├── exception/
    │   │   │   └── GlobalExceptionHandler.java             # 更新: MaxUploadSizeExceededException の 400 ハンドリング追加
    │   │   ├── repository/
    │   │   │   └── IssueAttachmentRepository.java          # 新規: メタデータ一覧クエリ・件数カウント・deleteByIssueId
    │   │   └── service/
    │   │       ├── IssueAttachmentService.java             # 新規: 権限・検証・保存・ダウンロード・削除・履歴自動記録
    │   │       └── IssueService.java                       # 更新: deleteIssue 時に issueAttachmentRepository.deleteByIssueId 呼び出し
    │   └── resources/
    │       └── application.yml                             # 更新: spring.servlet.multipart 12MB 設定追加
    └── test/java/org/parfait/prjmgr/backend/
        ├── controller/
        │   └── IssueAttachmentControllerIntegrationTest.java # 新規: 401/403/404/400・アップロード・プレビュー・ダウンロード・削除・履歴・連動削除統合テスト
        └── service/
            └── IssueAttachmentServiceTest.java             # 新規: 拡張子・0バイト・10MB・20件上限・パストラバーサル無害化単体テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java                   # 更新: listIssueAttachments / uploadIssueAttachment / downloadIssueAttachment / deleteIssueAttachment 追加
    │   │   ├── controller/
    │   │   │   └── IssueController.java                    # 更新: チケット詳細へ attachments 渡し＋アップロード／ダウンロード／プレビュー／削除エンドポイント追加
    │   │   ├── dto/
    │   │   │   └── ApiDtos.java                            # 更新: IssueAttachmentDto 追加
    │   │   └── web/
    │   │       └── FrontendExceptionHandler.java           # 更新: MaxUploadSizeExceededException のリダイレクト先分岐（添付 vs CSV）
    │   └── resources/
    │       ├── application.yml                             # 更新: spring.servlet.multipart 12MB へ引き上げ
    │       ├── static/css/
    │       │   └── style.css                               # 更新: 添付ファイル一覧・画像サムネイル用スタイル追加
    │       └── templates/issues/
    │           └── detail.html                             # 更新: 「添付ファイル」カード（サムネイル・一覧・アップロード・削除）追加
    └── test/java/org/parfait/prjmgr/frontend/
        └── controller/
            └── IssueAttachmentFrontendTest.java            # 新規: 詳細表示（画像プレビュー/非画像）・アップロード・ダウンロード・プレビュー・削除 MockMvc テスト

docs/
├── 02_table_design.md                                      # 更新: issue_attachments テーブル定義追記
├── 03_interface.md                                         # 更新: /api/issues/{issueId}/attachments/** 仕様追記
├── 04_display.md                                           # 更新: チケット詳細画面の添付ファイル機能追記
├── 11_use_manual.md                                        # 更新: 添付ファイル利用手順追記
├── 99_implement.md                                         # 更新: 添付ファイル機能を反映
└── screens/
    └── SCR-12_issues_detail.md                             # 更新: 添付ファイルセクション・API 追記
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）と `DDL/` マイグレーション規約に従い、DB `BYTEA` 保存とメタデータ専用一覧クエリでシンプルかつ安全に実装する。

## Complexity Tracking

> Constitution Check の違反は 0 件のため、特記すべき例外事項はありません。
