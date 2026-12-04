# Tasks: チケット説明欄・コメント欄のマークダウン対応とプレビュー機能

**Input**: Design documents from `/specs/007-issue-markdown-preview/`  
**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/markdown-preview-api.md](contracts/markdown-preview-api.md), [quickstart.md](quickstart.md)

**Tests**: プロジェクト憲法（III. テスト・品質ゲートの遵守）に従い、各ユーザーストーリーの単体テストおよび MockMvc 統合テストを含めています。

**Organization**: タスクはユーザーストーリー単位（優先度順: P1 → P2）に整理しており、各ストーリーを独立して実装・検証できます。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`US1`〜`US5`）
- 各タスクに対象ファイルパスを明記

## Path Conventions

- フロントエンド Java ソース: `frontend/src/main/java/org/parfait/prjmgr/frontend/`
- フロントエンド リソース: `frontend/src/main/resources/`
- フロントエンド テスト: `frontend/src/test/java/org/parfait/prjmgr/frontend/`
- ドキュメント: `docs/`
- バックエンド（`backend/`）および DB（`DDL/`, `DML/`）は変更なし

---

## Phase 1: Setup（依存関係・共通レイアウト・スタイル基盤）

**Purpose**: マークダウン変換・サニタイズ用ライブラリの導入および共通レイアウト・CSS の整備

- [x] T001 `frontend/pom.xml` に `org.commonmark:commonmark:0.24.0`、GFM 拡張 4 モジュール（`commonmark-ext-gfm-tables`, `commonmark-ext-gfm-strikethrough`, `commonmark-ext-task-list-items`, `commonmark-ext-autolink`）、および `org.jsoup:jsoup:1.18.3` の依存関係を追加する
- [x] T002 [P] `frontend/src/main/resources/templates/fragments/layout.html` の `<head>` に Spring Security CSRF 連携用 `<meta name="_csrf">` および `<meta name="_csrf_header">` を追加する
- [x] T003 [P] `frontend/src/main/resources/static/css/style.css` にマークダウン描画領域（`.markdown-body`：見出し・リスト・タスクリスト・コードブロック横スクロール・表横スクロール・引用・折りたたみ・相対画像 `max-width: 100%`）および編集/プレビュータブ UI 用スタイルを追記する

---

## Phase 2: Foundational（全ストーリー共通の変換・プレビュー基盤）

**Purpose**: すべてのユーザーストーリーが依存する共通マークダウンレンダラー、プレビュー API、およびフロントエンドプレビュー制御スクリプトを構築する

**⚠️ CRITICAL**: すべてのユーザーストーリー作業は本フェーズ完了後に着手する

- [x] T004 `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/MarkdownPreviewDtos.java` を新規作成し、`data-model.md` に定義された `MarkdownPreviewRequest.text` および `MarkdownPreviewResponse.html` を record DTO として実装する
- [x] T005 `frontend/src/main/java/org/parfait/prjmgr/frontend/service/MarkdownRenderer.java` を新規作成し、`data-model.md` §3 の変換・サニタイズ規則（GFM 拡張、`softbreak("<br />\n")`、`Safelist.none()` 起点の許可リスト、`<br>`/`<details>`/`<summary>` 許可、タスクリスト `input[type=checkbox]` の `disabled` 強制、相対パス画像のみ許可・外部画像除去、安全リンクへの `target="_blank" rel="noopener noreferrer"` 強制付与、空/空白入力時の空文字返却）を実装する
- [x] T006 `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/MarkdownPreviewController.java` を新規作成し、`contracts/markdown-preview-api.md` §2 に従い `POST /markdown/preview`（`SessionAuthHelper` による未認証 401 応答、`MarkdownPreviewRequest.text` 受付、`MarkdownRenderer` 呼び出し、`MarkdownPreviewResponse.html` 返却）を実装する
- [x] T007 [P] `frontend/src/main/resources/static/js/markdown-preview.js` を新規作成し、`contracts/markdown-preview-api.md` §3.1 に従い `data-markdown-editor` の編集/プレビュータブ切替、`textarea` の非 `disabled` 維持、空入力時の案内表示、CSRF ヘッダ付き `POST /markdown/preview` 呼び出し、通信エラー/401 時フォールバック表示、および外部からの再プレビュー更新フックを実装する

**Checkpoint**: 共通レンダラー・プレビュー API・共通 JS/CSS が揃い、各ユーザーストーリーの実装へ進める状態

---

## Phase 3: User Story 1 - チケット説明欄のマークダウン表示 (Priority: P1) 🎯 MVP

**Goal**: チケット詳細画面の説明欄で、マークダウン記法を書式化して安全に表示し、既存のプレーンテキスト説明や空説明との後方互換性を維持する

**Independent Test**: マークダウン記法を含む説明文およびプレーンテキスト説明文・空説明文のチケット詳細画面を表示し、各書式が適切に描画され再編集時に原文が復元されることを単独で検証できる

- [x] T008 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` の `detail` メソッドに `MarkdownRenderer` を注入し、`data-model.md` §2.3 に定義されたモデル属性 `renderedDescription`（`issue.description()` の変換結果）を設定する
- [x] T009 [US1] `frontend/src/main/resources/templates/issues/detail.html` の説明セクションを更新し、`renderedDescription` が空でない場合は `.markdown-body` 内で `th:utext="${renderedDescription}"` により表示し、空の場合は従来の「説明はありません。」を維持する
- [x] T010 [P] [US1] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueMarkdownViewTest.java` を新規作成し、チケット詳細画面の説明欄マークダウン描画・既存プレーンテキスト改行維持・空説明表示を MockMvc で検証する

**Checkpoint**: チケット詳細画面の説明欄マークダウン表示（MVP）が単独で動作・検証可能

---

## Phase 4: User Story 5 - 悪意ある入力からの安全な描画 (Priority: P1)

**Goal**: 詳細表示およびプレビュー API の双方で、許可リスト外の危険な HTML 要素・イベントハンドラ・危険スキームリンク・外部ドメイン画像が確実に無害化・除去されることを自動テストで保証する

**Independent Test**: 悪意あるスクリプト・危険スキームリンク・外部画像 URL・許可 HTML タグを含む入力に対し、`MarkdownRenderer` 単体および `POST /markdown/preview` エンドポイントの双方で安全に無害化されることを単独で検証できる

- [x] T011 [P] [US5] `frontend/src/test/java/org/parfait/prjmgr/frontend/service/MarkdownRendererTest.java` を新規作成し、GFM 全記法、単一改行維持、許可 HTML タグ（`<br>`, `<details>`, `<summary>`）、XSS（`<script>`, `onerror`, `<iframe>`, `style` 属性）除去、危険スキームリンク（`javascript:`, `data:`）無効化、外部画像（`http://`, `https://`, `//...`）除去と相対パス画像許可、全リンクへの `target="_blank" rel="noopener noreferrer"` 付与、およびタスクリスト `disabled` を網羅検証する
- [x] T012 [P] [US5] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/MarkdownPreviewControllerTest.java` を新規作成し、`POST /markdown/preview` について認証済み変換・空/空白入力・XSS サニタイズ一致・未認証時 401・CSRF トークン欠落時 403 を MockMvc で検証する

**Checkpoint**: マークダウン変換およびプレビュー API のセキュリティ要件（FR-009, FR-013, FR-014）が自動テストで担保された状態

---

## Phase 5: User Story 2 - チケット説明欄の入力時プレビュー (Priority: P1)

**Goal**: チケット新規作成画面および編集画面の説明欄に「編集 / プレビュー」タブを追加し、テンプレート適用時の説明文も含めて保存前に描画結果を確認できるようにする

**Independent Test**: チケット新規作成画面・編集画面で説明欄の編集/プレビュー切替およびテンプレート適用後のプレビュー確認ができ、プレビュー表示のまま保存しても原文が欠落しないことを単独で検証できる

- [x] T013 [US2] `frontend/src/main/resources/templates/issues/form.html` の説明欄（`textarea#description`）を `contracts/markdown-preview-api.md` §3.1 の `data-markdown-editor` 構造（編集/プレビュータブ・プレビュー領域）へ更新し、`/js/markdown-preview.js` を読み込むとともに、既存のテンプレート適用スクリプトから説明欄更新時にプレビュー表示も連動更新するよう連携する
- [x] T014 [US2] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueMarkdownViewTest.java` に、チケット新規作成画面および編集画面で説明欄の編集/プレビュー UI・CSRF メタタグ・既存マークダウン原文復元が出力されることを検証するテストを追加する

**Checkpoint**: チケット説明欄の表示・プレビュー・テンプレート連携・セキュリティの全 P1 機能が完了

---

## Phase 6: User Story 3 - チケットコメント欄のマークダウン表示 (Priority: P2)

**Goal**: チケット詳細画面の履歴・コメント一覧で、投稿済みコメント本文をマークダウン書式で表示し、既存のプレーンテキストコメントや属性変更差分表示との後方互換性を維持する

**Independent Test**: マークダウン記法を含むコメント・既存プレーンテキストコメント・属性変更差分のみの履歴を含むチケット詳細画面を表示し、それぞれ適切に描画されることを単独で検証できる

- [x] T015 [US3] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` の `detail` メソッドを更新し、`data-model.md` §2.3 に定義されたモデル属性 `renderedJournalNotes`（`JournalResponse.id()` をキーとする変換済み HTML マップ）を生成してモデルへ追加する
- [x] T016 [US3] `frontend/src/main/resources/templates/issues/detail.html` の履歴・コメント一覧を更新し、`renderedJournalNotes[j.id]` が空でない場合は `.markdown-body` 内で `th:utext` 表示し、既存の属性変更差分リスト（`j.details`）の表示を維持する
- [x] T017 [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueMarkdownViewTest.java` に、コメント本文のマークダウン描画・既存プレーンテキストコメント改行維持・属性変更差分のみ履歴の表示を検証するテストを追加する

**Checkpoint**: チケット詳細画面での説明・コメント双方のマークダウン表示が完了

---

## Phase 7: User Story 4 - チケットコメント欄の投稿前プレビュー (Priority: P2)

**Goal**: チケット詳細画面のコメント投稿欄に「編集 / プレビュー」タブを追加し、投稿前にマークダウン描画結果を確認でき、プレビュー表示のままでも正しく投稿できるようにする

**Independent Test**: チケット詳細画面のコメント投稿欄で編集/プレビュー切替および空プレビュー案内が表示され、`textarea#j-notes` が非 `disabled` のままフォーム送信できることを単独で検証できる

- [x] T018 [US4] `frontend/src/main/resources/templates/issues/detail.html` のコメント投稿フォーム（`textarea#j-notes`）を `contracts/markdown-preview-api.md` §3.1 の `data-markdown-editor` 構造（編集/プレビュータブ・プレビュー領域）へ更新し、`/js/markdown-preview.js` を読み込む
- [x] T019 [US4] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueMarkdownViewTest.java` に、チケット詳細画面のコメント投稿欄プレビュー UI（編集/プレビュータブ・`textarea#j-notes` のフォーム保持）を検証するテストを追加する

**Checkpoint**: 全ユーザーストーリー（US1〜US5）の実装およびテストが完了

---

## Phase 8: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: プロジェクト規約（`AGENTS.md` / 憲法 I・III）に従い設計ドキュメントを同期し、全テスト・静的解析・フォーマットチェックを最終検証する

- [x] T020 [P] `docs/01_overview.md`、`docs/03_interface.md`、`docs/04_display.md`、`docs/05_uml.md`、`docs/11_use_manual.md`、`docs/99_implement.md` を最新仕様（チケット説明欄・コメント欄のマークダウン対応、編集/プレビュー切替、`POST /markdown/preview`、追加依存ライブラリ）に合わせて更新する
- [x] T021 `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` を実行し、全 JUnit テスト成功・Checkstyle 違反 0 件・Spotless 違反 0 件を確認する（`quickstart.md` §2 検証）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即時開始可能（`T001` 完了後に Phase 2 へ。`T002` と `T003` は `T001` と並列実行可能）
- **Phase 2 (Foundational)**: `T001` 完了後に開始可能 — **全ユーザーストーリーの前提条件**（`T004` → `T005` → `T006`、`T007` は `T002`・`T003` と整合させつつ並列作成可能）
- **Phase 3 (US1)**, **Phase 4 (US5)**, **Phase 5 (US2)**, **Phase 6 (US3)**, **Phase 7 (US4)**: Phase 2 完了後に開始可能
  - `IssueController.java`（`T008` → `T015`）、`issues/detail.html`（`T009` → `T016` → `T018`）、`IssueMarkdownViewTest.java`（`T010` → `T014` → `T017` → `T019`）は同一ファイル編集のため順番に実施
  - `T011`（`MarkdownRendererTest`）、`T012`（`MarkdownPreviewControllerTest`）、`T013`（`issues/form.html`）は互いに異なるファイルであり並列実行可能
- **Phase 8 (Polish)**: 全ユーザーストーリー完了後に実施（`T020` → `T021`）

### Parallel Opportunities

- **Phase 1**: `T001`、`T002`、`T003` はすべて別ファイルのため並列実行可能
- **Phase 2**: `T004`〜`T006`（Java 実装）と `T007`（`markdown-preview.js`）は並列実行可能
- **Phase 3〜5（P1 群）**: Phase 2 完了後、`T008`→`T009`（US1）、`T011`・`T012`（US5）、`T013`（US2）を並列に進められる

---

## Parallel Example: Foundational 完了後の P1 並列実行

```text
# Phase 2 完了後、以下を同時に進行可能:
- US1 実装: T008 (IssueController.java) -> T009 (issues/detail.html)
- US5 検証: T011 (MarkdownRendererTest.java) & T012 (MarkdownPreviewControllerTest.java)
- US2 実装: T013 (issues/form.html)
```

---

## Implementation Strategy

### MVP First（User Story 1 + User Story 5）

1. Phase 1（Setup）+ Phase 2（Foundational）を完了
2. Phase 3（US1: 説明欄マークダウン表示）と Phase 4（US5: セキュリティ・サニタイズ単体/API テスト）を完了
3. **STOP and VALIDATE**: `mvn -f frontend/pom.xml test` で MVP の動作と安全性を確認

### Incremental Delivery

1. Setup + Foundational → 共通変換・プレビュー基盤の完成
2. + US1 + US5 → チケット詳細画面の説明欄マークダウン安全表示（MVP）
3. + US2 → チケット作成・編集画面の説明欄プレビュー（テンプレート連携含む）
4. + US3 → チケット詳細画面のコメント欄マークダウン表示
5. + US4 → チケット詳細画面のコメント投稿欄プレビュー
6. + Phase 8 → ドキュメント同期・品質ゲート最終確認
