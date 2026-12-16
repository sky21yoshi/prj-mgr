# Implementation Plan: チケット更新履歴の項目名・値の日本語ラベル表示

**Branch**: `016-issue-journal-ja-labels` | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/016-issue-journal-ja-labels/spec.md`

## Summary

チケット詳細画面の「履歴・コメント」欄に表示される変更差分について、既存過去履歴を含めすべての項目名と参照値を日本語ラベル・人間可読な形式（マスタ名称・ユーザー表示名・`{グループ名}（グループ）`・`#ID 題名`・`%`・`時間`・「未設定」・「説明を更新しました」・担当者 1 行統合）で表示するとともに、単体チケット編集時の履歴記録対象を全 13 項目へ拡張する。

Backend に専用の `IssueJournalFormatterService` を新設して参照 ID のバッチ解決・非公開親チケットの閲覧権限チェック・日本語整形を一元化し、`IssueJournalResponse` / `ApiDtos.IssueJournalDto` へ後方互換を保って `List<String> displayDetails` を追加する。`detail.html` では `displayDetails` を表示する最小変更とする。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot（Web / Data JPA / Security / Validation）、Thymeleaf（SSR）、Spring `RestClient`

**Storage**: PostgreSQL 18（既存 `issue_journals` テーブルをそのまま利用、スキーマ変更・過去データ移行なし）、単体・統合テストは H2 インメモリ DB

**Testing**: JUnit 5、Spring MockMvc、`@SpringBootTest` / `@WebMvcTest`、Mockito、Checkstyle、Spotless

**Target Platform**: Docker Compose（`frontend` / `backend` / `db` コンテナ構成、Linux / Windows ローカル開発）

**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）

**Performance Goals**: 履歴一覧の参照 ID を種別ごとに事前収集して `findAllById` で一括ロードし、履歴件数に対して N+1 クエリを発生させないこと

**Constraints**:
- DB スキーマ変更・既存履歴データの書き換えなし
- 既存 API レスポンスの `details` および 7 引数 DTO コンストラクタとの後方互換性を維持
- 削除済み参照先・閲覧権限のない非公開プロジェクトの親チケット・未知キーのいずれでもエラーを起こさず安全にフォールバックし、権限外チケットの題名を露出しないこと

**Scale/Scope**: Backend 3 クラス（`IssueJournalResponse`, `IssueJournalFormatterService` 新設, `IssueService`）、Frontend 2 ファイル（`ApiDtos`, `templates/issues/detail.html`）、テスト 2 クラス、設計書同期（`docs/03_interface.md`, `docs/04_display.md`, `docs/11_use_manual.md`, `docs/99_implement.md`）

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価（Phase 0 前） | 評価（Phase 1 設計後） | 確認内容 |
| :--- | :--- | :--- | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | `IssueJournalResponse` へ `displayDetails` を追加するのみで既存 `details` 契約・JWT 認証を維持。`docs/03_interface.md`・`docs/04_display.md` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | PASS | Google Java Style Guide（2 スペース、K&R、ワイルドカード import 禁止）および日本語 Javadoc・コメント・設計書を遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | PASS | `backend`・`frontend` 双方にテストを追加し、`mvn clean spotless:apply test checkstyle:check spotless:check` 全パス・0 違反を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | 既存テーブル構造のみ使用し、DDL・マイグレーション変更は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | `IssueJournalFormatterService` に整形・権限チェックを集約し、非公開プロジェクトの親チケット題名漏洩を防止する。 |

## Project Structure

### Documentation (this feature)

```text
specs/016-issue-journal-ja-labels/
├── plan.md                                  # 本ファイル
├── research.md                              # Phase 0 技術調査・設計判断
├── data-model.md                            # Phase 1 DTO・フォーマット仕様
├── quickstart.md                            # Phase 1 検証手順ガイド
├── contracts/
│   └── issue-journal-labels-api.md          # Phase 1 API・画面 UI 契約
└── tasks.md                                 # Phase 2 タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── dto/
│   │   └── IssueJournalResponse.java                # displayDetails 追加および 7 引数互換維持
│   └── service/
│       ├── IssueJournalFormatterService.java        # 新規: バッチ ID 解決・権限チェック・担当者1行統合・日本語フォーマット
│       └── IssueService.java                        # updateIssue 全13項目差分記録拡張、findJournals で Formatter 連携
└── src/test/java/org/parfait/prjmgr/backend/
    └── IssueJournalJapaneseLabelsTest.java          # 新規: 全13項目記録・日本語ラベル・担当者統合・説明表示・非公開親権限・削除済みフォールバック・自動反映履歴検証

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/dto/
│   └── ApiDtos.java                                 # IssueJournalDto へ displayDetails および 7 引数互換コンストラクタ追加
├── src/main/resources/templates/issues/
│   └── detail.html                                  # displayDetails 優先表示（空時 details フォールバック）
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── IssueJournalDetailViewTest.java              # 新規: detail 画面での displayDetails 日本語描画・フォールバック検証

docs/
├── 03_interface.md                                  # GET /api/issues/{id}/journals の displayDetails および PUT /api/issues/{id} の全13項目履歴記録追記
├── 04_display.md                                    # チケット詳細画面の履歴日本語ラベル・担当者1行統合・説明表示仕様追記
├── 11_use_manual.md                                 # 変更履歴の日本語表示・単体編集全項目記録の説明更新
└── 99_implement.md                                  # 実装状況メモ更新
```

**Structure Decision**: 既存の `backend/`・`frontend/` 2 モジュール構成を維持し、Backend に `IssueJournalFormatterService` のみを新設することで、認可境界・バッチ最適化・過去履歴互換・Frontend 最小変更をすべて同時に満たす。

## Complexity Tracking

Constitution Check に違反項目はないため記載不要。
