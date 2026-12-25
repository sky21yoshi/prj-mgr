---
description: "カンバンボードの追加（028-kanban-board）実装タスクリスト"
---

# Tasks: カンバンボードの追加

**Input**: Design documents from `/specs/028-kanban-board/`
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/kanban-api.md`, `quickstart.md`

**Tests**: 本リポジトリの憲法（Constitution III）に基づき、Backend・Frontend 双方に単体テストおよび統合テスト（MockMvc）を含めます。

**Organization**: ユーザーストーリー単位（P1 → P2 → P3）で独立実装・独立検証できるよう構成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）
- すべてのタスクに対象ファイルパスを明記

## Path Conventions

- **Backend**: `backend/src/main/java/org/parfait/prjmgr/backend/` / `backend/src/test/java/org/parfait/prjmgr/backend/`
- **Frontend**: `frontend/src/main/java/org/parfait/prjmgr/frontend/` / `frontend/src/main/resources/` / `frontend/src/test/java/org/parfait/prjmgr/frontend/`
- **Docs**: `docs/`

---

## Phase 1: Setup (データアクセス補助)

**Purpose**: カンバン表示時の子チケット有無判定を N+1 なしで実行するリポジトリクエリを整備する

- [X] T001 `IssueRepository` に指定 ID 集合のうち子チケットを持つ親 ID を一括取得する `findParentIdsWithChildren(Collection<Long> parentIds)` メソッドを追加する in `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueRepository.java`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: 全ユーザーストーリーで共通利用する Backend / Frontend DTO および API クライアント契約を整備する

**⚠️ CRITICAL**: Phase 2 完了後にユーザーストーリー実装（Phase 3〜5）を開始する

- [X] T002 [P] Backend のカンバン API DTO 群（`KanbanCardItem`, `KanbanColumn`, `KanbanResponse`, `KanbanMoveRequest`, `KanbanMoveResponse`）を作成する（制約・型は `data-model.md` の `KanbanResponse.includeClosed`, `KanbanResponse.limit`, `KanbanResponse.truncated`, `KanbanColumn.count`, `KanbanCardItem.doneRatio`, `KanbanCardItem.overdue`, `KanbanCardItem.hasChildren`, `KanbanCardItem.editable`, `KanbanCardItem.movable`, `KanbanMoveRequest.statusId`, `KanbanMoveResponse.changed`, `KanbanMoveResponse.parentRefreshRequired` に準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/dto/KanbanCardItem.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/KanbanColumn.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/KanbanResponse.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/KanbanMoveRequest.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/KanbanMoveResponse.java`
- [X] T003 [P] Frontend の DTO レコード群（`KanbanCardItemDto`, `KanbanColumnDto`, `KanbanResponseDto`, `KanbanMoveRequest`, `KanbanMoveResponseDto`）を追加する（`data-model.md` の Backend DTO 定義に対応） in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [X] T004 Frontend の `BackendApiClient` に `GET /api/kanban` 呼び出しメソッド `getKanban(...)` および `PATCH /api/kanban/issues/{issueId}/status` 呼び出しメソッド `moveKanbanIssueStatus(...)` を追加する（`contracts/kanban-api.md` 準拠、depends on T003） in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: 共通 DTO と API 通信基盤が整い、各ユーザーストーリーの実装を開始可能

---

## Phase 3: User Story 1 - ステータス別カンバンボード表示とカード詳細遷移 (Priority: P1) 🎯 MVP

**Goal**: ログイン済みユーザーがステータスマスタ順の縦列上でチケットカード（期日昇順→優先度順→更新日時降順→ID 昇順、期限超過強調、権限・子有無判定付き）を俯瞰し、チケット詳細へ遷移できるようにする

**Independent Test**: 複数ステータスのチケットと非公開プロジェクトを用意し、`GET /api/kanban` および `GET /kanban` で列順・列件数・カード情報・期限超過強調・チケット詳細リンク・上限 500 件 `truncated`・非公開プロジェクト除外を単独検証できる

### Implementation for User Story 1

- [X] T005 [US1] Backend の `KanbanService` にボードデータ集約処理（ステータスマスタ表示順の列構築、`IssueService.buildSearchSpecification` 再利用、期日昇順→優先度 `displayOrder` 昇順→更新日時降順→ID 昇順ソート、一括子有無判定、プロジェクト別 `ISSUE_EDIT` 権限判定、JST 期限超過判定、上限 500 件 `truncated`、`data-model.md` の `KanbanResponse.limit` / `KanbanResponse.truncated` / `KanbanColumn.count` / `KanbanCardItem.overdue` / `KanbanCardItem.hasChildren` / `KanbanCardItem.editable` / `KanbanCardItem.movable` に準拠）を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/KanbanService.java`
- [X] T006 [US1] Backend の `KanbanController` に `GET /api/kanban` エンドポイントを実装する（`contracts/kanban-api.md` 準拠、Bearer JWT 必須、depends on T005） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/KanbanController.java`
- [X] T007 [US1] Frontend の `KanbanController` に `GET /kanban` の初期ボード表示処理（認証チェック、API 取得、エラー時空ボードフォールバック）を実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/KanbanController.java`
- [X] T008 [US1] Frontend のカンバンボード画面テンプレートを作成し、ステータス列ヘッダー（ステータス名・件数バッジ）・カード（チケット番号・題名リンク・プロジェクト名・トラッカー・優先度・担当者・期日・期限超過強調・進捗率・子持ち親自動集計バッジ）・上限超過警告バナー・空列表示を実装する in `frontend/src/main/resources/templates/kanban/index.html`
- [X] T009 [P] [US1] カンバンボード横スクロールコンテナ・ステータス列・カード・期限超過強調・ドラッグ中ハイライト用の CSS スタイルを追加する in `frontend/src/main/resources/static/css/style.css`

### Tests for User Story 1

- [X] T010 [P] [US1] Backend の `KanbanServiceTest` および `KanbanControllerTest` を作成し、ステータス順列構築、カード並び順、JST 期限超過判定、子有無・編集可否フラグ、上限 500 件 `truncated`、非公開プロジェクト除外（一覧除外・明示指定 403）、未認証 401 を検証する in `backend/src/test/java/org/parfait/prjmgr/backend/service/KanbanServiceTest.java`, `backend/src/test/java/org/parfait/prjmgr/backend/controller/KanbanControllerTest.java`
- [X] T011 [P] [US1] Frontend の `KanbanControllerTest` を作成し、ボード描画・列件数・カード詳細リンク・期限超過表示・子持ち親移動不可表示・未認証時の `/login` リダイレクトを検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/KanbanControllerTest.java`

**Checkpoint**: User Story 1（MVP）が単体で動作・テスト可能

---

## Phase 4: User Story 2 - カード移動によるステータス即時更新と既存ルール連動 (Priority: P2)

**Goal**: 編集権限を持つユーザーがドラッグ＆ドロップ（および代替ステータスセレクト）で別列へ移動し、変更履歴・実績日 JST 自動入力・親チケット自動集計・子持ち親保護・失敗時ロールバックを完全連動させる

**Independent Test**: 編集権限ユーザー・閲覧専用ユーザー・通常チケット・親子チケットを用意し、ステータス移動の永続化、履歴・実績日記録、親自動集計＆画面リロード判定、子持ち親 400 保護、閲覧専用 403 拒否、同一列ドロップ無変更を単独検証できる

### Implementation for User Story 2

- [X] T012 [US2] Backend の `KanbanService` に `moveIssueStatus(Long issueId, Long statusId, Long userId)` を実装し、存在確認（404）、`ISSUE_EDIT` 権限検証（403）、同一ステータス早期返却（`changed = false`）、子持ち親チケット保護（400）、および既存 `IssueService.updateIssue(...)` 呼び出しによる履歴・実績日・親自動集計連動と `parentRefreshRequired` 判定を実装する（`data-model.md` の `KanbanMoveRequest.statusId`, `KanbanMoveResponse.changed`, `KanbanMoveResponse.parentRefreshRequired` 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/service/KanbanService.java`
- [X] T013 [US2] Backend の `KanbanController` に `PATCH /api/kanban/issues/{issueId}/status` エンドポイントを追加する（`@Valid @RequestBody KanbanMoveRequest`、`contracts/kanban-api.md` 準拠、depends on T012） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/KanbanController.java`
- [X] T014 [US2] Frontend の `KanbanController` に Ajax 中継エンドポイント `POST /kanban/issues/{issueId}/status`（CSRF 保護、`BackendApiClient.moveKanbanIssueStatus` 呼び出し、成功時 `KanbanMoveResponseDto` / エラー時該当 HTTP ステータス＋`{"message": ...}` 返却）を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/KanbanController.java`
- [X] T015 [US2] Frontend の `index.html` に HTML5 Drag & Drop および代替ステータス移動セレクト（`movable == true` のカードのみ有効、CSRF ヘッダ付き `fetch` 送信、同一列ドロップ抑止、`parentRefreshRequired == true` 時の自動再読み込み、通常移動時の DOM 移動＆列件数・装飾更新、失敗時の元位置ロールバック＆エラー通知表示）を実装する in `frontend/src/main/resources/templates/kanban/index.html`

### Tests for User Story 2

- [X] T016 [US2] Backend / Frontend のテストに、ステータス移動成功（変更履歴・実績開始／完了日自動入力・親自動集計・`parentRefreshRequired`）、同一ステータス無変更、子持ち親 400 拒否、閲覧専用ユーザー 403 拒否、および Frontend `POST /kanban/issues/{id}/status` 成功・エラー応答検証を追加する in `backend/src/test/java/org/parfait/prjmgr/backend/controller/KanbanControllerTest.java`, `backend/src/test/java/org/parfait/prjmgr/backend/service/KanbanServiceTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/KanbanControllerTest.java`

**Checkpoint**: User Story 1 + User Story 2 が独立して動作・テスト可能

---

## Phase 5: User Story 3 - ボード絞り込み・クローズ列表示切替・プロジェクト導線 (Priority: P3)

**Goal**: 6 条件絞り込み＆リセット、クローズ済みステータス列の表示／非表示切替（初期 ON）、および共通ヘッダー・プロジェクト詳細・ボード内新規起票導線を提供する

**Independent Test**: 複数プロジェクト・担当者・バージョン・クローズ済みチケットを用意し、各絞り込み条件とリセット、`includeClosed=false` での未クローズ列のみ表示、およびヘッダー／プロジェクト詳細からの遷移を単独検証できる

### Implementation for User Story 3

- [X] T017 [US3] Frontend の `KanbanController` に絞り込み条件解析（プロジェクト・トラッカー・優先度・統合担当者・プロジェクト選択時のみ有効な対象バージョン・キーワード・`includeClosed` 既定 `true`、不正フィルタ時エラー表示、`data-model.md` セクション 3 準拠）およびマスタ／プロジェクト／ユーザー／グループ／バージョン選択肢のモデル投入を実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/KanbanController.java`
- [X] T018 [US3] Frontend の `index.html` に絞り込み検索フォーム（「クローズ済み列を表示」チェックボックス・絞り込み／リセットボタン）および「新規チケット起票」ボタンを追加する in `frontend/src/main/resources/templates/kanban/index.html`
- [X] T019 [P] [US3] 共通ヘッダーナビゲーションにログイン時表示の「カンバン」リンク（`/kanban`）を追加する in `frontend/src/main/resources/templates/fragments/layout.html`
- [X] T020 [P] [US3] プロジェクト詳細画面の操作ボタン群に「カンバン」ボタン（`/kanban?projectId={id}`）を追加する in `frontend/src/main/resources/templates/projects/detail.html`

### Tests for User Story 3

- [X] T021 [US3] Backend / Frontend のテストに、絞り込み条件（プロジェクト・担当者・バージョン・キーワード・`includeClosed=false`）、不正フィルタ検証、およびヘッダー／プロジェクト詳細導線検証を追加する in `backend/src/test/java/org/parfait/prjmgr/backend/controller/KanbanControllerTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/KanbanControllerTest.java`

**Checkpoint**: 全ユーザーストーリー（US1〜US3）が独立して動作・テスト可能

---

## Phase 6: Polish & Cross-Cutting Concerns (ドキュメント同期・品質ゲート)

**Purpose**: プロジェクト規約（`AGENTS.md` Section 7・Constitution III）に従い設計ドキュメントを同期し、全テスト・Lint・フォーマットゲートを通過させる

- [X] T022 [P] API 仕様書・画面レイアウト定義書・画面詳細設計書目次およびカンバンボード画面詳細設計書を更新・新規作成する in `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/README.md`, `docs/screens/SCR-25_kanban.md`
- [X] T023 [P] UML・利用マニュアル・実装状況ドキュメントを更新する in `docs/05_uml.md`, `docs/11_use_manual.md`, `docs/99_implement.md`
- [X] T024 Backend・Frontend 両モジュールで `mvn clean test checkstyle:check spotless:check` を実行し、全テスト合格・Checkstyle 違反 0 件・Spotless 準拠を確認する（`quickstart.md` 検証） in `backend/pom.xml`, `frontend/pom.xml`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即座に開始可能
- **Phase 2 (Foundational)**: Phase 1 完了後 — **全ユーザーストーリーをブロック**
- **Phase 3 (US1 - P1 MVP)**: Phase 2 完了後に開始可能
- **Phase 4 (US2 - P2)**: Phase 3 の `KanbanService`・`KanbanController`・`index.html` 基盤の拡張として順次実施
- **Phase 5 (US3 - P3)**: Phase 3〜4 上に順次拡張（T019・T020 は並列可）
- **Phase 6 (Polish)**: 全ユーザーストーリー完了後に実施（T022・T023 は並列可、T024 を最終ゲートとして実行）

### Parallel Opportunities

- **Phase 2**: T002（Backend DTO）と T003（Frontend DTO）は並列実行可能
- **Phase 3 (US1)**: T009（CSS）、T010（Backend テスト）、T011（Frontend テスト）は対象実装完了後に並列実行可能
- **Phase 5 (US3)**: T019（`layout.html`）と T020（`projects/detail.html`）は並列実行可能
- **Phase 6 (Polish)**: T022（API・画面系ドキュメント）と T023（UML・マニュアル系ドキュメント）は並列実行可能

### Parallel Example: User Story 1

```text
# Phase 2 並列:
T002: Backend Kanban* DTO 5 クラス作成
T003: Frontend ApiDtos.java へ Kanban*Dto 追加

# Phase 3 並列（T006・T008 完了後）:
T009: style.css へカンバン用スタイル追加
T010: Backend KanbanServiceTest / KanbanControllerTest 作成
T011: Frontend KanbanControllerTest 作成
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）→ Phase 2（Foundational）を完了
2. Phase 3（User Story 1）を実装・テスト検証
3. この時点でステータス別カンバンボード表示・詳細遷移・権限保護が実用可能な MVP として成立

### Incremental Delivery

1. Setup + Foundational → 基盤完成
2. User Story 1（P1）→ ステータス別ボード表示・カード並び順・期限超過強調（MVP）
3. User Story 2（P2）→ D&D＋代替セレクトによるステータス即時更新・既存ルール完全連動
4. User Story 3（P3）→ 6 条件絞り込み・クローズ列トグル・ヘッダー＆プロジェクト詳細導線
5. Polish → ドキュメント同期（`docs/`）＋品質ゲート（テスト・Checkstyle・Spotless）全パス
