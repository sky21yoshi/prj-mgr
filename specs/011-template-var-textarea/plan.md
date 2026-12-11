# Implementation Plan: チケットテンプレート説明欄プレースホルダー変数の複数行入力対応

**Branch**: `011-template-var-textarea` | **Date**: 2026-12-11 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/011-template-var-textarea/spec.md`

## Summary

テンプレート一括起票画面（`frontend/src/main/resources/templates/issues/bulk-form.html`）および通常の新規チケット起票画面（`frontend/src/main/resources/templates/issues/form.html`）において、テンプレート明細の**説明欄のみ**に出現するプレースホルダー変数（`{{変数名}}`）の入力欄を単一行 `<input type="text">` から複数行 `<textarea>`（初期 3 行・縦リサイズ可・全幅表示）へ変更する。題名に出現する変数（題名のみ、および題名と説明の両方に共通する変数）は単一行 `<input type="text">` を維持する。

既存のバックエンド REST API・DB スキーマおよびマークダウンプレビュー連動（`md:refresh`）はそのまま再利用できるため、変更範囲はフロントエンドのテンプレート 2 ファイル、フロントエンド回帰テスト、および関連ドキュメントのみに最小化される。

## Technical Context

**Language/Version**: Java 21 / HTML5 + Vanilla JavaScript（Thymeleaf SSR テンプレート内インラインスクリプト）

**Primary Dependencies**: Spring Boot 3.5.0（`frontend` モジュール）、新規外部依存なし

**Storage**: 変更なし（既存 PostgreSQL 18 / H2 スキーマ無変更）

**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Checkstyle、Spotless

**Target Platform**: モダン Web ブラウザ（Docker Compose / Spring Boot SSR）

**Project Type**: 2 モジュール構成 Web アプリケーション（本機能は `frontend` のみ変更）

**Performance Goals**: 変数入力時のリアルタイムプレビュー・マークダウンプレビュー連動が遅延なく即時反映されること

**Constraints**: 既存のテンプレート機能（変数なし・未入力時空文字置換・個別上書き・親子セット起票・マークダウンプレビュー）への回帰ゼロ

**Scale/Scope**: フロントエンド 2 テンプレート（`issues/bulk-form.html`, `issues/form.html`）およびフロントエンドテスト

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | Pre-Design 評価 | Post-Design 評価 | 根拠・適合方針 |
| :--- | :---: | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | バックエンド API 契約の変更なし（既存 JSON 契約で複数行文字列を透過送信）。`docs/04_display.md`・`docs/11_use_manual.md` を同時更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | PASS | 追加テストは Google Java Style Guide・日本語コメント準拠とし、Spotless / Checkstyle で検証する。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | PASS | `frontend` の MockMvc テストを追加し、`mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` で全パス・0 違反を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | DB スキーマ変更なし。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存の変数抽出・展開・`md:refresh` 連動・サニタイズ機構を再利用し、変更を最小限にとどめる。新規依存なし。 |

**Gate Result**: 全原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/011-template-var-textarea/
├── plan.md                                 # 本ファイル（実装計画）
├── research.md                             # Phase 0 調査・技術決定
├── data-model.md                           # Phase 1 クライアント変数モデル
├── quickstart.md                           # Phase 1 検証・手動確認手順
├── contracts/
│   └── template-var-ui.md                  # Phase 1 UI 契約
├── checklists/
│   └── requirements.md                     # 仕様品質チェックリスト
└── tasks.md                                # Phase 2（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
frontend/
├── src/main/resources/templates/issues/
│   ├── bulk-form.html                      # 説明のみ変数の textarea 化・[name="varValue"] セレクタ更新
│   └── form.html                           # 説明のみ変数の textarea 化・[data-var-name] セレクタ更新
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── IssueTemplateUxControllerTest.java  # 複数行 varValue 送信・textarea 生成ロジック検証テスト追加

docs/                                       # 実装フェーズで同期更新対象
├── 04_display.md
└── 11_use_manual.md
```

**Structure Decision**: 既存の `frontend` モジュールの 2 テンプレートおよび既存テストクラス `IssueTemplateUxControllerTest` を直接拡張し、最小変更で安全に実現する。

## Complexity Tracking

Constitution Check の違反はないため該当なし。
