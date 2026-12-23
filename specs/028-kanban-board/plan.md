# Implementation Plan: カンバンボードの追加

**Branch**: `028-kanban-board` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/028-kanban-board/spec.md`

## Summary

チケットをステータスマスタ順の縦列（カラム）にカード形式で一覧表示し、編集権限を持つユーザーがドラッグ＆ドロップ（および代替セレクト操作）でステータスを即時更新できるカンバンボード機能を追加する。
Backend に `GET /api/kanban` および `PATCH /api/kanban/issues/{issueId}/status`（既存 `IssueService.updateIssue` を再利用して変更履歴・実績日 JST 自動入力・親チケット自動集計・子持ち親保護を完全連動）を新設し、Frontend に `GET /kanban` 画面・`POST /kanban/issues/{issueId}/status` Ajax 中継・Vanilla JS ドラッグ＆ドロップ UI・共通ヘッダーおよびプロジェクト詳細からの導線を追加する。DDL 変更は不要。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.x（Web / Data JPA / Security / Thymeleaf）、Maven、Checkstyle、Spotless
**Storage**: PostgreSQL 18（既存テーブル参照・既存 `IssueService` 経由更新のみ。DDL 変更なし。テスト時は H2 インメモリ DB）
**Testing**: JUnit 5、Spring Boot Test（MockMvc / Mockito）
**Target Platform**: Linux コンテナ（Docker Compose：`frontend` + `backend` + `db`）および Windows ローカル開発環境
**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）
**Performance Goals**: 最大 500 件のボードデータを N+1 なしの集約 API で取得し、3 秒以内に描画
**Constraints**: JST（`Asia/Tokyo`）基準、外部 JS ドラッグライブラリ不使用（HTML5 Drag & Drop + Vanilla JS）、CSRF 保護・プロジェクト閲覧／編集権限の厳格な適用
**Scale/Scope**: 1 画面（`/kanban`）＋2 REST エンドポイント（`GET /api/kanban`, `PATCH /api/kanban/issues/{id}/status`）＋既存画面 2 箇所（ヘッダー・プロジェクト詳細）への導線追加＋ドキュメント同期

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合状況 | 根拠・対応方針 |
| :--- | :---: | :--- |
| I. バックエンド・フロントエンド分離と REST API 契約 | **PASS** | `frontend` は `BackendApiClient` 経由で `GET /api/kanban`・`PATCH /api/kanban/issues/{id}/status`（Bearer JWT 必須・JSON UTF-8）を呼び出す。`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/` を同時更新する。 |
| II. コーディング規約と日本語ドキュメント | **PASS** | Google Java Style（2 スペース・K&R・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを厳守。 |
| III. テスト・品質ゲートの遵守 | **PASS** | `backend`・`frontend` 双方に JUnit / MockMvc テストを追加し、`mvn clean test checkstyle:check spotless:check` を全パスさせる。 |
| IV. データベース整合性とマイグレーション規律 | **PASS** | 既存テーブル参照・更新のみで DDL / マイグレーション変更なし。破壊的操作なし。 |
| V. 最小変更・既存資産の再利用・セキュリティ衛生 | **PASS** | `IssueService.buildSearchSpecification`・`IssueService.updateIssue`・`AuthorizationService` を再利用し、権限チェック・子持ち親保護・CSRF 保護を厳格に維持する。 |

**Post-Design Re-check**: Phase 1（`data-model.md`、`contracts/kanban-api.md`、`quickstart.md`）完了後もすべてのゲートに違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/028-kanban-board/
├── plan.md                      # 本ファイル
├── research.md                  # Phase 0: 設計判断・技術調査
├── data-model.md                # Phase 1: DTO・カード状態・バリデーションルール
├── quickstart.md                # Phase 1: 検証・動作確認ガイド
├── contracts/
│   └── kanban-api.md            # Phase 1: REST API・画面・Ajax 契約
└── checklists/
    └── requirements.md          # 仕様品質チェックリスト
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── KanbanController.java            # 新規: GET /api/kanban, PATCH /api/kanban/issues/{id}/status
    │   ├── dto/
    │   │   ├── KanbanCardItem.java              # 新規: カンバンカード DTO
    │   │   ├── KanbanColumn.java                # 新規: カンバン列 DTO
    │   │   ├── KanbanMoveRequest.java           # 新規: ステータス移動リクエスト DTO
    │   │   ├── KanbanMoveResponse.java          # 新規: ステータス移動レスポンス DTO
    │   │   └── KanbanResponse.java              # 新規: カンバン集約レスポンス DTO
    │   ├── repository/
    │   │   └── IssueRepository.java             # 更新: findParentIdsWithChildren(Collection<Long>) 追加
    │   └── service/
    │       └── KanbanService.java               # 新規: ボード集約・権限／子有無一括判定・ステータス移動
    └── test/java/org/parfait/prjmgr/backend/
        ├── controller/
        │   └── KanbanControllerTest.java        # 新規: API 統合テスト（認証・認可・移動・履歴・親集計）
        └── service/
            └── KanbanServiceTest.java           # 新規: サービス単体テスト（列構築・並び順・上限・保護）

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java        # 更新: getKanban(...), moveKanbanIssueStatus(...) 追加
    │   │   ├── controller/
    │   │   │   └── KanbanController.java        # 新規: GET /kanban, POST /kanban/issues/{id}/status
    │   │   └── dto/
    │   │       └── ApiDtos.java                 # 更新: Kanban*Dto レコード追加
    │   └── resources/
    │       ├── static/css/
    │       │   └── style.css                    # 更新: カンバン列・カード・ドラッグ状態スタイル追記
    │       └── templates/
    │           ├── kanban/
    │           │   └── index.html               # 新規: カンバンボード画面（絞り込み・D&D・代替セレクト）
    │           ├── fragments/
    │           │   └── layout.html              # 更新: ヘッダーに「カンバン」リンク追加
    │           └── projects/
    │               └── detail.html              # 更新: プロジェクト詳細に「カンバン」ボタン追加
    └── test/java/org/parfait/prjmgr/frontend/
        └── controller/
            └── KanbanControllerTest.java        # 新規: 画面表示・絞り込み・Ajax 移動・エラー処理テスト

docs/
├── 03_interface.md                              # 更新: GET /api/kanban, PATCH /api/kanban/issues/{id}/status 追記
├── 04_display.md                                # 更新: カンバンボード画面定義・遷移図追記
├── 05_uml.md                                    # 更新: KanbanController / KanbanService 反映
├── 11_use_manual.md                             # 更新: カンバンボード利用手順追記
├── 99_implement.md                              # 更新: 実装済み機能ステータス更新
└── screens/
    ├── README.md                                # 更新: 画面詳細設計書目次へ追加（全 25 画面）
    └── SCR-25_kanban.md                         # 新規: カンバンボード画面詳細設計書
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）および直前の `CalendarController` / `CalendarService` と同一のパッケージ・レイヤ構造を採用し、画面詳細設計書は既存連番 `SCR-24_calendar.md` に続く `SCR-25_kanban.md` とする。

## Complexity Tracking

Constitution Check に違反はないため該当なし。
