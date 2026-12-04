# Implementation Plan: チケットテンプレートの改善

**Branch**: `006-issue-template-improvements` | **Date**: 2026-12-04 | **Spec**: [spec.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/spec.md)

**Input**: Feature specification from `/specs/006-issue-template-improvements/spec.md`

## Summary

既存のチケットテンプレート機能（一覧・登録・編集・一括起票）および通常の新規チケット起票画面を拡張し、以下を実現する。

1. **一括起票画面の改善 (`/issues/bulk-new`)**: 選択テンプレートの明細プレビュー表示、明細単位の起票対象 ON/OFF および題名・担当者・予定工数の個別上書き、1件目を親・2件目以降を子とする親子セット同時起票（共通親チケット併用可）。
2. **プレースホルダー変数展開 (`{{変数名}}`)**: テンプレート明細の題名・説明内の `{{変数名}}` を自動検出し、一括起票画面および通常の新規起票画面で変数入力欄を提示してリアルタイム展開・起票（未入力時は空文字置換）。
3. **通常の新規チケット起票画面 (`/issues/new`)**: 画面上部に「テンプレートから入力」セレクトボックスを設け、選択時に先頭明細のトラッカー・ステータス・優先度・題名・説明・予定工数をフォームへ自動適用。
4. **テンプレート登録・編集・一覧の改善 (`/issue-templates/**`)**: 明細「説明」の複数行（`<textarea>`）対応、明細行の上下並び替えボタン追加、一覧画面からの「複製して新規作成」（複製元を初期入力した `/issue-templates/new` 表示）追加。

DB スキーマ（DDL）の変更は不要であり、既存の `issue_templates` / `issue_template_items` テーブルをそのまま利用する。バックエンドの `POST /api/issue-templates/{id}/bulk-create` は既存クライアント互換性を保ちつつ明細オーバーライド配列・親子セットフラグ・変数マップを受け取れるよう拡張する。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.5.0, Spring Web, Spring Security, Spring Data JPA (Backend) / Spring Boot 3.5.0, Thymeleaf, RestClient (Frontend)
**Storage**: PostgreSQL 18（テスト時 H2 インメモリ DB） — DDL 変更なし
**Testing**: JUnit 5 + Spring Boot Test (`MockMvc`), Maven (`mvn test`, `checkstyle:check`, `spotless:check`)
**Target Platform**: Linux コンテナ (Docker Compose) / Windows 開発環境
**Project Type**: マルチモジュール Web アプリケーション（`backend/` REST API + `frontend/` SSR Thymeleaf）
**Performance Goals**: テンプレート一覧・起票フォームの画面描画および一括起票 API 応答 1 秒以内（通常利用範囲：1 テンプレートあたり数件〜数十件の明細）
**Constraints**: Google Java Style Guide 準拠（2スペースインデント、120文字以内、ワイルドカード import 禁止）、Checkstyle / Spotless パス必須、既存一括起票 API の後方互換性維持、REST API での JWT 認証・プロジェクト権限チェック維持
**Scale/Scope**: 1 テンプレートあたり 1〜50 明細程度、変更対象は既存 `backend/` および `frontend/` モジュール内のテンプレート・チケット関連クラス/HTML に限定

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **I. 責任分離と API 通信**: フロントエンドは直接 DB へアクセスせず、バックエンドの REST API（`BackendApiClient` 経由）でテンプレート取得・一括起票を行う。画面内プレビュー・変数展開等の UI 補助は Thymeleaf 上の軽量 Vanilla JS で行い、最終的なバリデーション・チケット作成はバックエンド API が責任を持つ。 → **PASS**
- **II. 厳格なコーディング規約と静的解析**: 変更するすべての Java コードで Google Java Style（2スペースインデント、ワイルドカード import 禁止、日本語 Javadoc）および Checkstyle / Spotless をパスさせる。 → **PASS**
- **III. テストによる品質保証**: バックエンド（`IssueTemplateController` / `IssueTemplateService` の明細選択・個別上書き・親子セット起票・変数展開・バリデーション）およびフロントエンド（`IssueController` / `IssueTemplateController` の複製画面・`/issues/new` テンプレートモデル・`/issues/bulk-new` 送信）の JUnit テストを追加・パスさせる。 → **PASS**
- **IV. データベースとモデル整合性**: `issue_templates` および `issue_template_items` の既存カラム（`description` は `TEXT` 型、`display_order` カラム既存）をそのまま活用し、DDL 変更なしで要件を満たす。 → **PASS**
- **V. シンプルさと最小限の変更**: 新規ライブラリやビルドツールは導入せず、既存の `IssueTemplateService`, `IssueTemplateController`, `IssueController`, Thymeleaf テンプレートとインライン JS のみで実装する。 → **PASS**

## Project Structure

### Documentation (this feature)

```text
specs/006-issue-template-improvements/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output
│   └── issue-template-api.md
├── checklists/
│   └── requirements.md
└── tasks.md             # Phase 2 output (/speckit-tasks)
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── dto/
│   │   ├── BulkIssueCreateRequest.java        # 明細選択・上書き・親子セット・変数指定を追加
│   │   └── BulkIssueItemOverride.java         # 新規: 明細行ごとの選択/題名/担当者/予定工数上書き DTO
│   └── service/
│       └── IssueTemplateService.java          # 一括起票ロジック拡張（個別調整・変数置換・親子セット起票）
└── src/test/java/org/parfait/prjmgr/backend/
    └── controller/
        └── IssueTemplateBulkImprovementTest.java  # 新規: 拡張仕様の結合テスト

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── dto/ApiDtos.java                       # BulkIssueCreateRequest / BulkIssueItemOverride 拡張
│   └── controller/
│       ├── IssueTemplateController.java       # 複製用 GET /issue-templates/new?copyFrom={id} 対応
│       └── IssueController.java               # /issues/new へ有効テンプレート一覧連携、/issues/bulk-new 拡張
├── src/main/resources/templates/
│   ├── issue-templates/
│   │   ├── list.html                          # 「複製して新規作成」ボタン追加
│   │   └── form.html                          # 説明 textarea 化・明細行上下移動ボタン追加
│   └── issues/
│       ├── form.html                          # 上部に「テンプレートから入力」＋変数入力欄追加
│       └── bulk-form.html                     # 明細プレビュー・チェックON/OFF・個別上書き・変数・親子オプション追加
└── src/test/java/org/parfait/prjmgr/frontend/
    └── controller/
        └── IssueTemplateUxControllerTest.java # 新規: 複製・単発適用・一括改善の画面テスト
```

**Structure Decision**: 既存の `backend/`（REST API）＋ `frontend/`（Spring MVC + Thymeleaf）2 モジュール構成をそのまま維持し、新規テーブルや新規外部依存は追加しない。
