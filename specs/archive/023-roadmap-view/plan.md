# Implementation Plan: ロードマップ画面（バージョン別進捗・達成状況）

**Branch**: `023-roadmap-view` | **Date**: 2026-12-22 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/023-roadmap-view/spec.md`

## Summary

プロジェクト単位のロードマップ画面（`/projects/{projectId}/roadmap`）および専用集約 REST API（`GET /api/projects/{projectId}/roadmap`）を新設する。
バックエンドでは `RoadmapController` / `RoadmapService` および `TimeEntryRepository` の一括実績工数集計クエリを追加し、閲覧権限チェック（非公開プロジェクト `403` / 不在 `404`）、バージョン期日昇順ソート、完了済みバージョン表示切替、トラッカー絞り込み連動の再集計、却下ステータス除外の進捗率・件数・予定／実績工数集計、JST 基準の遅延判定、およびバージョン未設定未完了チケット（総件数＋上位 10 件）を 1 リクエストで返却する。
フロントエンドではプロジェクト詳細画面に「ロードマップ」導線を追加し、進捗バー・件数内訳・工数予実比較・配下チケット一覧（完了／却下の視覚区別）・未設定チケット折りたたみ領域を備えた `projects/roadmap.html` を提供する。

## Technical Context

**Language/Version**: Java 21（`backend` / `frontend`）  
**Primary Dependencies**: Spring Boot 3（Web / Data JPA / Security / Thymeleaf / RestClient）、Jackson  
**Storage**: PostgreSQL 18（既存テーブルの読み取りのみ。新規テーブル・カラム・DDL/DML 変更なし。テスト時は H2 インメモリ DB）  
**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）  
**Target Platform**: Linux コンテナ（Docker Compose）およびデスクトップ Web ブラウザ  
**Project Type**: 2 モジュール構成の Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR Web UI）  
**Performance Goals**: 100 件以上のチケット・10 件以上のバージョンを含むプロジェクトで 2 秒以内の初期表示（SC-004）  
**Constraints**: Bearer JWT 認証および非公開プロジェクト閲覧権限の厳格適用（`403` / `404`）、JST（`Asia/Tokyo`）基準日、却下ステータス集計除外、既存 `/issues` 画面フィルタ仕様は変更しない  
**Scale/Scope**: 新規 REST エンドポイント 1 件（`GET /api/projects/{projectId}/roadmap`）、新規画面 1 画面（`GET /projects/{projectId}/roadmap`）、プロジェクト詳細画面への導線追加、関連設計ドキュメント同期更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合性 | 確認内容（Phase 0 事前 / Phase 1 設計後） |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient.getProjectRoadmap(...)` 経由で `GET /api/projects/{projectId}/roadmap`（JSON/UTF-8、Bearer JWT 必須）を呼び出す。`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/` 等を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | Google Java Style Guide（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | `RoadmapServiceTest`・`RoadmapControllerIntegrationTest`・`RoadmapControllerTest` を追加し、`mvn test checkstyle:check spotless:check` を両モジュールでパスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | 既存テーブルの読み取り専用であり、スキーマ変更・破壊的操作は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | `AuthorizationService`・既存リポジトリ・既存進捗バー/バッジ CSS・既存バージョン管理画面を再利用し、非公開プロジェクトへのアクセスを厳格に拒否する。 |

**Post-Design Gate Result**: 全 5 原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/023-roadmap-view/
├── plan.md              # 本実装計画書
├── research.md          # Phase 0 技術調査・設計判断
├── data-model.md        # Phase 1 DTO・集計ルール定義
├── quickstart.md        # Phase 1 検証・動作確認ガイド
├── contracts/
│   ├── roadmap-api.md   # GET /api/projects/{projectId}/roadmap REST API 契約
│   └── roadmap-ui.md    # GET /projects/{projectId}/roadmap UI 契約
└── tasks.md             # Phase 2 タスク分解（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── RoadmapController.java                   # 新規: GET /api/projects/{projectId}/roadmap
    │   ├── dto/
    │   │   ├── RoadmapIssueItem.java                    # 新規: ロードマップチケット行 DTO
    │   │   ├── RoadmapVersionItem.java                  # 新規: バージョン別進捗サマリー DTO
    │   │   └── RoadmapResponse.java                     # 新規: ロードマップ集約レスポンス DTO
    │   ├── repository/
    │   │   └── TimeEntryRepository.java                 # 更新: sumHoursByIssueIdIn 一括集計クエリ追加
    │   └── service/
    │       └── RoadmapService.java                      # 新規: 権限検証・バージョン/工数/進捗集計・JST Clock 注入
    └── test/java/org/parfait/prjmgr/backend/
        ├── controller/
        │   └── RoadmapControllerIntegrationTest.java    # 新規: 401/403/404・却下除外・トラッカー絞り込み・工数集計統合テスト
        └── service/
            └── RoadmapServiceTest.java                  # 新規: 進捗計算・0件安全・却下除外・JST遅延・工数超過・100件性能テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java                # 更新: getProjectRoadmap 追加
    │   │   ├── controller/
    │   │   │   └── RoadmapController.java               # 新規: GET /projects/{projectId}/roadmap
    │   │   └── dto/
    │   │       └── ApiDtos.java                         # 更新: RoadmapIssueItemDto / RoadmapVersionItemDto / RoadmapResponseDto 追加
    │   └── resources/
    │       ├── static/css/
    │       │   └── style.css                            # 更新: ロードマップ用スタイル（バージョンカード・完了/却下行・超過バッジ等）追加
    │       └── templates/projects/
    │           ├── detail.html                          # 更新: 「ロードマップ」導線ボタン追加
    │           └── roadmap.html                         # 新規: ロードマップ画面テンプレート
    └── test/java/org/parfait/prjmgr/frontend/
        └── controller/
            └── RoadmapControllerTest.java               # 新規: 認証・表示・フィルタ・完了/却下・未設定折りたたみ MockMvc テスト

docs/
├── 03_interface.md                                      # 更新: GET /api/projects/{projectId}/roadmap 仕様追記
├── 04_display.md                                        # 更新: ロードマップ画面一覧・遷移図・構成追記
├── 11_use_manual.md                                     # 更新: ロードマップ利用手順追記
├── 99_implement.md                                      # 更新: ロードマップを実装済みへ更新
└── screens/
    ├── README.md                                        # 更新: SCR-18 目次追加
    └── SCR-18_roadmap.md                                # 新規: ロードマップ画面詳細設計書
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）を維持し、ロードマップ専用の Controller / Service / DTO と Thymeleaf テンプレートを追加する。DB スキーマ変更は行わない。

## Complexity Tracking

> Constitution Check の違反は 0 件のため、特記すべき例外事項はありません。
