# Implementation Plan: 親チケットへの子チケットのステータス・工数・進捗率自動反映

**Branch**: `014-parent-issue-rollup` | **Date**: 2026-12-15 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/014-parent-issue-rollup/spec.md`

## Summary

親チケットに紐づく子チケット（「却下」を除く有効な子チケット）のステータス・予定工数・進捗率から、親チケットおよび全祖先チケットのステータス・予定工数・進捗率を自動再計算して反映する機能を実装する。

バックエンドに専用の `IssueRollupService` を新設し、単体作成・更新・削除（`IssueService`）、テンプレート一括起票（`IssueTemplateService` → `IssueService.createIssue` 経由）、チェックボックス一括編集・CSV 一括インポート（`IssueBulkCsvService`）のすべてからボトムアップ再計算（循環参照防止・変化時のみ変更履歴記録）を実行する。また、`IssueResponse` / `IssueDto` に `hasChildren` を追加し、子チケットを持つ親チケットの編集画面（`issues/form.html`）で 3 項目を読み取り専用とするとともに、サーバー側の全更新経路でも 3 項目の手動上書きをエラーにせず保護する。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot（Web / Data JPA / Security / Validation）、Thymeleaf（SSR）、Spring `RestClient`

**Storage**: PostgreSQL 18（既存 `issues`・`issue_journals`・`issue_statuses` テーブルを利用、スキーマ変更なし）、単体・統合テストは H2 インメモリ DB

**Testing**: JUnit 5、Spring MockMvc、`@SpringBootTest` / `@WebMvcTest`、Mockito、Checkstyle、Spotless

**Target Platform**: Docker Compose（`frontend` / `backend` / `db` コンテナ構成、Linux / Windows ローカル開発）

**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）

**Performance Goals**: 親〜祖先の再計算はツリーの深さ（通常 1〜5 階層）に対して線形回数で完結し、既存の作成・更新・一括操作の応答性を損なわないこと

**Constraints**:
- DB スキーマ変更・DDL 変更なし
- 既存 API レスポンス・DTO コンストラクタとの後方互換性を維持（`hasChildren` は末尾追加・既定 `false`）
- ゼロ除算（工数合計 0 / 全未設定）・全子却下・全子削除・循環参照のいずれでもエラー・無限ループを起こさないこと
- 一括編集・CSV 更新で子持ち親チケットが対象に含まれてもエラーで止めず、3 項目の手動変更のみ無視して他項目を適用すること

**Scale/Scope**: Backend 6 クラス（`IssueRepository`, `IssueStatusRepository`, `IssueResponse`, `IssueRollupService` 新設, `IssueService`, `IssueBulkCsvService`）、Frontend 2 ファイル（`ApiDtos`, `templates/issues/form.html`）、設計書同期（`docs/03_interface.md`, `docs/04_display.md`, `docs/11_use_manual.md`, `docs/99_implement.md`）

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価（Phase 0 前） | 評価（Phase 1 設計後） | 確認内容 |
| :--- | :--- | :--- | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | `IssueResponse` への `hasChildren` 追加のみで既存 REST JSON 契約・JWT 認証を維持。`docs/03_interface.md`・`docs/04_display.md` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | PASS | Google Java Style Guide（2 スペース、K&R、ワイルドカード import 禁止）および日本語 Javadoc・コメント・設計書を遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | PASS | `backend`・`frontend` 双方に新規テストを追加し、`mvn clean spotless:apply test checkstyle:check spotless:check` 全パス・0 違反を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | 既存テーブル構造のみ使用し、DDL・マイグレーション変更は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | `IssueRollupService` に集計・履歴ロジックを一元化して重複を防ぎ、既存の認可チェック・一括トランザクション境界をそのまま維持する。 |

## Project Structure

### Documentation (this feature)

```text
specs/014-parent-issue-rollup/
├── plan.md                              # 本ファイル
├── research.md                          # Phase 0 技術調査・設計判断
├── data-model.md                        # Phase 1 DTO・集計不変条件
├── quickstart.md                        # Phase 1 検証手順ガイド
├── contracts/
│   └── parent-rollup-api.md             # Phase 1 API・画面 UI 契約
└── tasks.md                             # Phase 2 タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── dto/
│   │   └── IssueResponse.java                       # hasChildren フィールドおよび 3 引数 from 追加
│   ├── repository/
│   │   ├── IssueRepository.java                     # findByParentId, existsByParentId 追加
│   │   └── IssueStatusRepository.java               # findByName 追加
│   └── service/
│       ├── IssueRollupService.java                  # 新規: 親〜祖先ボトムアップ再計算・hasChildren・履歴記録
│       ├── IssueService.java                        # create/update/delete 連携・findIssue/updateIssue の hasChildren 設定・親3項目保護
│       └── IssueBulkCsvService.java                 # bulkEdit/importIssues の親3項目保護および影響親の一括再計算連携
└── src/test/java/org/parfait/prjmgr/backend/
    └── IssueParentRollupTest.java                   # 新規: ステータス/工数/進捗率計算・却下除外・3階層・削除/親変更・保護・一括/CSV/テンプレート・履歴・循環テスト

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/dto/
│   └── ApiDtos.java                                 # IssueDto へ hasChildren および 27/28 引数互換コンストラクタ追加
├── src/main/resources/templates/issues/
│   └── form.html                                    # 子持ち親編集時の 3 項目読み取り専用・disabled+hidden・自動集計案内表示
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── IssueParentRollupFormControllerTest.java     # 新規: hasChildren=true/false および新規画面の 3 項目読み取り専用制御テスト

docs/
├── 03_interface.md                                  # IssueResponse.hasChildren および親自動反映・3項目保護仕様を追記
├── 04_display.md                                    # チケット編集画面の自動集計読み取り専用仕様を追記
├── 11_use_manual.md                                 # 親子チケットのステータス・工数・進捗率自動反映の利用説明を追記
└── 99_implement.md                                  # 実装状況メモ更新
```

**Structure Decision**: 既存の `backend/`・`frontend/` の 2 モジュール構成を維持し、バックエンドに集計責務を集約する `IssueRollupService` のみを新設して最小変更かつ一貫した自動反映を実現する。

## Complexity Tracking

Constitution Check に違反項目はないため記載不要。
