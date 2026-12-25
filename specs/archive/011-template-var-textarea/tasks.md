# Tasks: チケットテンプレート説明欄プレースホルダー変数の複数行入力対応

**Input**: Design documents from `/specs/011-template-var-textarea/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/template-var-ui.md`, `quickstart.md`

**Tests**: プロジェクト憲法（Constitution Principle III）に従い、各ユーザーストーリーの MockMvc テストを必須タスクとして含める。

**Organization**: ユーザーストーリー単位（P1 → P2）で独立して実装・テスト可能なインクリメントとして構成する（セットアップ・DB/Backend 基盤変更なし）。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（別ファイルで未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`US1`, `US2`）
- 各タスクに対象ファイルパスを明記する

---

## Phase 1: User Story 1 - テンプレート一括起票画面での説明用変数の複数行入力 (Priority: P1) 🎯 MVP

**Goal**: テンプレート一括起票画面で説明欄のみに出現するプレースホルダー変数を複数行 `<textarea>`（全幅・リサイズ可）として表示し、改行付きテキストをリアルタイムプレビューおよび一括登録へそのまま展開する。

**Independent Test**: 一括起票画面 HTML に説明のみ変数の `<textarea>` 生成ロジックおよび `[name="varValue"]` セレクタが含まれること、および改行付き `varValue` を送信した際に `BulkIssueCreateRequest.variables` へ改行が保持されて渡されることを MockMvc テストで検証する。

- [x] T001 [P] [US1] `data-model.md` §2（クライアント変数モデル `name`, `multiline`）および `contracts/template-var-ui.md` §1 に従い、`frontend/src/main/resources/templates/issues/bulk-form.html` の `extractVariables`・`renderVariables`・`getCurrentVariableMap` を更新し、説明欄のみに出現する変数を `<textarea name="varValue" rows="3" class="form-control" style="resize:vertical;">`（親 `.form-group` は `grid-column: 1 / -1`）・題名に出現する変数を `<input type="text">` として生成し、`#template-variables-inputs [name="varValue"]` で値を取得してリアルタイムプレビューへ展開する
- [x] T002 [US1] テンプレート一括起票画面の説明用変数 `<textarea>` 生成・`[name="varValue"]` セレクタ出力、および改行を含む `varValue` 送信が `BulkIssueCreateRequest.variables` へ改行付きで渡されることを検証する MockMvc テストを `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java` に追加する（T001 依存）

**Checkpoint**: User Story 1（テンプレート一括起票画面の説明用変数複数行入力）が独立して動作・テスト可能（MVP 達成）

---

## Phase 2: User Story 2 - 通常の新規チケット起票画面でのテンプレート適用時の複数行入力 (Priority: P2)

**Goal**: 通常の新規チケット起票画面の「テンプレートから入力」でも、説明欄のみに出現するプレースホルダー変数を複数行 `<textarea>` として表示し、説明欄およびマークダウンプレビュー（`md:refresh`）へ改行付きで即時反映する。

**Independent Test**: 通常新規起票画面 HTML に説明のみ変数の `<textarea>` 生成ロジック・`[data-var-name]` セレクタ・`md:refresh` 連動が含まれることを MockMvc テストで検証する。

- [x] T003 [P] [US2] `data-model.md` §2（クライアント変数モデル `name`, `multiline`）および `contracts/template-var-ui.md` §2 に従い、`frontend/src/main/resources/templates/issues/form.html` の `extractSingleVars`・`onSingleTemplateSelect`・`getSingleVarMap` を更新し、説明欄のみに出現する変数を `<textarea rows="3" class="form-control" data-var-name="..." style="resize:vertical;">`（親 `.form-group` は `grid-column: 1 / -1`）・題名に出現する変数を `<input type="text">` として生成し、`#singleTemplateVarsInputs [data-var-name]` で値を取得して説明欄および `md:refresh` へ展開する
- [x] T004 [US2] 通常の新規チケット起票画面における説明用変数 `<textarea>` 生成ロジックおよび `[data-var-name]` セレクタ出力を検証する MockMvc テストを `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java` に追加する（T003 依存）

**Checkpoint**: User Story 1・User Story 2 の双方が独立して動作・テスト可能

---

## Phase 3: Polish & Cross-Cutting Concerns

**Purpose**: ドキュメント同期およびフロントエンド品質ゲートの最終確認

- [x] T005 [P] `docs/04_display.md` および `docs/11_use_manual.md` に、テンプレート適用時の説明専用プレースホルダー変数が複数行（`textarea`）入力に対応している旨を同期追記する
- [x] T006 `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` を実行し、全テストパス・Checkstyle 0 違反・Spotless clean および `specs/011-template-var-textarea/quickstart.md` の検証基準を満たすことを確認する（T001〜T005 依存）

---

## Dependencies & Execution Order

- **Phase 1 (US1)**: 依存なし — `T001` 完了後に `T002` を実施
- **Phase 2 (US2)**: Phase 1 と独立 — `T003` は `T001` と並列実行可能、`T003` 完了後に `T004` を実施
- **Phase 3 (Polish)**: `T005` は並列実行可能、`T006` は `T001`〜`T005` 完了後に実施

## Parallel Example

```text
# US1 と US2 のテンプレート編集を並列実行:
Task: "T001 [P] [US1] bulk-form.html の説明のみ変数 textarea 化"
Task: "T003 [P] [US2] form.html の説明のみ変数 textarea 化"
```

## Implementation Strategy

- **MVP First**: Phase 1（`T001`, `T002`）で一括起票画面の複数行入力を完成させ、続けて Phase 2（`T003`, `T004`）で通常新規起票画面へ展開し、Phase 3（`T005`, `T006`）でドキュメント同期・品質ゲートを完了する。
