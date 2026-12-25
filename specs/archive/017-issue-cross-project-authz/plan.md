# Implementation Plan: チケットの親チケット・バージョン・関連チケット指定におけるプロジェクト認可チェック強化

**Branch**: `017-issue-cross-project-authz` | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/017-issue-cross-project-authz/spec.md`

## Summary

チケットの `parentId`（単体作成・単体更新・テンプレート一括起票・CSV インポートの全 4 経路）、`versionId`（単体作成・単体更新）、および関連チケット追加（`addRelation`）に欠落していたプロジェクト認可・所属整合チェックを追加し、権限のない非公開プロジェクトの親チケットに対する自動ロールアップ改ざん（Cross-Project IDOR）や不正参照を防止する。

DB スキーマ・DTO・Frontend の変更は不要で、Backend の既存 3 サービス（`IssueService`, `IssueTemplateService`, `IssueBulkCsvService`）へ既存の `AuthorizationService` による検証を追加し、セキュリティ統合テストおよび API 仕様書を同期更新する最小変更で実現する。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot（Web / Data JPA / Security / Validation）

**Storage**: PostgreSQL 18（スキーマ変更なし）、単体・統合テストは H2 インメモリ DB

**Testing**: JUnit 5、Spring MockMvc、`@SpringBootTest`、Checkstyle、Spotless

**Target Platform**: Docker Compose（`frontend` / `backend` / `db` コンテナ構成、Linux / Windows ローカル開発）

**Project Type**: 2 モジュール Web アプリケーション（本機能の変更対象は `backend` および `docs` のみ）

**Performance Goals**: 既存のエンティティ取得・認可チェックをそのまま再利用するため追加負荷は無視できる水準

**Constraints**:
- DB スキーマ変更・DTO 変更・Frontend 変更なし
- エラー応答に非公開チケットの題名・プロジェクト名等の機密情報を含めないこと
- 既存の親参照を維持したままの子チケット更新は子プロジェクトの権限で許可すること
- 一括起票・CSV インポートで権限不足が発生した場合は 1 件も登録せず全件ロールバックすること

**Scale/Scope**: Backend 3 クラス（`IssueService`, `IssueTemplateService`, `IssueBulkCsvService`）、テスト 1 クラス（`IssueCrossProjectAuthzTest` 新設）、設計書同期（`docs/03_interface.md`, `docs/99_implement.md`）

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価（Phase 0 前） | 評価（Phase 1 設計後） | 確認内容 |
| :--- | :--- | :--- | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | 既存の `ErrorResponse` 形式（403 / 400）を維持し、`docs/03_interface.md` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | PASS | Google Java Style Guide および日本語コメント・設計書を遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | PASS | 全 4 経路の IDOR 拒否・バージョン整合・関連チケット認可の統合テストを追加し、Checkstyle・Spotless・全テスト PASS を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | DDL・スキーマ変更なし。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存の `AuthorizationService` を再利用して認可境界を強化し、変更範囲を最小限にとどめる。 |

## Project Structure

### Documentation (this feature)

```text
specs/017-issue-cross-project-authz/
├── plan.md                                  # 本ファイル
├── research.md                              # Phase 0 技術調査・設計判断
├── data-model.md                            # Phase 1 認可・整合性不変条件
├── quickstart.md                            # Phase 1 検証手順ガイド
├── contracts/
│   └── cross-project-authz-api.md           # Phase 1 API 認可契約
└── tasks.md                                 # Phase 2 タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/service/
│   ├── IssueService.java                            # createIssue/updateIssue の parentId ISSUE_EDIT 検証・applyIssueFields の versionId プロジェクト一致検証・addRelation の関連先閲覧権限検証
│   ├── IssueTemplateService.java                    # bulkCreateIssues の parentId ISSUE_EDIT 検証
│   └── IssueBulkCsvService.java                     # importIssues の parentId 新規/変更時 ISSUE_EDIT 検証
└── src/test/java/org/parfait/prjmgr/backend/
    └── IssueCrossProjectAuthzTest.java              # 新規: 全 4 経路の Cross-Project IDOR 拒否・親維持許可・versionId 不一致・addRelation 閲覧権限テスト

docs/
├── 03_interface.md                                  # parentId / versionId / addRelation の認可・整合性仕様を追記
└── 99_implement.md                                  # セキュリティ強化（認可チェック）実装状況を追記
```

**Structure Decision**: 新規サービスクラスは作らず、既存の `AuthorizationService` を既存 3 サービスから呼び出す最小差分で全認可境界を統一する。

## Complexity Tracking

Constitution Check に違反項目はないため記載不要。
