# Implementation Plan: 検索条件の保存と作業完了後の自動復元

**Branch**: `029-persist-search-filters` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/029-persist-search-filters/spec.md`

## Summary

検索・絞り込み条件を持つ全 9 画面（チケット一覧、ガントチャート、カレンダー、カンバンボード、活動、工数管理、チケットテンプレート一覧、祝日・休日管理、ロードマップ）において、ユーザーが指定した検索条件をログインセッション単位で画面別に自動保存し、作業完了後（登録・編集・削除・一括編集・詳細閲覧等）に一覧へ戻った際に保存済み条件を自動復元して表示する機能を追加する。
Frontend に共通のセッション保存ヘルパー `SearchFilterSessionStore` を新設して `SessionAuthHelper.clear()` と連動させ、各画面コントローラ・テンプレートのリセット導線（`?reset=1`）を統一対応する。Backend API およびデータベーススキーマの変更は不要。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.x（Web / Security / Thymeleaf）、Maven、Checkstyle、Spotless
**Storage**: HTTP セッション（インメモリセッション属性 `PRJ_MGR_SAVED_SEARCH_FILTERS`、DDL・Backend 変更なし）
**Testing**: JUnit 5、Spring Boot Test（MockMvc / Mockito）
**Target Platform**: Linux コンテナ（Docker Compose：`frontend` + `backend` + `db`）および Windows ローカル開発環境
**Project Type**: 2 モジュール Web アプリケーション（本機能は `frontend` モジュール内で完結）
**Performance Goals**: 追加 API 呼び出し・追加リダイレクトなし（ページ番号超過補正時のみ 1 回再検索）で即座に復元描画
**Constraints**: ログインセッション単位でユーザー分離・ログアウト時破棄、フラッシュメッセージ保全、既存 92 件の Frontend テストとの完全互換
**Scale/Scope**: 共通コンポーネント 1 クラス＋`SessionAuthHelper` 更新＋対象 9 コントローラおよび 9 テンプレート更新＋単体／統合テスト＋ドキュメント同期

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合状況 | 根拠・対応方針 |
| :--- | :---: | :--- |
| I. バックエンド・フロントエンド分離と REST API 契約 | **PASS** | 既存の REST API 契約を変更せず、UI セッション状態管理を `frontend` 層に閉じて実装する。`docs/04_display.md`・`docs/screens/README.md`・`docs/11_use_manual.md` を更新する。 |
| II. コーディング規約と日本語ドキュメント | **PASS** | Google Java Style（2 スペース・K&R・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを厳守。 |
| III. テスト・品質ゲートの遵守 | **PASS** | `SearchFilterSessionStoreTest` および各コントローラテストを追加し、`mvn clean test checkstyle:check spotless:check` を全パスさせる。 |
| IV. データベース整合性とマイグレーション規律 | **PASS** | DB スキーマ変更・マイグレーション・破壊的操作なし。 |
| V. 最小変更・既存資産の再利用・セキュリティ衛生 | **PASS** | 共通クラス `SearchFilterSessionStore` に保存・復元・クリアロジックを集約して重複を避け、`SessionAuthHelper.clear()` 連動によりログアウト時・401 切れ時の情報漏洩を確実に防止する。 |

**Post-Design Re-check**: Phase 1（`data-model.md`、`contracts/search-filter-persistence.md`、`quickstart.md`）完了後もすべてのゲートに違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/029-persist-search-filters/
├── plan.md                                # 本ファイル
├── research.md                            # Phase 0: 保存方式・フラッシュ保全・設計判断
├── data-model.md                          # Phase 1: セッション属性構造・対象 9 画面パラメータ定義
├── quickstart.md                          # Phase 1: 検証・動作確認ガイド
├── contracts/
│   └── search-filter-persistence.md       # Phase 1: リセット・復元・優先・エラー回復契約
└── checklists/
    └── requirements.md                    # 仕様品質チェックリスト
```

### Source Code (repository root)

```text
frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── web/
    │   │   │   ├── SearchFilterSessionStore.java        # 新規: セッション別・画面別検索条件ストア
    │   │   │   └── SessionAuthHelper.java               # 更新: clear() 時に保存検索条件も破棄
    │   │   └── controller/
    │   │       ├── IssueController.java                 # 更新: /issues 保存・復元・リセット・ページ補正
    │   │       ├── GanttController.java                 # 更新: /gantt 保存・復元・リセット
    │   │       ├── CalendarController.java              # 更新: /calendar 保存・復元・リセット
    │   │       ├── KanbanController.java                # 更新: /kanban 保存・復元・リセット
    │   │       ├── ActivityController.java              # 更新: /activities 保存・復元・リセット
    │   │       ├── TimeEntryController.java             # 更新: /time-entries 保存・復元・リセット
    │   │       ├── IssueTemplateController.java         # 更新: /issue-templates 保存・復元・リセット
    │   │       ├── AdminHolidayController.java          # 更新: /admin/holidays 保存・復元・リセット
    │   │       └── RoadmapController.java               # 更新: /projects/{id}/roadmap 保存・復元・リセット
    │   └── resources/templates/
    │       ├── issues/list.html                         # 更新: リセットリンクへ ?reset=1 付与
    │       ├── gantt/index.html                         # 更新: リセットリンクへ ?reset=1 付与
    │       ├── calendar/index.html                      # 更新: リセットリンクへ ?reset=1 付与
    │       ├── kanban/index.html                        # 更新: リセットリンクへ ?reset=1 付与
    │       ├── activities/index.html                    # 更新: リセットリンクへ ?reset=1 付与
    │       ├── time-entries/list.html                   # 更新: リセットリンク追加／?reset=1 付与
    │       ├── issue-templates/list.html                # 更新: リセットリンク追加／?reset=1 付与
    │       ├── admin/holidays.html                      # 更新: リセットリンク追加／?reset=1 付与
    │       └── projects/roadmap.html                    # 更新: リセットリンク追加／?reset=1 付与
    └── test/java/org/parfait/prjmgr/frontend/
        ├── web/
        │   └── SearchFilterSessionStoreTest.java        # 新規: ストア単体テスト＆ログアウト破棄検証
        └── controller/
            └── SearchFilterPersistenceTest.java         # 新規: 対象画面の保存・復元・リセット・優先・補正統合テスト

docs/
├── 04_display.md                                        # 更新: 共通仕様として検索条件自動保存・復元を追記
├── screens/README.md                                    # 更新: 全画面共通仕様に検索条件セッション保持ルール追記
└── 11_use_manual.md                                     # 更新: 検索条件の保存・復元・リセット手順を追記
```

**Structure Decision**: 本機能はログインセッション単位の画面 UI 状態管理であるため、既存の `frontend/web/` パッケージに `SearchFilterSessionStore` を新設し、既存の `SessionAuthHelper` および対象 9 コントローラへ最小変更で組み込む構成とする。

## Complexity Tracking

Constitution Check に違反はないため該当なし。
