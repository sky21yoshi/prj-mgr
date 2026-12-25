# Implementation Plan: チケット説明欄・コメント欄のマークダウン対応とプレビュー機能

**Branch**: `007-issue-markdown-preview` | **Date**: 2026-12-04 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/007-issue-markdown-preview/spec.md`

## Summary

チケットの説明欄（詳細表示・新規作成/編集プレビュー）およびコメント欄（詳細履歴表示・投稿前プレビュー）に対して GitHub Flavored Markdown（GFM）相当のマークダウン描画と「編集 / プレビュー」タブ切替機能を追加する。  
`frontend`（Spring Boot + Thymeleaf）サーバー側に `commonmark-java`（GFM 拡張含む）と `jsoup` を用いた単一の共通サービス `MarkdownRenderer` を配置し、チケット詳細画面の SSR 表示と新規追加する認証・CSRF 保護付きプレビューエンドポイント（`POST /markdown/preview`）の双方から同一の変換・許可リストサニタイズ規則を呼び出す。これにより、プレビューと保存後表示の完全な一貫性（FR-006）、安全な一部 HTML タグ（`<br>`, `<details>`, `<summary>`）の許可と XSS 防止（FR-009）、同一サイト相対パス画像のみ許可（FR-013）、全リンクの新規タブ安全遷移（FR-014）を、外部 CDN 依存なし・`backend`/DB 無変更で実現する。

## Technical Context

**Language/Version**: Java 21（`frontend` モジュール） + プレーン JavaScript（ES6+、ビルドツール不要）

**Primary Dependencies**:

- 既存: Spring Boot 3.5.0（`spring-boot-starter-web`, `spring-boot-starter-thymeleaf`, `spring-boot-starter-security`）
- 新規追加（`frontend/pom.xml` のみ）:
  - `org.commonmark:commonmark:0.24.0`
  - `org.commonmark:commonmark-ext-gfm-tables:0.24.0`
  - `org.commonmark:commonmark-ext-gfm-strikethrough:0.24.0`
  - `org.commonmark:commonmark-ext-task-list-items:0.24.0`
  - `org.commonmark:commonmark-ext-autolink:0.24.0`
  - `org.jsoup:jsoup:1.18.3`

**Storage**: 変更なし（既存の PostgreSQL 18 `issues.description` および `journals.notes` にマークダウン原文をそのまま保存）

**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Spring Security Test（CSRF 検証）、Maven Checkstyle、Spotless

**Target Platform**: Linux コンテナ（Docker Compose `frontend` サービス、ポート 8081）およびモダンブラウザ

**Project Type**: マルチモジュール Web アプリケーション（`frontend` + `backend` 分離構成、本機能の変更対象は `frontend` と `docs/` のみ）

**Performance Goals**: プレビュー切替から結果表示まで 1 秒以内（SC-001）。`MarkdownRenderer` のパーサー・レンダラー・サニタイザ設定はスレッドセーフな不変インスタンスとして再利用し、変換処理は数ミリ秒以内で完了する。

**Constraints**:

- 外部 CDN 非依存（オフライン・閉域 Docker 環境で完結すること）
- プレビューと詳細表示の変換・サニタイズ規則を 100% 一致させること（FR-006）
- 既存プレーンテキストの説明・コメントの改行表示を破壊しないこと（FR-010）
- プレビュー表示中のフォーム送信でも入力原文が欠落しないこと（FR-007）

**Scale/Scope**: 対象画面は 2 画面（`issues/form.html`、`issues/detail.html`）＋ 共通レイアウト・静的 CSS/JS・共通レンダラー・プレビューエンドポイント 1 本。

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 設計前チェック | 設計後チェック | 根拠 |
| --- | --- | --- | --- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | `backend` REST API は無変更（原文テキスト送受信を維持）。`frontend` のプレビューエンドポイント（`POST /markdown/preview`）はセッション認証＋CSRF 保護を適用し、`docs/04_display.md`・`docs/03_interface.md` 等のドキュメントも同期する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | PASS | 新規 Java クラス・メソッドは Google Java Style Guide（2 スペース、K&R、120 文字、ワイルドカード import 禁止）および日本語 Javadoc・コメントを厳守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | PASS | `MarkdownRendererTest`・`MarkdownPreviewControllerTest`・`IssueMarkdownViewTest` を追加し、`mvn -f frontend/pom.xml test checkstyle:check spotless:check` 全パスを完了条件とする。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | DB スキーマ・DDL・DML への変更は一切不要。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | `MarkdownRenderer` と `markdown-preview.js` を共通化して説明欄・コメント欄で再利用。`Safelist.none()` 起点の許可リスト方式サニタイズと既存 `SessionAuthHelper` / Spring Security CSRF 保護を利用し、認証・アクセス制御を回避しない。 |

違反なし。ゲート全項目 PASS。

## Project Structure

### Documentation (this feature)

```text
specs/007-issue-markdown-preview/
├── plan.md                                # 本ファイル
├── research.md                            # 技術選定・調査結果（Phase 0）
├── data-model.md                          # DTO・レンダリング・サニタイズ規則（Phase 1）
├── quickstart.md                          # 自動テスト・手動検証ガイド（Phase 1）
├── contracts/
│   └── markdown-preview-api.md            # プレビュー API・UI 契約（Phase 1）
├── checklists/
│   └── requirements.md                    # 仕様品質チェックリスト
└── tasks.md                               # タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
frontend/
├── pom.xml                                                                  # commonmark + jsoup 依存追加
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── controller/
    │   │   │   ├── IssueController.java                                     # detail 画面へ renderedDescription / renderedJournalNotes 追加
    │   │   │   └── MarkdownPreviewController.java                           # 新規: POST /markdown/preview
    │   │   ├── dto/
    │   │   │   └── MarkdownPreviewDtos.java                                 # 新規: リクエスト / レスポンス record
    │   │   └── service/
    │   │       └── MarkdownRenderer.java                                    # 新規: GFM 変換 + Jsoup 許可リストサニタイズ
    │   └── resources/
    │       ├── static/
    │       │   ├── css/style.css                                            # マークダウン本文・プレビュータブ用スタイル追記
    │       │   └── js/markdown-preview.js                                   # 新規: 編集/プレビュー切替 & CSRF 付き fetch 制御
    │       └── templates/
    │           ├── fragments/layout.html                                    # CSRF メタタグ出力追加
    │           └── issues/
    │               ├── form.html                                            # 説明欄に編集/プレビュータブ追加 + テンプレート適用連携
    │               └── detail.html                                          # 説明・コメントのマークダウン表示 + コメント欄に編集/プレビュータブ追加
    └── test/java/org/parfait/prjmgr/frontend/
        ├── service/MarkdownRendererTest.java                                # 新規: GFM 変換・XSS・画像制限・リンク属性単体テスト
        └── controller/
            ├── MarkdownPreviewControllerTest.java                           # 新規: プレビュー API 認証・CSRF・変換テスト
            └── IssueMarkdownViewTest.java                                   # 新規: 詳細画面・フォーム画面の統合ビューテスト

docs/
├── 01_overview.md                                                           # マークダウン対応・プレビュー機能の概要追記
├── 03_interface.md                                                          # フロントエンド補助エンドポイント（または影響なし明記）同期
├── 04_display.md                                                            # チケット詳細・作成/編集画面のマークダウン・プレビュー仕様追記
├── 05_uml.md                                                                # 必要に応じてコンポーネント・シーケンス更新
├── 11_use_manual.md                                                         # マークダウン記法・プレビュー利用手順追記
└── 99_implement.md                                                          # 実装メモ・依存ライブラリ更新
```

**Structure Decision**: 既存の `frontend` / `backend` 2 モジュール構成を維持し、本機能の変更はプレゼンテーション層（`frontend`）および設計ドキュメント（`docs/`）のみに限定する。`backend/` および `DDL/`・`DML/` には変更を加えない。

## Complexity Tracking

憲法違反は 0 件のため、記載不要。
