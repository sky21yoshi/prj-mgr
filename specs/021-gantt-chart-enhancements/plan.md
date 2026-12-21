# Implementation Plan: ガントチャート機能拡張（祝日・休日表示、表示件数選択、イナズマ線）

**Branch**: `021-gantt-chart-enhancements` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/021-gantt-chart-enhancements/spec.md`

## Summary

既存のガントチャート画面（`020-gantt-chart`）およびチケット一覧画面に対して、以下の 3 つの機能拡張を実施する。

1. **祝日・休日マスタ管理とガントチャート表現**: PostgreSQL 18 に `holidays` テーブル（`DDL/01_create_tables.sql` および既存環境向け冪等マイグレーション `DDL/07_create_holidays.sql`、2026〜2028 年日本の国民の祝日初期データ）を新設し、REST API（`/api/holidays`）およびシステム管理者向け管理画面（`/admin/holidays`）を提供する。`GET /api/gantt` に `holidays` を含めて返却し、日単位ガントチャート上で祝日・休日列の背景色・ヘッダー強調・名称確認を行う。
2. **一覧表示件数の選択**: ガントチャート画面（`/gantt`、既定 `100` 件）およびチケット一覧画面（`/issues`、既定 `20` 件）の双方で、共通の選択肢（`20 / 50 / 100 / 200 / 500` 件）から表示件数を切り替え可能にする。`GET /api/gantt` に `limit` パラメータを追加し、チケット一覧は既存の `Pageable`（`size`）を活用する。
3. **イナズマ線（進捗線）の描画オプション＋任意基準日指定**: ガントチャートのツールバーに「イナズマ線を表示」チェックボックス（初期 OFF）および任意基準日入力欄（初期値：JST 当日）を追加し、`.gantt-body` 内のタイムライン領域へ `<svg>` オーバーレイで折れ線を描画する。粒度切替・期間移動・親折りたたみ・実績バー ON/OFF・基準日変更のすべてに完全追従させる。

## Technical Context

**Language/Version**: Java 21（`backend` / `frontend`）、ES6+ Vanilla JavaScript / CSS3 / Inline SVG  
**Primary Dependencies**: Spring Boot 3（Web / Data JPA / Security / Thymeleaf / RestClient）、Jackson  
**Storage**: PostgreSQL 18（新規テーブル `holidays` を `DDL/01_create_tables.sql`・`DDL/07_create_holidays.sql`・`DML/01_initial_data.sql` に追加。テスト時は H2 インメモリ DB）  
**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）  
**Target Platform**: Linux コンテナ（Docker Compose：`frontend` / `backend` / `db`）およびデスクトップ Web ブラウザ  
**Project Type**: 2 モジュール構成の Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR Web UI）  
**Performance Goals**: 100 件チケット表示において祝日描画およびイナズマ線 ON/OFF 切替を含め 2 秒以内（SC-005）  
**Constraints**: 外部 CDN・npm ビルド非依存、Bearer JWT 認証およびシステム管理者認可厳守、祝日変更は管理者のみ、表示件数上限 500 件  
**Scale/Scope**: 新規テーブル 1 つ、新規 REST コントローラ 1 つ（`/api/holidays`）、既存 API 拡張 1 つ（`GET /api/gantt`）、新規画面 1 つ（`/admin/holidays`）、既存画面拡張 2 つ（`/gantt`, `/issues`）、関連設計ドキュメント同期更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合性 | 確認内容（Phase 0 事前 / Phase 1 設計後） |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | 祝日管理およびガントチャート拡張はすべて REST API（`/api/holidays`, `/api/gantt`, `/api/issues`、JSON/UTF-8、Bearer JWT 必須）経由で通信。エラーは `ErrorResponse` 統一、`docs/02_table_design.md`・`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | Google Java Style Guide（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | `HolidayService` / `HolidayController` / `GanttService` / `GanttController` / `AdminHolidayController` / `IssueController` の単体・統合テストを追加・更新し、`mvn test checkstyle:check spotless:check` を全件パスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | `DDL/01_create_tables.sql` へ `holidays` テーブルを追加し、既存環境向け冪等マイグレーション `DDL/07_create_holidays.sql`（`CREATE TABLE IF NOT EXISTS`＋`ON CONFLICT DO NOTHING`）と `DML/01_initial_data.sql` を整合させる。破壊的操作なし。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | `AuthorizationService.requireSystemAdmin`、`AdminUserController` の管理者画面パターン、`GanttService`・`IssueController` の既存構造を再利用し、変更範囲を最小限にとどめる。 |

**Post-Design Gate Result**: 全 5 原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/021-gantt-chart-enhancements/
├── plan.md                                 # 本実装計画書
├── research.md                             # Phase 0 技術調査・設計判断
├── data-model.md                           # Phase 1 テーブル・DTO・導出ロジック定義
├── quickstart.md                           # Phase 1 検証・動作確認ガイド
├── contracts/
│   ├── holiday-gantt-api.md                # /api/holidays CRUD および GET /api/gantt 拡張契約
│   └── gantt-enhancements-ui.md            # /admin/holidays、/gantt 拡張、/issues 件数選択 UI 契約
└── tasks.md                                # Phase 2 タスク分解（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                                 # 更新: holidays テーブル定義追加
└── 07_create_holidays.sql                               # 新規: 既存環境向け冪等マイグレーション＋2026〜2028年祝日初期データ

DML/
└── 01_initial_data.sql                                  # 更新: 2026〜2028年日本の国民の祝日（振替休日・国民の休日含む）冪等投入

backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   ├── GanttController.java                     # 更新: limit クエリパラメータ追加
    │   │   └── HolidayController.java                   # 新規: GET/POST/PUT/DELETE /api/holidays
    │   ├── dto/
    │   │   ├── GanttHolidayItem.java                    # 新規: ガントチャート用祝日 DTO
    │   │   ├── GanttResponse.java                       # 更新: holidays フィールド追加
    │   │   ├── HolidayRequest.java                      # 新規: 祝日登録・更新リクエスト DTO
    │   │   └── HolidayResponse.java                     # 新規: 祝日レスポンス DTO
    │   ├── entity/
    │   │   └── Holiday.java                             # 新規: holidays テーブル JPA エンティティ
    │   ├── repository/
    │   │   └── HolidayRepository.java                   # 新規: 日付昇順・範囲・重複検索メソッド
    │   └── service/
    │       ├── GanttService.java                        # 更新: limit 対応（既定 100、上限 500）＋ holidays 返却
    │       └── HolidayService.java                      # 新規: 管理者認可・重複チェック・CRUD
    └── test/java/org/parfait/prjmgr/backend/
        ├── controller/
        │   ├── GanttControllerIntegrationTest.java      # 更新: limit 指定および holidays 返却テスト追加
        │   └── HolidayControllerIntegrationTest.java    # 新規: 管理者 CRUD・一般ユーザー 403・重複 409 テスト
        └── service/
            └── GanttServiceTest.java                    # 更新: limit 正規化・holidays 連携テスト追加

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java                # 更新: 祝日 CRUD メソッド追加、getGantt に limit 引数追加
    │   │   ├── controller/
    │   │   │   ├── AdminHolidayController.java          # 新規: /admin/holidays（管理者専用 CRUD）
    │   │   │   ├── GanttController.java                 # 更新: limit パラメータ解析・許容値補正（既定 100）
    │   │   │   └── IssueController.java                 # 更新: size パラメータ解析・許容値補正（既定 20）
    │   │   └── dto/
    │   │       └── ApiDtos.java                         # 更新: HolidayDto / HolidayRequest / GanttHolidayItemDto 追加、GanttResponseDto 拡張
    │   └── resources/
    │       ├── static/
    │       │   ├── css/
    │       │   │   └── gantt.css                        # 更新: 祝日・休日背景／ヘッダー強調、イナズマ線 SVG、凡例スタイル追加
    │       │   └── js/
    │       │       └── gantt-chart.js                   # 更新: 祝日マップ描画・名称ツールチップ、イナズマ線 SVG 描画・基準日追従
    │       └── templates/
    │           ├── admin/
    │           │   └── holidays.html                    # 新規: 祝日・休日管理画面テンプレート
    │           ├── fragments/
    │           │   └── layout.html                      # 更新: 管理者メニューに「祝日管理」導線追加
    │           ├── gantt/
    │           │   └── index.html                       # 更新: 表示件数セレクト、イナズマ線 ON/OFF＋基準日入力、凡例追加
    │           └── issues/
    │               └── list.html                        # 更新: 表示件数セレクト追加、ページングリンクへ size 引き継ぎ
    └── test/java/org/parfait/prjmgr/frontend/
        └── controller/
            ├── AdminHolidayControllerTest.java          # 新規: 管理者専用認可・CRUD・バリデーションテスト
            ├── GanttControllerTest.java                 # 更新: limit 選択・許容外補正テスト追加
            └── IssueListSizeControllerTest.java         # 新規: チケット一覧 size 選択・ページング引き継ぎ・補正テスト

docs/
├── 02_table_design.md                                   # 更新: holidays テーブル定義追記
├── 03_interface.md                                      # 更新: /api/holidays 仕様追記、GET /api/gantt 拡張反映
├── 04_display.md                                        # 更新: 祝日管理画面追加、ガントチャート・チケット一覧更新
├── 11_use_manual.md                                     # 更新: 祝日管理・表示件数選択・イナズマ線利用手順追記
├── 99_implement.md                                      # 更新: ガントチャート拡張内容の反映
└── screens/
    ├── README.md                                        # 更新: SCR-20 リンク・ヘッダー導線追記
    ├── SCR-10_issues_list.md                            # 更新: 表示件数選択追記
    ├── SCR-19_gantt.md                                  # 更新: 祝日表示・表示件数選択・イナズマ線追記
    └── SCR-20_admin_holidays.md                         # 新規: 祝日・休日管理画面詳細設計書
```

**Structure Decision**: 既存の `DDL/`・`DML/`・`backend/`・`frontend/`・`docs/` の構成を維持し、新規テーブル `holidays` のマイグレーションと管理者画面を既存パターン（`AdminUserController` / `06_create_github_repositories.sql`）に統一して追加する。

## Complexity Tracking

> Constitution Check の違反は 0 件のため、特記すべき例外事項はありません。
