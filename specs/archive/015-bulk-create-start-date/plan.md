# Implementation Plan: テンプレート一括チケット起票画面への開始日追加

**Branch**: `015-bulk-create-start-date` | **Date**: 2026-12-15 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/015-bulk-create-start-date/spec.md`

## Summary

テンプレートから一括チケット起票画面（`/issues/bulk-new`）の上部共通項目エリアに「開始日（共通・任意）」（初期値空欄）を追加し、一括起票されるすべての対象チケット（親子セット同時起票時の親・子を含む）へ指定した開始日を反映する。

Backend の `BulkIssueCreateRequest` と Frontend の `ApiDtos.BulkIssueCreateRequest` に任意の `LocalDate startDate` を後方互換を保って追加し、`IssueTemplateService.bulkCreateIssues` から `IssueRequest` へ引き渡す。Frontend の `IssueController.bulkCreate` では日付文字列を明示的に検証し、不正形式時は Backend API を呼ばずフラッシュエラーでリダイレクトする。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot（Web / Data JPA / Security / Validation）、Thymeleaf（SSR）、Spring `RestClient`

**Storage**: PostgreSQL 18（既存 `issues.start_date` カラムを利用、スキーマ変更なし）、単体・統合テストは H2 インメモリ DB

**Testing**: JUnit 5、Spring MockMvc、`@SpringBootTest` / `@WebMvcTest`、Mockito、Checkstyle、Spotless

**Target Platform**: Docker Compose（`frontend` / `backend` / `db` コンテナ構成、Linux / Windows ローカル開発）

**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）

**Performance Goals**: 既存の一括起票処理に日付フィールド 1 件を引き渡すのみで追加クエリや処理負荷増加はゼロ

**Constraints**:
- DB スキーマ変更・DDL 変更なし
- 既存 API リクエスト JSON・DTO コンストラクタとの後方互換性を維持（`startDate` 省略時は `null`）
- 共通項目のみとし、明細行ごとの個別開始日・期日・テンプレート定義マスタ変更は対象外
- 不正な日付形式時は 1 件も登録せず分かりやすいエラーを通知すること

**Scale/Scope**: Backend 2 クラス（`BulkIssueCreateRequest`, `IssueTemplateService`）、Frontend 3 ファイル（`ApiDtos`, `IssueController`, `templates/issues/bulk-form.html`）、テスト 2 クラス、設計書同期（`docs/03_interface.md`, `docs/04_display.md`, `docs/11_use_manual.md`, `docs/99_implement.md`）

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価（Phase 0 前） | 評価（Phase 1 設計後） | 確認内容 |
| :--- | :--- | :--- | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | `BulkIssueCreateRequest` への任意 `startDate` 追加のみで既存 REST JSON 契約・JWT 認証を維持。`docs/03_interface.md`・`docs/04_display.md` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | PASS | Google Java Style Guide（2 スペース、K&R、ワイルドカード import 禁止）および日本語 Javadoc・コメント・設計書を遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | PASS | `backend`・`frontend` 双方にテストを追加し、`mvn clean spotless:apply test checkstyle:check spotless:check` 全パス・0 違反を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | 既存 `issues.start_date` カラムのみ使用し、DDL・マイグレーション変更は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存の一括起票フロー・認可チェック・二重送信防止トークンをそのまま再利用し、最小限の差分で実装する。 |

## Project Structure

### Documentation (this feature)

```text
specs/015-bulk-create-start-date/
├── plan.md                                  # 本ファイル
├── research.md                              # Phase 0 技術調査・設計判断
├── data-model.md                            # Phase 1 DTO・バリデーション仕様
├── quickstart.md                            # Phase 1 検証手順ガイド
├── contracts/
│   └── bulk-create-start-date-api.md        # Phase 1 API・画面 UI 契約
└── tasks.md                                 # Phase 2 タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── dto/
│   │   └── BulkIssueCreateRequest.java              # startDate 追加および 5/8 引数互換コンストラクタ維持
│   └── service/
│       └── IssueTemplateService.java                # bulkCreateIssues で request.startDate() を IssueRequest へ設定
└── src/test/java/org/parfait/prjmgr/backend/
    └── IssueTemplateIntegrationTest.java            # 共通開始日指定あり/なし・親子セット・不正日付 400 の統合テスト追加

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── dto/
│   │   └── ApiDtos.java                             # BulkIssueCreateRequest へ startDate および 5/8 引数互換コンストラクタ追加
│   └── controller/
│       └── IssueController.java                     # bulkCreate で startDate 受け取り・YYYY-MM-DD パース検証・API 送信
├── src/main/resources/templates/issues/
│   └── bulk-form.html                               # 「担当者（共通・任意）」横へ「開始日（共通・任意）」(type="date", 初期空欄) 追加
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── FrontendControllersTest.java                 # 画面の開始日欄表示・POST 時の startDate 送信/空欄/不正日付エラー検証追加

docs/
├── 03_interface.md                                  # POST /api/issue-templates/{id}/bulk-create の startDate 仕様追記
├── 04_display.md                                    # 一括チケット起票画面の「開始日（共通・任意）」追記
├── 11_use_manual.md                                 # 一括チケット起票時の開始日指定手順追記
└── 99_implement.md                                  # 実装状況メモ更新
```

**Structure Decision**: 既存の `backend/`・`frontend/` 2 モジュール構成と既存の一括起票エンドポイント・画面をそのまま拡張し、新規クラスを増やさず最小変更で実現する。

## Complexity Tracking

Constitution Check に違反項目はないため記載不要。
