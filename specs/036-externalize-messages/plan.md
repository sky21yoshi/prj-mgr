# Implementation Plan: プログラム内メッセージの外部ファイル化・多言語対応

**Branch**: `036-externalize-messages` | **Date**: 2026-12-28 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/036-externalize-messages/spec.md`

## Summary

`backend` および `frontend` のプログラム本体・画面テンプレート・静的 JavaScript・CSV エクスポータ内に直接記述されているユーザー向けメッセージ・固定 UI 文言・CSV 列ヘッダーをすべて外部メッセージ定義ファイル（`messages.properties`［既定 `ja`］および `messages_en.properties`［`en`］）へ移行し、ユーザーの言語設定（`ja` / `en`）および未ログイン時の簡易言語切替に応じて日本語・英語を動的に切り替える完全な i18n 基盤を構築する。

- **共通 i18n 基盤**: 両モジュールに UTF-8 `MessageSource` 設定・`MessageResolver` ヘルパーを導入。Backend は `AcceptHeaderLocaleResolver` と `LocalValidatorFactoryBean` 統合、Frontend は `UserAwareLocaleResolver`（ログインユーザー設定優先＋未ログイン時 `?lang=` 切替）と `BackendApiClient` の `Accept-Language` ヘッダー自動伝播を実装する。
- **Backend 全面外部化**: `GlobalExceptionHandler`、DTO の Jakarta Bean Validation メッセージ、全 34 サービスのエラー／業務メッセージ・活動種別ラベル・履歴差分ラベルを `messages*.properties` へ移行する。
- **Frontend 全面外部化**: 全 22 コントローラのフラッシュ／エラーメッセージ、全 36 Thymeleaf テンプレートの固定見出し・ラベル・ボタン・確認メッセージ・プレースホルダー、全 5 静的 JS の文言（`data-*` 属性渡し）、および `IssueCsvCodec` / `TimeReportCsvExporter` の列ヘッダー・工数作業分類表示ラベル（DB 保存値は不変維持）を `messages*.properties` へ移行する。
- **自動検証**: 両モジュールに `MessageCatalogConsistencyTest`（日英キー完全一致・非空・プレースホルダー整合・フォールバック検証）および日英切替統合／MockMvc テストを追加し、既存全テスト・Spotless・Checkstyle をリグレッション 0 で通過させる。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5（Spring Web MVC / Thymeleaf / Jakarta Bean Validation / `MessageSource` / `LocaleResolver` / `LocaleChangeInterceptor`）— 追加外部ライブラリ不要

**Storage**: DB スキーマ変更なし（既存の `users.language` および `time_entries.activity_name` 等を不変維持）。メッセージ定義は `src/main/resources/messages.properties` / `messages_en.properties`（UTF-8）

**Testing**: JUnit 5、Spring Boot Test / MockMvc（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）、SpotBugs（努力目標 `mvn spotbugs:check`）

**Target Platform**: Linux コンテナ（Docker Compose：`frontend` / `backend` / `db`）および Windows 開発環境

**Project Type**: Web application（2 モジュール構成：`backend` REST API + `frontend` Thymeleaf SSR）

**Performance Goals**: `ResourceBundleMessageSource` の標準インメモリキャッシュによりメッセージ解決のオーバーヘッドは無視できる水準（< 1ms/req）に抑える

**Constraints**: UTF-8 文字化け防止、`MessageFormat` エスケープ安全性、`use-code-as-default-message=true` による未定義キー無停止フォールバック、DB 保存値（作業分類等）の不変維持、既存テスト互換性維持（既定ロケール `ja`、Frontend `@WebMvcTest` は標準 `MessageSource` 注入互換、Backend 単体テストはサービス後方互換コンストラクタ維持）

**Scale/Scope**: Backend 34 サービス・91 DTO・例外ハンドラ / Frontend 22 コントローラ・36 テンプレート・5 静的 JS・2 CSV エクスポータ

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合状況 | 根拠・対応内容 |
| :--- | :--- | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | **PASS** | Frontend → Backend 間は標準 HTTP `Accept-Language` ヘッダーで言語を伝播し、共通 `ErrorResponse` 構造を維持する。`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/README.md` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | **PASS** | Google Java Style（スペース 2・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・コメントを遵守する。 |
| **III. テスト・品質ゲートの遵守（必須）** | **PASS** | 日英カタログ整合性テスト・日英切替統合／MockMvc テストを追加し、両モジュールで `mvn spotless:check checkstyle:check test`（違反・失敗 0 件）を通過させる。 |
| **IV. データベース整合性とマイグレーション規律** | **PASS** | DDL・DB 保存値（`time_entries.activity_name` 等）は一切変更しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | **PASS** | Spring Boot 標準の `MessageSource` / `LocaleResolver` / `LocaleContextHolder` を再利用し、既存の認証・認可ロジックやセキュリティ設定を弱めない。 |

**Post-Design Re-check**: Phase 1（`data-model.md`, `contracts/i18n-contract.md`, `quickstart.md`）設計完了後も全 5 原則に違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/036-externalize-messages/
├── plan.md                         # 本ファイル（/speckit-plan 出力）
├── research.md                     # Phase 0 設計判断・調査結果
├── data-model.md                   # Phase 1 カタログ構造・命名規則・区分値マッピング
├── quickstart.md                   # Phase 1 検証ガイド
├── contracts/
│   └── i18n-contract.md            # Phase 1 ロケール解決・伝播・JS/CSV 契約
├── checklists/
│   └── requirements.md             # 仕様品質チェックリスト（16/16 パス）
└── tasks.md                        # Phase 2 出力（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/resources/
│   ├── application.yml                          # spring.messages 設定（UTF-8, fallback-to-system-locale=false 等）
│   ├── messages.properties                      # 新規: Backend 既定（日本語 ja）メッセージカタログ
│   └── messages_en.properties                   # 新規: Backend 英語（en）メッセージカタログ
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── config/
│   │   └── MessageConfig.java                   # 新規: AcceptHeaderLocaleResolver, LocalValidatorFactoryBean 統合
│   ├── util/ (or i18n/)
│   │   └── MessageResolver.java                 # 新規: MessageSource 共通ラッパー
│   ├── exception/
│   │   └── GlobalExceptionHandler.java          # 例外メッセージ外部化
│   ├── security/
│   │   └── SecurityConfig.java                  # 401/403 AuthenticationEntryPoint / AccessDeniedHandler メッセージ外部化
│   ├── dto/*.java                               # Bean Validation message を {validation.xxx} へ移行
│   └── service/*.java                           # 全 34 サービスのユーザー向けエラー・ラベル外部化
└── src/test/java/org/parfait/prjmgr/backend/
    ├── MessageCatalogConsistencyTest.java       # 新規: 日英キー一致・非空・プレースホルダー整合検証
    └── BackendI18nIntegrationTest.java          # 新規: Accept-Language: ja/en 応答切替統合テスト

frontend/
├── src/main/resources/
│   ├── application.yml                          # spring.messages 設定
│   ├── messages.properties                      # 新規: Frontend 既定（日本語 ja）メッセージカタログ
│   ├── messages_en.properties                   # 新規: Frontend 英語（en）メッセージカタログ
│   ├── static/js/*.js                           # 5 静的 JS の固定文言を data-* 属性読取へ移行
│   └── templates/**/*.html                      # 全 36 テンプレートの固定文言・ラベル・ボタン・確認文言を #{...} 化＋未ログイン時言語切替リンク追加
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── config/
│   │   └── WebI18nConfig.java                   # 新規: UserAwareLocaleResolver + LocaleChangeInterceptor
│   ├── web/
│   │   ├── MessageResolver.java                 # 新規: MessageSource 共通ラッパー
│   │   ├── ActivityLabelHelper.java             # 新規: DB 保存作業分類 → 日英表示ラベル変換ヘルパー
│   │   └── GlobalModelAttributes.java           # 共通ロケール情報・ラベルヘルパー提供
│   ├── client/
│   │   └── BackendApiClient.java                # Accept-Language ヘッダー自動付与インターセプタ追加
│   ├── service/
│   │   ├── IssueCsvCodec.java                   # CSV 列ヘッダーのロケール対応外部化
│   │   └── TimeReportCsvExporter.java           # 工数レポート CSV ヘッダー・作業分類ラベル外部化
│   └── controller/*.java                        # 全 22 コントローラのフラッシュ・エラーメッセージ外部化
└── src/test/java/org/parfait/prjmgr/frontend/
    ├── MessageCatalogConsistencyTest.java       # 新規: 日英キー一致・非空・プレースホルダー整合検証
    └── FrontendI18nControllerTest.java          # 新規: 未ログイン ?lang=en/ja 切替・ユーザー言語切替・CSV・Accept-Language 伝播テスト

docs/
├── 03_interface.md                              # Accept-Language ヘッダー仕様追記
├── 04_display.md                                # 多言語切替・共通 i18n 仕様追記
└── screens/README.md                            # 共通レイアウト言語切替・メッセージ外部化仕様追記
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）を維持し、外部ライブラリを増やさず Spring Boot 標準の `MessageSource` / `LocaleResolver` / `LocalValidatorFactoryBean` で構成する。

## Complexity Tracking

Constitution Check の全ゲートを違反なしで通過しているため、該当なし。
