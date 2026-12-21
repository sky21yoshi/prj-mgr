# Implementation Plan: ガントチャート描画機能

**Branch**: `020-gantt-chart` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/020-gantt-chart/spec.md`

## Summary

`prj-mgr` にプロジェクト・チケットの工程表を視覚的に確認できるガントチャート描画機能を追加する。
バックエンドに専用 REST API `GET /api/gantt`（`GanttController` / `GanttService`）を新設し、既存の認可チェック（`AuthorizationService`）およびチケット検索条件を再利用して、親子階層＋開始予定日昇順で並べ替えた最大 500 件のチケット、遅延判定、対象バージョン（マイルストーン）、JST 当日基準日、および初期表示期間を一括返却する。
フロントエンドには専用画面 `GET /gantt`（`GanttController` + `gantt/index.html`）と外部ライブラリ非依存の Vanilla JS/CSS（`gantt-chart.js`, `gantt.css`）を追加し、単一スクロールコンテナ＋Sticky 左ペイン方式によって左右の行高さ・縦スクロールずれ 0 件を構造的に保証したうえで、予定バー・進捗率・2 段実績バー（ON/OFF 切替）・遅延強調・マイルストーン・今日ライン・粒度切替（日／週／月）・期間移動・親子折りたたみ・ツールチップを提供する。

## Technical Context

**Language/Version**: Java 21（バックエンド・フロントエンド共通）、クライアント描画は ES6+ Vanilla JavaScript / CSS3  
**Primary Dependencies**: Spring Boot 3（Web / Data JPA / Security / Thymeleaf / RestClient）、Jackson  
**Storage**: PostgreSQL 18（既存テーブルの読み取りのみ。新規テーブル・カラム追加・DDL 変更なし。テスト時は H2 インメモリ DB）  
**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）  
**Target Platform**: Linux コンテナ（Docker Compose：`frontend` / `backend` / `db`）およびデスクトップ Web ブラウザ  
**Project Type**: 2 モジュール構成の Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR Web UI）  
**Performance Goals**: 100 件のチケット（親子階層含む）において初期表示および絞り込み・粒度切替の再描画が 2 秒以内（SC-002）  
**Constraints**: 外部 CDN・npm ビルド非依存、Bearer JWT 認証およびロール／公開プロジェクト認可厳守、1 回の描画上限 500 件（超過時は先頭 500 件描画＋警告表示）、JST（`Asia/Tokyo`）基準日  
**Scale/Scope**: 新規 REST エンドポイント 1 件（`GET /api/gantt`）、新規画面 1 画面（`GET /gantt`）、既存画面導線追加 2 箇所（共通ヘッダー・プロジェクト詳細）、関連設計ドキュメント同期更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合性 | 確認内容（Phase 0 事前 / Phase 1 設計後） |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient` 経由で `GET /api/gantt`（JSON/UTF-8、Bearer JWT 必須）を呼び出す。エラーは既存 `ErrorResponse` 形式を使用。実装完了時に `docs/03_interface.md`・`docs/04_display.md`・`docs/screens/SCR-*.md` 等を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | Google Java Style Guide（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | `backend`（`GanttService` / `GanttController` の単体・MockMvc 統合テスト）および `frontend`（`GanttController` の MockMvc テスト）を追加し、`mvn test` / `mvn checkstyle:check` / `mvn spotless:check` を全件パスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | 既存テーブルの読み取り専用であり、スキーマ変更・破壊的操作は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | `AuthorizationService`・`IssueService` の検索述語および階層構築ロジック、`IssueController` のフィルタ解析パターンを再利用する。非公開プロジェクトの閲覧権限チェックを厳格に行い、機密情報は扱わない。 |

**Post-Design Gate Result**: 全 5 原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/020-gantt-chart/
├── plan.md              # 本実装計画書
├── research.md          # Phase 0 技術調査・設計判断
├── data-model.md        # Phase 1 DTO・業務ルール・導出ロジック定義
├── quickstart.md        # Phase 1 検証・動作確認ガイド
├── contracts/
│   ├── gantt-api.md     # GET /api/gantt REST API 契約
│   └── gantt-ui.md      # GET /gantt 画面・UI インタラクション契約
└── tasks.md             # Phase 2 タスク分解（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── GanttController.java                 # 新規: GET /api/gantt
    │   ├── dto/
    │   │   ├── GanttIssueItem.java                  # 新規: ガントチャート行 DTO
    │   │   ├── GanttMilestoneItem.java              # 新規: マイルストーン DTO
    │   │   └── GanttResponse.java                   # 新規: ルートレスポンス DTO
    │   ├── repository/
    │   │   └── VersionRepository.java               # 更新: 複数プロジェクト ID 向け取得メソッド追加
    │   └── service/
    │       ├── GanttService.java                    # 新規: 権限検証・階層ソート・500件上限・期間/遅延算出
    │       └── IssueService.java                    # 更新: 共通検索 Specification 構築の再利用整理（最小変更）
    └── test/java/org/parfait/prjmgr/backend/
        ├── controller/
        │   └── GanttControllerIntegrationTest.java  # 新規: 認可・フィルタ・500件上限・マイルストーン統合テスト
        └── service/
            └── GanttServiceTest.java                # 新規: 階層ソート・循環参照・JST遅延・期間算出単体テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java            # 更新: getGantt(...) メソッド追加
    │   │   ├── controller/
    │   │   │   └── GanttController.java             # 新規: GET /gantt（フィルタ解析・モデル構築）
    │   │   └── dto/
    │   │       └── ApiDtos.java                     # 更新: GanttResponseDto / GanttIssueItemDto / GanttMilestoneItemDto 追加
    │   └── resources/
    │       ├── static/
    │       │   ├── css/
    │       │   │   └── gantt.css                    # 新規: Sticky 左ペイン・2段予実バー・週末/今日ライン・ツールチップ
    │       │   └── js/
    │       │       └── gantt-chart.js               # 新規: 描画・日/週/月切替・期間移動・折りたたみ・実績ON/OFF・ツールチップ
    │       └── templates/
    │           ├── fragments/
    │           │   └── layout.html                  # 更新: ヘッダーに「ガントチャート」導線追加
    │           ├── projects/
    │           │   └── detail.html                  # 更新: 操作ボタン群に「ガントチャート」導線追加
    │           └── gantt/
    │               └── index.html                   # 新規: ガントチャート画面テンプレート
    └── test/java/org/parfait/prjmgr/frontend/
        └── controller/
            └── GanttControllerTest.java             # 新規: 認証・デフォルト未クローズ・プロジェクト初期絞り込み・異常値処理テスト

docs/
├── 01_overview.md                                   # 確認・必要に応じ更新
├── 03_interface.md                                  # 更新: GET /api/gantt 仕様追記
├── 04_display.md                                    # 更新: 画面一覧・画面遷移図・ガントチャート画面定義追記
├── 06_file.md                                       # 更新: 新規ファイル一覧追記
├── 11_use_manual.md                                 # 更新: ガントチャート利用手順追記
└── screens/
    ├── README.md                                    # 更新: ガントチャート画面設計書リンク追記
    └── SCR-016-gantt-chart.md                       # 新規: ガントチャート画面詳細設計書（既存採番に合わせて調整）
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）を維持し、ガントチャート専用の Controller / Service / DTO / テンプレート / 静的アセット（`gantt.css`, `gantt-chart.js`）を最小限の影響範囲で追加する。データベース DDL/DML の変更は不要。

## Complexity Tracking

> Constitution Check の違反は 0 件のため、特記すべき例外事項はありません。
