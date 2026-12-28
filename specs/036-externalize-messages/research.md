# Research: プログラム内メッセージの外部ファイル化・多言語対応

**Feature**: `036-externalize-messages`  
**Date**: 2026-12-28

## 1. メッセージカタログ形式と Bean Validation 統合

- **Decision**: Backend・Frontend 双方で Spring Boot 標準の `MessageSource`（UTF-8、`fallback-to-system-locale=false`、`use-code-as-default-message=true`）を使用し、各モジュールに `messages.properties`（既定 `ja`）と `messages_en.properties`（`en`）を配置する。Backend では `LocalValidatorFactoryBean#setValidationMessageSource(messageSource)` を設定し、DTO の Jakarta Bean Validation（`@NotBlank(message = "{validation.xxx}")` 等）も同じ `messages*.properties` へ一元化する。
- **Rationale**:
  - 追加ライブラリ不要で Spring Boot / Thymeleaf / Jakarta Validation のすべてと標準連携できる。
  - `ValidationMessages.properties` を別管理すると重複や同期漏れが起きるため、`LocalValidatorFactoryBean` 統合により 1 モジュール 1 カタログ（`ja`/`en` 対）で管理する方が保守性が高い。
  - `use-code-as-default-message=true` により、未定義キー参照時にも `NoSuchMessageException` を起こさず安全にフォールバックできる（FR-008）。
- **Alternatives considered**:
  - 機能別に 20 個以上の `.properties` ファイルへ分割する案：初期は整理されて見えるが、共通文言（保存・削除・キャンセル・エラー）の重複や `basename` 設定漏れが増えやすい。キー接頭辞（`<領域>.<種別>.<詳細>`）とセクションコメントで整理した単一ファイル（`messages.properties` / `messages_en.properties`）を基本とし、自動テストで日英キー完全一致を保証する方が確実。

## 2. ロケール解決と Frontend → Backend 間の言語伝播

- **Decision**:
  - **Frontend**: カスタム `LocaleResolver`（`UserAwareLocaleResolver`）を実装し、以下の優先順位でロケールを解決する。
    1. ログイン中ユーザーのセッション属性 `currentUser.language()`（`"en"` → `Locale.ENGLISH`、それ以外 → `Locale.JAPANESE`）。
    2. 未ログイン時のセッション／Cookie 保存言語（`?lang=en` / `?lang=ja` を `LocaleChangeInterceptor` で捕捉して保存）。
    3. 既定ロケール `Locale.JAPANESE`。
  - **Frontend → Backend 伝播**: `BackendApiClient` に `Accept-Language` ヘッダー自動付与インターセプタを追加し、現在の `LocaleContextHolder.getLocale().getLanguage()` をすべてのバックエンド API 呼び出しへ伝播する。
  - **Backend**: `AcceptHeaderLocaleResolver`（既定 `Locale.JAPANESE`、サポート対象 `ja` / `en`）を設定し、全サービス・例外ハンドラ・Bean Validation が `LocaleContextHolder.getLocale()` を参照して日英メッセージを切り替える。
- **Rationale**:
  - 既存の `User.language`（`ja` / `en`）とプロフィール画面の言語設定をそのまま活かせる。
  - REST API 層がステートレスな `Accept-Language` 標準ヘッダーで動作するため、外部クライアントやテストからもヘッダー 1 つで英語／日本語応答を検証できる。
- **Alternatives considered**:
  - Backend で毎回 `UserRepository` を引いて言語を解決する案：未認証エンドポイント（ログイン・登録）で使えず、全例外ハンドラで DB 参照が増えて性能・結合度が悪化するため不採用。

## 3. 静的 JavaScript（5 ファイル）の文言外部化

- **Decision**: 既存の静的 JS（`confirm-action.js`, `gantt-chart.js`, `issue-list-selection.js`, `markdown-preview.js`, `milestone-status.js`）内のハードコード文言を排除し、HTML テンプレート側の `data-*` 属性（Thymeleaf `th:attr="data-msg-...=#{...}"`）から読み取る方式へ統一する。
- **Rationale**:
  - インライン `<script>` を増やさずに済み、既存の CSP 整備方針と完全に整合する。
  - HTML 側で Thymeleaf が現在ロケールの文言を解決するため、JS 側に別途翻訳ファイル読み込み API を増やす必要がない。
- **Alternatives considered**:
  - `/i18n/messages.json` エンドポイントを新設して JS から `fetch` する案：初期描画時の非同期レースや追加リクエストが発生し、画面数が多くない SSR 構成では過剰設計のため不採用。

## 4. DB 保存区分値（工数作業分類等）と表示ラベルの分離

- **Decision**: `time_entries.activity_name` の DB 保存値（`開発`, `設計`, `調査`, `レビュー`, `テスト`）は変更せず、表示・レポート・CSV 出力時のみ共通ヘルパー経由でメッセージキー（`timeEntry.activity.dev` 等）へマッピングして日英表示を切り替える。未定義の自由文字列が入っている場合は元の文字列をそのまま表示するフォールバックとする。
- **Rationale**:
  - 既存 DB データとの 100% 互換性を維持し、日本語ユーザーと英語ユーザーが同じプロジェクトで工数記録しても集計軸が分裂しない（FR-009）。
- **Alternatives considered**:
  - DB 値を英語コードへマイグレーションする案：仕様明確化（Q3: A）により不採用。

## 5. 日英メッセージキー整合性・プレースホルダー検証の自動化

- **Decision**: Backend・Frontend の双方にメッセージカタログ検証ユニットテスト（`MessageCatalogConsistencyTest`）を追加し、以下を CI テストゲートで自動検証する。
  - `messages.properties`（`ja`）と `messages_en.properties`（`en`）のキー集合が完全一致すること。
  - 空文字の定義が存在しないこと。
  - プレースホルダー（`{0}`, `{1}` 等）のインデックス集合が日英で一致すること。
  - 未定義キー指定時に例外を送出せずフォールバックすること。
- **Rationale**:
  - 翻訳漏れやプレースホルダー不一致による実行時不具合をビルド時点で 100% 防止できる（SC-004）。
