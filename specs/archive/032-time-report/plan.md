# Implementation Plan: 工数集計・予実レポートの実装

**Branch**: `032-time-report` | **Date**: 2026-12-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/032-time-report/spec.md`

## Summary

既存の `time_entries`・`issues`・`projects`・`users`・`trackers`・`versions` データから動的に集計する **工数集計・予実レポート機能** を追加する（新規 DB テーブル不要）。
Backend に `TimeReportService` / `TimeReportController`（多軸集計＋期間推移 API、予実比較 API）を実装し、Frontend に `/time-entries/report` 専用画面（タブ 1：多軸集計・期間推移＋「集計CSV」、タブ 2：予実比較＋「予実CSV」、セッション検索条件保持対応）を追加する。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.x（Web / Data JPA / Security / Thymeleaf）、Maven、Checkstyle、Spotless
**Storage**: PostgreSQL 18（既存テーブル読み取り専用集計・DDL 変更なし、テスト時 H2）
**Testing**: JUnit 5、Spring Boot Test（MockMvc / Mockito）
**Target Platform**: Linux コンテナ（Docker Compose）および Windows ローカル開発環境
**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）
**Performance Goals**: 閲覧可能プロジェクトの事前解決と一括ロードにより N+1 クエリを発生させない
**Constraints**: 親子チケットの予定工数二重計上防止、予定工数 0/未設定時のゼロ除算回避、UTF-8 BOM 付き CSV＋数式インジェクション無害化、非公開プロジェクトの厳格分離
**Scale/Scope**: Backend 新規サービス 1・コントローラ 1・DTO 6、Frontend 新規コントローラ 1・CSV フォーマッタ 1・テンプレート 1 ＋既存画面・検索条件ストア拡張、テスト＋設計書同期

## Constitution Check

| 原則 | 適合状況 | 根拠・対応方針 |
| :--- | :---: | :--- |
| I. バックエンド・フロントエンド分離と REST API 契約 | **PASS** | `frontend` は `BackendApiClient` 経由で `/api/time-entries/report/**`（Bearer JWT 必須）を呼び出す。`docs/03_interface.md`, `docs/04_display.md`, `docs/screens/SCR-27_time_report.md` 等を同時更新する。 |
| II. コーディング規約と日本語ドキュメント | **PASS** | Google Java Style（2 スペース・K&R・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを厳守。 |
| III. テスト・品質ゲートの遵守 | **PASS** | Backend 統合テスト・Frontend MockMvc／CSV テストを追加し、両モジュールで `mvn test checkstyle:check spotless:check` 全パスを確認。 |
| IV. データベース整合性とマイグレーション規律 | **PASS** | 既存テーブルの読み取り専用集計のため DDL 変更・破壊的操作なし。 |
| V. 最小変更・既存資産の再利用・セキュリティ衛生 | **PASS** | 既存の `AuthorizationService`・`SearchFilterSessionStore`・`TimeEntry`・`Issue` 資産を再利用し、Backend 側で権限境界を強制する。 |

**Post-Design Re-check**: Phase 1 完了後もすべてのゲートに違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/032-time-report/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── time-report-api.md
└── checklists/
    └── requirements.md
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── TimeReportController.java                # 新規: /api/time-entries/report/**
    │   ├── dto/
    │   │   ├── TimeBudgetIssueRow.java                  # 新規: チケット別予実明細 DTO
    │   │   ├── TimeBudgetProjectRow.java                # 新規: プロジェクト別予実サマリー DTO
    │   │   ├── TimeBudgetReportResponse.java            # 新規: 予実比較レポートレスポンス DTO
    │   │   ├── TimeReportBreakdownRow.java              # 新規: 集計軸別内訳行 DTO
    │   │   ├── TimeReportPeriodRow.java                 # 新規: 期間推移行 DTO
    │   │   └── TimeReportSummaryResponse.java           # 新規: 多軸集計・期間推移レスポンス DTO
    │   └── service/
    │       └── TimeReportService.java                   # 新規: 多軸集計・期間推移・予実比較ロジック
    └── test/java/org/parfait/prjmgr/backend/
        └── TimeReportIntegrationTest.java               # 新規: 多軸集計・予実二重計上防止・権限テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java                # 更新: getTimeReportSummary / getTimeBudgetReport 追加
    │   │   ├── controller/
    │   │   │   └── TimeReportController.java            # 新規: /time-entries/report, /export-summary, /export-budget
    │   │   ├── dto/
    │   │   │   └── ApiDtos.java                         # 更新: 工数レポート DTO 群追加
    │   │   ├── service/
    │   │   │   └── TimeReportCsvExporter.java           # 新規: UTF-8 BOM 付き CSV 生成・数式無害化
    │   │   └── web/
    │   │       └── SearchFilterSessionStore.java        # 更新: SCREEN_TIME_REPORT 定数追加
    │   └── resources/templates/time-entries/
    │       ├── index.html                               # 更新: 「工数レポート」ボタン追加
    │       └── report.html                              # 新規: 多軸集計／予実比較 2 タブ画面
    └── test/java/org/parfait/prjmgr/frontend/
        ├── controller/
        │   └── TimeReportControllerTest.java            # 新規: レポート描画・タブ・検索保持・CSV 出力テスト
        └── service/
            └── TimeReportCsvExporterTest.java           # 新規: BOM・日本語列・数式インジェクション無害化テスト

docs/
├── 03_interface.md                                      # 更新: /api/time-entries/report/** 追記
├── 04_display.md                                        # 更新: 工数集計・予実レポート追記
├── 11_use_manual.md                                     # 更新: 工数レポート利用手順追記
└── screens/
    ├── README.md                                        # 更新: SCR-27 目次追加
    ├── SCR-20_time_entries.md                           # 更新: 「工数レポート」導線追記（存在する場合）
    └── SCR-27_time_report.md                            # 新規: 工数集計・予実レポート詳細設計書
```

## Complexity Tracking

Constitution Check に違反はないため該当なし。
