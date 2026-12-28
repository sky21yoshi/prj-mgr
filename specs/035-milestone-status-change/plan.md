# Implementation Plan: マイルストーンのステータス変更機能

**Branch**: `035-milestone-status-change` | **Date**: 2026-12-28 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/035-milestone-status-change/spec.md`

## Summary

プロジェクトのマイルストーン（バージョン）について、3 状態（`OPEN` 進行中 / `LOCKED` ロック / `CLOSED` 完了）のステータス変更機能をロードマップ画面およびプロジェクト詳細画面の両方へ整備し、権限に応じた表示・操作制御（`PROJECT_MANAGE` 限定）およびロック／完了マイルストーンへの新規チケット割当禁止ルールをバックエンド・フロントエンド双方で一貫して適用する。

- **Backend**: ステータス専用更新エンドポイント `PATCH /api/projects/{projectId}/versions/{versionId}/status` を新設し、ステータスホワイトリスト検証を全バージョン操作へ統一。`ProjectResponse` / `RoadmapResponse` に管理権限フラグを追加し、`IssueService` / `IssueBulkCsvService` にロック／完了マイルストーンへの新規割当・付け替え禁止検証を追加する。
- **Frontend**: `BackendApiClient` へ `updateVersionStatus` を追加し、`RoadmapController`・`ProjectController` にステータス変更 POST エンドポイントを追加。`projects/roadmap.html` および `projects/detail.html` へ権限制御付きステータス変更 UI と外部 JS（`milestone-status.js`）による「完了」確認ダイアログ（ロードマップでは未完了件数表示）を実装し、チケット書き込みフォーム（`issues/form.html`, `issues/bulk-form.html`, `issues/bulk-edit.html`）のバージョン選択肢を `OPEN` 中心に絞り込む。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5（`backend` REST API / `frontend` Thymeleaf SSR）、Spring Security、Spring Data JPA、Jakarta Bean Validation

**Storage**: PostgreSQL 18（既存 `versions.status` カラムをそのまま使用するため DDL 変更なし。テスト時は H2 インメモリ DB）

**Testing**: JUnit 5、Spring Boot Test / MockMvc（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）、SpotBugs（努力目標 `mvn spotbugs:check`）

**Target Platform**: Linux コンテナ（Docker Compose：`frontend` / `backend` / `db`）および Windows 開発環境

**Project Type**: Web application（2 モジュール構成：`backend` REST API + `frontend` Thymeleaf SSR）

**Performance Goals**: ステータス変更操作は単一主キー更新（1 トランザクション・数十 ms 以内）で完結し、画面操作は 2 ステップ・10 秒以内（SC-001）を達成する

**Constraints**: `frontend` ↔ `backend` 間は Bearer JWT 認証付き REST API（JSON/UTF-8）のみ。既存 DTO 変更時は後方互換コンストラクタを維持。CSP 整備方針に従い確認ダイアログは外部 JS で実装

**Scale/Scope**: 対象画面 5 画面（ロードマップ・プロジェクト詳細・チケット作成／編集・一括起票・一括編集）、Backend 1 新設エンドポイント＋既存 2 レスポンス拡張＋4 割当経路の検証統一

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合状況 | 根拠・対応内容 |
| :--- | :--- | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | **PASS** | `frontend` は新設 `PATCH /api/projects/{projectId}/versions/{versionId}/status` を Bearer JWT 付き REST API 経由で呼び出し、エラーは既存 `ErrorResponse` 形式に統一する。実装時に `docs/03_interface.md`・`docs/04_display.md`・`docs/screens/SCR-*.md` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | **PASS** | Google Java Style（スペース 2・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc／コメント／設計ドキュメントを遵守する。 |
| **III. テスト・品質ゲートの遵守（必須）** | **PASS** | Backend 統合テスト・Frontend MockMvc テストを追加し、両モジュールで `mvn spotless:check checkstyle:check test`（違反・失敗 0 件）および `spotbugs:check` を実行する。 |
| **IV. データベース整合性とマイグレーション規律** | **PASS** | 既存の `versions.status`（`VARCHAR(32) NOT NULL DEFAULT 'OPEN'`）をそのまま利用するため破壊的変更・DDL 変更は不要。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | **PASS** | 既存の `AuthorizationService#requireProjectPermission` / `hasProjectPermission`、`VersionRepository`、`ProjectService`、共通 CSRF 設定を再利用し、変更範囲を最小限に限定する。 |

**Post-Design Re-check**: Phase 1（`data-model.md`, `contracts/milestone-status-api.md`, `quickstart.md`）設計完了後も全 5 原則に違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/035-milestone-status-change/
├── plan.md                              # 本ファイル（/speckit-plan 出力）
├── research.md                          # Phase 0 設計判断・調査結果
├── data-model.md                        # Phase 1 データモデル・状態遷移・バリデーション
├── quickstart.md                        # Phase 1 検証手順ガイド
├── contracts/
│   └── milestone-status-api.md          # Phase 1 REST API / Web ルート / UI 契約
├── checklists/
│   └── requirements.md                  # 仕様品質チェックリスト（16/16 パス）
└── tasks.md                             # Phase 2 出力（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── controller/
│   │   └── ProjectController.java               # PATCH /{projectId}/versions/{versionId}/status 追加
│   ├── dto/
│   │   ├── VersionStatusUpdateRequest.java      # 新規: ステータス専用更新リクエスト DTO
│   │   ├── ProjectResponse.java                 # canManage フラグ追加（互換コンストラクタ維持）
│   │   └── RoadmapResponse.java                 # canManageVersions フラグ追加（互換コンストラクタ維持）
│   └── service/
│       ├── ProjectService.java                  # updateVersionStatus 追加・ステータス値検証統一・canManage 設定
│       ├── RoadmapService.java                  # canManageVersions 判定設定
│       ├── IssueService.java                    # 作成・更新時の LOCKED/CLOSED バージョン割当禁止検証
│       └── IssueBulkCsvService.java             # 一括編集・CSV 取込時の LOCKED/CLOSED バージョン割当禁止検証
└── src/test/java/org/parfait/prjmgr/backend/
    └── MilestoneStatusChangeIntegrationTest.java # 新規: ステータス変更・権限・不正値・割当禁止の統合テスト

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── dto/
│   │   └── ApiDtos.java                         # VersionStatusUpdateRequest 追加・ProjectDto/RoadmapResponseDto 拡張
│   ├── client/
│   │   └── BackendApiClient.java                # updateVersionStatus (PATCH) 追加
│   └── controller/
│       ├── ProjectController.java               # POST /{id}/versions/{versionId}/status 追加
│       └── RoadmapController.java               # POST /projects/{projectId}/roadmap/versions/{versionId}/status 追加
├── src/main/resources/
│   ├── static/js/
│   │   └── milestone-status.js                  # 新規: 完了変更時の確認ダイアログ（未完了件数表示対応）
│   └── templates/
│       ├── projects/roadmap.html                # 権限制御付きステータス変更フォーム追加
│       ├── projects/detail.html                 # 権限制御付きインラインステータス変更フォーム追加・非権限者非表示
│       └── issues/{form,bulk-form,bulk-edit}.html # OPEN バージョン絞り込み（既存割当維持表示）
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── MilestoneStatusFrontendTest.java         # 新規: ロードマップ・詳細・チケットフォームの MockMvc テスト

docs/
├── 03_interface.md                              # PATCH エンドポイント・レスポンス拡張・エラー仕様追記
├── 04_display.md                                # 画面仕様サマリー同期
└── screens/
    ├── SCR-005-project-detail.md                # バージョンステータス変更・権限制御追記
    └── SCR-016-roadmap.md                       # ロードマップ上のステータス変更・確認ダイアログ追記
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）およびドキュメント構成（`docs/`）をそのまま維持し、新規パッケージやモジュールは追加しない。

## Complexity Tracking

Constitution Check の全ゲートを違反なしで通過しているため、該当なし。
