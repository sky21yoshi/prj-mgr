<!--
Sync Impact Report
- Version change: (template) -> 1.0.0
- Modified principles:
  - [PRINCIPLE_1_NAME] -> I. バックエンド・フロントエンド分離と REST API 契約
  - [PRINCIPLE_2_NAME] -> II. コーディング規約と日本語ドキュメント（必須）
  - [PRINCIPLE_3_NAME] -> III. テスト・品質ゲートの遵守（必須）
  - [PRINCIPLE_4_NAME] -> IV. データベース整合性とマイグレーション規律
  - [PRINCIPLE_5_NAME] -> V. 最小変更・既存資産の再利用・セキュリティ衛生
- Added sections:
  - 技術スタックおよびアーキテクチャ制約
  - 開発ワークフローおよび Git 運用規約
  - Governance
- Removed sections: None
- Follow-up TODOs: None
-->

# prj-mgr Constitution

## Core Principles

### I. バックエンド・フロントエンド分離と REST API 契約

`prj-mgr` は `frontend`（Spring Boot + Thymeleaf）と `backend`（Spring Boot REST API）の 2 モジュール構成を維持し、両者間の通信は REST API（`application/json`、UTF-8）のみで行う（MUST）。
認証不要として明示された公開エンドポイント（`GET /api/health`、`POST /api/auth/register`、`POST /api/auth/login`、`GET /actuator/health`、`GET /actuator/info`）を除き、すべての `/api/**` エンドポイントは Bearer JWT 認証を必須としなければならない（MUST）。
API のエラー応答は共通の `ErrorResponse` 形式に統一し、仕様を変更した場合は `docs/03_interface.md` および `docs/04_display.md` を同時に更新しなければならない（MUST）。

理由: 画面層とビジネスロジック・データアクセス層を疎結合に保ち、Docker Compose 環境および外部連携での一貫した API 契約と認証境界を保証するため。

### II. コーディング規約と日本語ドキュメント（必須）

Java ソースコードは Google Java Style Guide に準拠し、インデントはスペース 2 つ（タブ禁止）、波括弧は K&R スタイル、1 行の長さは 120 文字程度、ワイルドカード import（`import java.util.*;`）禁止を厳守しなければならない（MUST）。
コード内の識別子（クラス名・メソッド名・変数名等）は標準的な英語命名規則に従い、クラス・主要メソッドの Javadoc コメント、非自明なロジックのインラインコメント、設計ドキュメント、およびコミットメッセージは原則として日本語で記述しなければならない（MUST）。
既存の無関係なコメントおよび Javadoc は、仕様変更により不要または不正確になった場合を除き保持しなければならない（MUST）。

理由: チーム全体でのコード可読性と一貫性を維持し、日本語での設計意図・仕様理解を迅速に行えるようにするため。

### III. テスト・品質ゲートの遵守（必須）

コードまたは設定を変更した場合は、`backend` および `frontend` の該当モジュールにおいて JUnit テスト（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、および Spotless（`mvn spotless:check`）をすべて実行し、失敗および違反が 0 件であることを確認してから完了報告・コミットを行わなければならない（MUST）。
新機能の追加やバグ修正においては、変更内容を検証する単体テストまたは統合テスト（MockMvc / H2 等）を追加・更新しなければならない（MUST）。
仕様が曖昧な点がある場合は推測で実装を進めず、事前に確認を行わなければならない（MUST）。

理由: 静的解析・フォーマット・自動テストを必須ゲートとすることで、回帰バグやスタイル逸脱が `develop` ブランチへ混入するのを防ぐため。

### IV. データベース整合性とマイグレーション規律

データ永続化には PostgreSQL 18 を使用し、テーブル・制約・インデックス定義は `DDL/01_create_tables.sql` および `docs/02_table_design.md` に整合させなければならない（MUST）。
既存テーブル構造を変更する場合は、`DDL/01_create_tables.sql` の更新に加えて既存データベース向けの冪等なマイグレーション SQL（例: `ADD COLUMN IF NOT EXISTS`）を `DDL/` 配下に追加しなければならない（MUST）。
データベースの初期化、大規模なファイル削除などの破壊的操作は、ユーザーの明示的な許可なく実行してはならない（MUST）。

理由: 新規構築環境と稼働中の既存コンテナ環境の双方でスキーマ不整合を防ぎ、安全なデータ移行を可能にするため。

### V. 最小変更・既存資産の再利用・セキュリティ衛生

実装時は既存のヘルパー、共通 DTO・クライアント、サービス層パターンを優先的に再利用し、重複ロジックを増やしてはならない（MUST）。
変更範囲は要求されたタスクに必要な最小限にとどめ、無関係な既存コードや設定をむやみに変更してはならない（MUST）。
ロールに基づくアクセス制御や認証チェックを回避・無効化してはならず、`.env` ファイル、API キー、JWT 秘密鍵などの機密情報を読み書き・出力・コミットしてはならない（MUST）。

理由: 保守性の高いシンプルなコードベースを維持しつつ、意図しない副作用や機密情報漏洩を防ぐため。

## 技術スタックおよびアーキテクチャ制約

- **言語 / ランタイム**: Java 21
- **フレームワーク / ライブラリ**: Spring Boot（`backend` / `frontend`）、Thymeleaf（SSR 画面）
- **データベース**: PostgreSQL 18（テスト時は H2 インメモリ DB 等を許容）
- **ビルド / 品質ツール**: Maven、`mvn test`（JUnit）、`mvn checkstyle:check`、`mvn spotless:check` / `mvn spotless:apply`
- **実行環境**: Docker / Docker Compose による `frontend`、`backend`、`db` のコンテナ構成
- **リポジトリ構成**:
  - `backend/`: REST API サーバー（Controller / Service / Repository / Entity / DTO / Security）
  - `frontend/`: Web UI サーバー（Controller / BackendApiClient / DTO / Thymeleaf テンプレート）
  - `DDL/`・`DML/`: テーブル定義・マイグレーション・初期データ SQL
  - `docs/`: 概要・テーブル定義書・API 仕様書・画面定義書・セットアップ／利用マニュアル

## 開発ワークフローおよび Git 運用規約

- **ブランチ運用**: `develop` ブランチへの直接 push は禁止する。最新 `develop` から `<プレフィックス>/<概要>`（小文字・ハイフン区切り：`feat/`、`fix/`、`refactor/`、`docs/`、`chore/`）の作業ブランチを作成し、Pull Request を経てマージする。
- **コミットメッセージ**: `<プレフィックス>: <変更内容の要約>`（`feat`、`fix`、`docs`、`style`、`refactor`、`test`、`chore`）の形式で日本語により記述する。ビルド生成物（`target/` 等）はコミット対象に含めない。
- **ドキュメント同期**: 機能追加・仕様変更時は該当する `docs/` 配下の設計書・マニュアルを合わせて更新し、ユーザー確認・テスト・Lint パス後にマージする。

## Governance

本憲法（Constitution）は `prj-mgr` における最上位の開発原則であり、`AGENTS.md` および `docs/` 配下の各種設計書と整合しつつ、すべての仕様策定（`/speckit-specify`）、設計（`/speckit-plan`）、タスク分解（`/speckit-tasks`）、および実装（`/speckit-implement`）の判断基準となる。

- **改定手順**: 原則の追加・変更・削除を行う場合は `/speckit-constitution` を通じて本ファイルを更新し、変更理由と影響範囲を明記してレビュー・承認を得なければならない（MUST）。
- **バージョニング方針**: セマンティックバージョニング（`MAJOR.MINOR.PATCH`）を採用する。後方互換性のない原則の削除・再定義は `MAJOR`、新規原則・セクション追加や実質的な拡張は `MINOR`、文言調整・誤字修正・明確化は `PATCH` とする。
- **遵守確認**: すべての Pull Request、コードレビュー、および `/speckit-analyze` 実行時に本憲法への適合性を確認しなければならない（MUST）。日常的な運用手順および開発コマンドの詳細は `AGENTS.md` を参照する。

**Version**: 1.0.0 | **Ratified**: 2026-12-03 | **Last Amended**: 2026-12-03
