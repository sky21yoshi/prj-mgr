# Implementation Plan: グループ管理画面（Frontend）

**Branch**: `024-group-management-ui` | **Date**: 2026-12-22 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/024-group-management-ui/spec.md`

## Summary

システム管理者専用のグループ管理画面（`/admin/groups`）をフロントエンドに新設し、バックエンドのグループ REST API（`/api/groups`）へメンバー一覧同梱・グループ編集・グループ削除（チケット担当グループ自動解除）・メンバー削除機能を補完する。
既存の管理者画面（`/admin/users`・`/admin/holidays`）と同一の権限モデル・UI パターンを踏襲し、共通ヘッダーへの「グループ管理」導線追加、グループ作成・編集・削除、および「有効かつ未所属のユーザー」絞り込み付きメンバー追加・除外を画面上で完結させる。

## Technical Context

**Language/Version**: Java 21（`backend` / `frontend`）  
**Primary Dependencies**: Spring Boot 3（Web / Data JPA / Security / Thymeleaf / RestClient）、Jackson  
**Storage**: PostgreSQL 18（既存 `user_groups` / `user_group_members` / `users` / `issues` テーブルのみ使用。DDL/DML 変更なし。テスト時は H2 インメモリ DB）  
**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）  
**Target Platform**: Linux コンテナ（Docker Compose）およびデスクトップ Web ブラウザ  
**Project Type**: 2 モジュール構成の Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR Web UI）  
**Performance Goals**: 50 グループ・100 ユーザー環境で初期表示およびメンバー追加・削除が 2 秒以内（SC-004）  
**Constraints**: システム管理者権限の厳格検証（フロントエンド画面制御＋バックエンド API `403`）、既存 `GET /api/groups` 呼び出し元（チケット・ガントチャート）との完全後方互換、DB スキーマ変更なし  
**Scale/Scope**: バックエンド `/api/groups` 拡張（更新・削除・メンバー削除・一覧メンバー同梱）、フロントエンド新規画面 `/admin/groups`、共通ヘッダー導線追加、関連設計ドキュメント同期更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合性 | 確認内容（Phase 0 事前 / Phase 1 設計後） |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient` 経由で `/api/groups/**`（JSON/UTF-8、Bearer JWT 必須）を呼び出す。`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | Google Java Style Guide（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | `GroupManagementIntegrationTest`・`AdminGroupControllerTest` を追加し、`mvn test checkstyle:check spotless:check` を両モジュールでパスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | 既存テーブル定義（`ON DELETE SET NULL` / `ON DELETE CASCADE`）と完全整合し、スキーマ変更は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | 既存の `UserController`・`UserService`・`AuthorizationService`・`AdminHolidayController` パターンを再利用し、管理者権限チェックを厳格適用する。 |

**Post-Design Gate Result**: 全 5 原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/024-group-management-ui/
├── plan.md              # 本実装計画書
├── research.md          # Phase 0 技術調査・設計判断
├── data-model.md        # Phase 1 DTO・業務ルール定義
├── quickstart.md        # Phase 1 検証・動作確認ガイド
├── contracts/
│   ├── group-api.md     # /api/groups/** REST API 契約
│   └── group-ui.md      # /admin/groups UI 契約
└── tasks.md             # Phase 2 タスク分解（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── UserController.java                      # 更新: GET /api/groups メンバー同梱、PUT/DELETE /api/groups/{id}、DELETE /api/groups/{id}/members/{userId} 追加
    │   ├── dto/
    │   │   ├── GroupMemberResponse.java                 # 新規: グループ所属メンバー DTO
    │   │   └── UserGroupResponse.java                   # 新規: グループ詳細レスポンス DTO（メンバー一覧同梱）
    │   ├── repository/
    │   │   ├── IssueRepository.java                     # 更新: clearAssigneeGroupByGroupId 追加
    │   │   ├── UserGroupMemberRepository.java           # 更新: deleteByIdGroupId 追加
    │   │   └── UserGroupRepository.java                 # 更新: findAllByOrderByNameAscIdAsc, findByName 追加
    │   └── service/
    │       └── UserService.java                         # 更新: グループ一覧(メンバー同梱)・更新・削除(担当解除)・メンバー削除・無効ユーザー検証追加
    └── test/java/org/parfait/prjmgr/backend/controller/
        └── GroupManagementIntegrationTest.java          # 新規: 401/403/404/409・CRUD・メンバー追加削除・削除時チケット担当解除統合テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java                # 更新: createGroup / updateGroup / deleteGroup / addGroupMember / removeGroupMember 追加
    │   │   ├── controller/
    │   │   │   └── AdminGroupController.java            # 新規: /admin/groups 一覧・作成・編集・削除・メンバー追加削除
    │   │   └── dto/
    │   │       └── ApiDtos.java                         # 更新: GroupMemberDto / GroupRequest 追加、UserGroupDto に members 追加（後方互換コンストラクタ維持）
    │   └── resources/
    │       └── templates/
    │           ├── fragments/layout.html                # 更新: 管理者向け「グループ管理」リンク追加
    │           └── admin/groups.html                    # 新規: グループ管理画面テンプレート
    └── test/java/org/parfait/prjmgr/frontend/controller/
        └── AdminGroupControllerTest.java                # 新規: 未認証・非管理者拒否・一覧・候補フィルタ・作成/更新/削除/メンバー操作 MockMvc テスト

docs/
├── 03_interface.md                                      # 更新: /api/groups/** 仕様追記・更新
├── 04_display.md                                        # 更新: グループ管理画面追加
├── 11_use_manual.md                                     # 更新: グループ管理利用手順追記
├── 99_implement.md                                      # 更新: グループ管理画面（Frontend）を反映
└── screens/
    ├── README.md                                        # 更新: SCR-22 目次追加
    └── SCR-22_admin_groups.md                           # 新規: グループ管理画面詳細設計書
```

**Structure Decision**: 既存の `UserController` / `UserService` および管理者画面群（`/admin/**`）の構成を踏襲し、最小限の拡張でグループ管理のフルライフサイクルを実現する。

## Complexity Tracking

> Constitution Check の違反は 0 件のため、特記すべき例外事項はありません。
