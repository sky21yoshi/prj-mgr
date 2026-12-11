# Implementation Plan: チケット一覧の親子チケット階層表示改善

**Branch**: `012-issue-list-hierarchy` | **Date**: 2026-12-11 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/012-issue-list-hierarchy/spec.md`

## Summary

チケット一覧画面（`/issues`）において、親チケットの直下に紐づく子チケット（3 階層以上の孫チケットを含む）を連続配置し、階層の深さに応じたインデントおよび視覚的な階層記号（`└`）を付与して親子関係を一目で把握できるようにする。

バックエンドの既存検索 API `GET /api/issues` にオプトインの `hierarchical=true` パラメータを追加し、閲覧権限および検索条件に一致した全チケットを「各階層内：更新日時降順・同値時 ID 降順」の決定論的 DFS により親子階層順へ並べ替えて `depth` を付与したうえでページング（1 ページ 20 件）を適用する。これにより、フィルタで親が除外された子のトップレベル昇格、20 件超のページ跨ぎ、循環参照の安全処理、およびダッシュボード等の既存フラット表示との後方互換をすべて満たす。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot（Web / Data JPA / Security / Validation）、Thymeleaf（SSR）、Spring `RestClient`

**Storage**: PostgreSQL 18（既存 `issues.parent_id` を利用、スキーマ変更なし）、単体・統合テストは H2 インメモリ DB

**Testing**: JUnit 5、Spring MockMvc、`@SpringBootTest` / `@WebMvcTest`、Mockito、Checkstyle、Spotless

**Target Platform**: Docker Compose（`frontend` / `backend` / `db` コンテナ構成、Linux / Windows ローカル開発）

**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）

**Performance Goals**: 通常の社内プロジェクト規模（数百〜数千チケット）において、階層並べ替え後のチケット一覧応答が体感遅延なく（既存検索と同等水準で）返却されること

**Constraints**:

- DB スキーマ変更・マイグレーションなし（既存 `issues.parent_id` を再利用）
- 既存 API クライアントおよびダッシュボード「最近のチケット」への非破壊（`hierarchical` はオプトイン、既定 `false`）
- 循環参照・権限外の親チケット・6 階層以上の深い階層でも重複・欠落・無限ループ・レイアウト崩壊なし
- 既存の絞り込み・ページング・チェックボックス一括編集・CSV エクスポート／インポートと完全共存

**Scale/Scope**: チケット一覧 API（1 エンドポイント拡張）、チケット一覧画面（1 画面 + 共通 CSS 拡張）、設計書同期（`docs/03_interface.md`, `docs/04_display.md`, `docs/11_use_manual.md`, `docs/99_implement.md`）

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価（Phase 0 前） | 評価（Phase 1 設計後） | 確認内容 |
| :--- | :--- | :--- | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | `GET /api/issues?hierarchical=true` の JSON 通信のみを使用。Bearer JWT 認証・`ErrorResponse` 維持。`docs/03_interface.md`・`docs/04_display.md` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | PASS | Google Java Style Guide（2 スペース、K&R、ワイルドカード import 禁止）および日本語 Javadoc・コメント・設計書を遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | PASS | `backend`・`frontend` 双方に新規テストを追加し、`mvn spotless:apply test checkstyle:check spotless:check` 全パス・0 違反を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | 既存 `issues.parent_id` のみを使用し、DDL・テーブル定義への破壊的変更は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存 `IssueService.searchIssues` の権限・検索 `Specification`、既存 `IssueResponse`/`IssueDto`/`BackendApiClient`/`list.html` を最小変更で拡張する。 |

## Project Structure

### Documentation (this feature)

```text
specs/012-issue-list-hierarchy/
├── plan.md                              # 本ファイル
├── research.md                          # Phase 0 技術調査・設計判断
├── data-model.md                        # Phase 1 DTO・階層構築不変条件
├── quickstart.md                        # Phase 1 検証手順ガイド
├── contracts/
│   └── issues-hierarchy-api.md          # Phase 1 API・画面 UI 契約
└── tasks.md                             # Phase 2 タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── controller/
│   │   └── IssueController.java                     # GET /api/issues に hierarchical クエリ追加
│   ├── dto/
│   │   └── IssueResponse.java                       # depth フィールドおよび from(Issue, int) 追加
│   └── service/
│       └── IssueService.java                        # hierarchical=true 時の全件階層ソート＋ページング実装
└── src/test/java/org/parfait/prjmgr/backend/
    └── IssueHierarchySearchTest.java                # 新規: 親子・3階層・フィルタ親除外・ページ跨ぎ・循環参照・互換テスト

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── client/
│   │   └── BackendApiClient.java                    # hierarchical 指定対応の searchIssues オーバーロード追加
│   ├── controller/
│   │   └── IssueController.java                     # 一覧表示で hierarchical=true を指定
│   └── dto/
│       └── ApiDtos.java                             # IssueDto へ depth・27引数互換コンストラクタ・visualDepth() 追加
├── src/main/resources/
│   ├── static/css/
│   │   └── style.css                                # 子チケット行・階層インデント・記号スタイル追加
│   └── templates/issues/
│       └── list.html                                # 題名列の階層インデント・記号表示追加
└── src/test/java/org/parfait/prjmgr/frontend/
    ├── FrontendControllersTest.java                 # 既存 searchIssues モック追従
    ├── IssueOpenStatusFilterControllerTest.java     # 既存 searchIssues モック追従
    ├── IssueUnifiedAssigneeControllerTest.java      # 既存 searchIssues モック追従
    └── IssueListHierarchyControllerTest.java        # 新規: 階層インデント・記号・上限5段・一括選択共存テスト

docs/
├── 03_interface.md                                  # GET /api/issues の hierarchical パラメータ・depth 追記
├── 04_display.md                                    # チケット一覧画面の親子階層表示仕様追記
├── 11_use_manual.md                                 # 利用マニュアルのチケット一覧説明追記
└── 99_implement.md                                  # 実装状況メモ更新
```

**Structure Decision**: 既存の `backend/`（REST API）および `frontend/`（Thymeleaf SSR）の 2 モジュール構成をそのまま踏襲し、新規モジュール・新規テーブルは追加せず最小限の拡張で実装する。

## Complexity Tracking

Constitution Check に違反項目はないため記載不要。
