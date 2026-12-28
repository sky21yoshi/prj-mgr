# Contracts: プログラム内メッセージ外部化・多言語切替契約

**Feature**: `036-externalize-messages`  
**Date**: 2026-12-28

## 1. ロケール解決・伝播契約

### 1.1 Frontend ロケール解決（`UserAwareLocaleResolver`）

1. HTTP セッションにログインユーザー（`currentUser`）が存在し、`language` が `"en"` の場合 → `Locale.ENGLISH`
2. HTTP セッションにログインユーザーが存在し、`language` が `"ja"`（または未対応値）の場合 → `Locale.JAPANESE`
3. 未ログイン時で、セッション／Cookie に言語切替値（`?lang=en` / `?lang=ja` 経由）が保存されている場合 → そのロケール（`ja` / `en` のみ許可、その他は `ja`）
4. 上記いずれにも該当しない場合 → 既定ロケール `Locale.JAPANESE`

### 1.2 未ログイン時の言語切替（FR-004）

- **クエリパラメータ**: `?lang=ja` または `?lang=en`（`LocaleChangeInterceptor` により捕捉しセッション／Cookie へ保存）
- **UI**: 共通ヘッダー（未ログイン時）およびログイン・新規登録画面上部に `日本語 / English` 切替リンクを配置。
- **ログイン後の同期**: ログイン成功時およびプロフィール言語変更成功時に、ユーザー設定（`currentUser.language()`）が直ちに画面表示および後続 API 呼び出しへ反映される。

### 1.3 Frontend → Backend 言語伝播

- `BackendApiClient` はすべてのバックエンド API リクエストに `Accept-Language` ヘッダーを自動付与する。HTTP リクエストコンテキスト上で解決されたロケールが `"en"` の場合のみ `"en"` を送信し、リクエスト外スレッド・未設定・その他ロケールの場合は OS 既定ロケールに依存せず明示的に `"ja"` を送信する。

### 1.4 Backend ロケール解決

- `AcceptHeaderLocaleResolver`（既定 `Locale.JAPANESE`、サポートロケール `List.of(Locale.JAPANESE, Locale.ENGLISH)`）により、リクエストヘッダー `Accept-Language` に応じてエラーレスポンス（`ErrorResponse.message` / `details`）、Bean Validation エラー、活動種別ラベル、履歴差分表示ラベル等を日本語／英語で返却する。

---

## 2. コンポーネント契約

### 2.1 `MessageResolver`（Backend / Frontend 共通設計）

- `String get(String key, Object... args)`: `LocaleContextHolder.getLocale()` を用いてメッセージを解決する。キー未定義時は例外を送出せず `key` をそのまま返却する。
- `String get(String key, Locale locale, Object... args)`: 明示ロケールでメッセージを解決する。

### 2.2 静的 JS へのメッセージ受け渡し契約

- 対象 JS（`confirm-action.js`, `gantt-chart.js`, `issue-list-selection.js`, `markdown-preview.js`, `milestone-status.js`）には日本語／英語の固定メッセージ文字列を直接記述しない。
- 各テンプレートの要素またはルートコンテナへ `th:attr="data-msg-...=#{...}"` を出力し、JS 側は `dataset` / `getAttribute` からメッセージを取得する（属性未設定時のみ最低限のフォールバックを許容）。

### 2.3 CSV 列ヘッダー契約

- `IssueCsvCodec`（チケットエクスポート／インポートテンプレート）および `TimeReportCsvExporter`（工数集計／予実比較 CSV）は、現在のロケール（`ja` / `en`）に応じて `MessageResolver` から列ヘッダーを解決して出力する。
- チケット CSV インポートは既存どおり日本語ヘッダー・英語ヘッダーの双方を受理する。
