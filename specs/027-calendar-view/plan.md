# Implementation Plan: カレンダー表示の追加

**Branch**: `027-calendar-view` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/027-calendar-view/spec.md`

## Summary

チケットの開始予定日・期日およびバージョン（マイルストーン）の期日、登録済みの祝日・休日を日曜日始まり（JST 基準）の月表示・週表示カレンダーで俯瞰できる機能を追加する。
バックエンドに既存の検索仕様（`IssueService.buildSearchSpecification`）・認可（`AuthorizationService`）・バージョン／祝日リポジトリを再利用した専用読み取り API `GET /api/calendar` を新設し、フロントエンドに `GET /calendar` 画面（Thymeleaf SSR＋密集日モーダル用軽量 Vanilla JS）と共通ヘッダー／プロジェクト詳細からの導線を追加する。データベーススキーマ変更は不要。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.x（Web / Data JPA / Security / Thymeleaf）、Maven、Checkstyle、Spotless
**Storage**: PostgreSQL 18（既存テーブル `issues`, `versions`, `holidays`, `projects` の参照のみ。DDL 変更なし。テスト時は H2 インメモリ DB）
**Testing**: JUnit 5、Spring Boot Test（MockMvc / Mockito）
**Target Platform**: Linux コンテナ（Docker Compose：`frontend` + `backend` + `db`）および Windows ローカル開発環境
**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）
**Performance Goals**: 1 期間あたり最大 500 件のチケットを単一 API 呼び出しで取得し、3 秒以内にカレンダー画面を描画
**Constraints**: JST（`Asia/Tokyo`）基準、日曜日始まり（日〜土）、外部 JS カレンダーライブラリ不使用、プロジェクト閲覧権限の厳格な適用
**Scale/Scope**: 1 画面（`/calendar`）＋1 REST エンドポイント（`GET /api/calendar`）＋既存画面 2 箇所（ヘッダー・プロジェクト詳細）への導線追加＋ドキュメント同期

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合状況 | 根拠・対応方針 |
| :--- | :---: | :--- |
| I. バックエンド・フロントエンド分離と REST API 契約 | **PASS** | `frontend` は `BackendApiClient` 経由で `GET /api/calendar`（Bearer JWT 必須・JSON UTF-8）を呼び出し、直接 DB アクセスしない。`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/` を同時更新する。 |
| II. コーディング規約と日本語ドキュメント | **PASS** | Google Java Style（2 スペース・K&R・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを厳守。 |
| III. テスト・品質ゲートの遵守 | **PASS** | `backend`・`frontend` 双方に JUnit / MockMvc テストを追加し、`mvn clean test checkstyle:check spotless:check` を全パスさせる。 |
| IV. データベース整合性とマイグレーション規律 | **PASS** | 既存テーブルの読み取りのみで DDL・マイグレーション変更なし。破壊的操作なし。 |
| V. 最小変更・既存資産の再利用・セキュリティ衛生 | **PASS** | `IssueService.buildSearchSpecification`、`AuthorizationService`、`HolidayRepository`、`VersionRepository`、`GanttController` のフィルタ解析パターンを最大限再利用し、権限チェックを厳格に維持する。 |

**Post-Design Re-check**: Phase 1（`data-model.md`、`contracts/calendar-api.md`、`quickstart.md`）完了後もすべてのゲートに違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/027-calendar-view/
├── plan.md                      # 本ファイル
├── research.md                  # Phase 0: 設計判断・技術調査
├── data-model.md                # Phase 1: DTO・グリッドビューモデル・正規化ルール
├── quickstart.md                # Phase 1: 検証・動作確認ガイド
├── contracts/
│   └── calendar-api.md          # Phase 1: REST API・画面契約
└── checklists/
    └── requirements.md          # 仕様品質チェックリスト
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── CalendarController.java          # 新規: GET /api/calendar
    │   ├── dto/
    │   │   ├── CalendarResponse.java            # 新規: カレンダー API レスポンス
    │   │   ├── CalendarIssueItem.java           # 新規: カレンダーチケット DTO
    │   │   ├── CalendarMilestoneItem.java       # 新規: カレンダーマイルストーン DTO
    │   │   └── CalendarHolidayItem.java         # 新規: カレンダー祝日 DTO
    │   └── service/
    │       └── CalendarService.java             # 新規: 期間計算・検索合成・権限検証・データ集約
    └── test/java/org/parfait/prjmgr/backend/
        ├── controller/
        │   └── CalendarControllerTest.java      # 新規: API 統合テスト（認証・認可・パラメータ）
        └── service/
            └── CalendarServiceTest.java         # 新規: サービス単体テスト（日付範囲・JST・権限・上限）

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java        # 更新: getCalendar(...) 追加
    │   │   ├── controller/
    │   │   │   └── CalendarController.java      # 新規: GET /calendar・グリッド構築・折りたたみ
    │   │   └── dto/
    │   │       └── ApiDtos.java                 # 更新: Calendar*Dto レコード追加
    │   └── resources/
    │       ├── static/css/
    │       │   └── style.css                    # 更新: カレンダーグリッド・マーカー・モーダル用スタイル
    │       └── templates/
    │           ├── calendar/
    │           │   └── index.html               # 新規: カレンダー画面（月／週表示・フィルタ・モーダル）
    │           ├── fragments/
    │           │   └── layout.html              # 更新: ヘッダーに「カレンダー」リンク追加
    │           └── projects/
    │               └── detail.html              # 更新: プロジェクト詳細に「カレンダー」ボタン追加
    └── test/java/org/parfait/prjmgr/frontend/
        └── controller/
            └── CalendarControllerTest.java      # 新規: 画面表示・グリッド・折りたたみ・条件維持テスト

docs/
├── 03_interface.md                              # 更新: GET /api/calendar 仕様追記
├── 04_display.md                                # 更新: カレンダー画面定義・遷移図追記
├── 05_uml.md                                    # 更新: CalendarController / CalendarService 反映
├── 06_file.md                                   # 更新: 新規ファイル一覧追記
├── 11_use_manual.md                             # 更新: カレンダー利用手順追記
├── 99_implement.md                              # 更新: 実装済み機能ステータス更新
└── screens/
    ├── README.md                                # 更新: 画面詳細設計書目次へ追加
    └── SCR-021-calendar.md                      # 新規: カレンダー画面詳細設計書
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）および既存の `GanttController` / `GanttService`・`ActivityController` / `ActivityService` と同一のパッケージ・レイヤ構造を採用する。新規モジュールや DB マイグレーションは追加しない。

## Complexity Tracking

Constitution Check に違反はないため該当なし。
