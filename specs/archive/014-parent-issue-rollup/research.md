# Research: 親チケットへの子チケットのステータス・工数・進捗率自動反映

**Feature**: `014-parent-issue-rollup` | **Date**: 2026-12-15

## Decision 1: 集計ロジックの配置（`IssueRollupService` の分離）

- **Decision**: バックエンドに専用の `IssueRollupService` を新設し、単体操作（`IssueService`）・テンプレート一括起票（`IssueTemplateService` → `IssueService.createIssue` 経由）・一括編集および CSV インポート（`IssueBulkCsvService`）のすべてから共通利用する。
- **Rationale**:
  - `IssueService` と `IssueBulkCsvService` の双方から親チケット再計算および子チケット有無判定（`hasChildren`）を行う必要があり、専用サービスに集約することで循環依存とロジック重複を排除できる（Constitution Principle V）。
  - 単一の再計算実装を通すことで、どの経路（単体・テンプレート・一括編集・CSV・削除・親付け替え）でも 100% 同一の計算結果と履歴記録を保証できる。
- **Alternatives considered**:
  - **DB トリガー（PostgreSQL PL/pgSQL）で実装**: H2 インメモリ DB を使用する JUnit 統合テスト環境で動作せず、テストと本番の乖離・保守性低下を招くため却下。
  - **JPA `@EntityListeners` コールバックで実装**: トランザクション内の flush 順序制御や操作ユーザー（`User`）の引き渡し・変更履歴（`issue_journals`）記録が煩雑になるため却下。

## Decision 2: 予定工数・進捗率・ステータスの厳密な算出アルゴリズム

- **Decision**:
  - 対象子チケット: `issueRepository.findByParentId(parentId)` からステータス名 `"却下"` の子チケットを除外した `activeChildren`。
  - `activeChildren.isEmpty()`（子 0 件、または全子却下）: 親チケットのステータス・予定工数・進捗率を変更せず現状維持（FR-005）。
  - **予定工数（FR-002）**: 有効子のうち 1 件でも `estimatedHours != null` であれば、未設定を `0` として合算した `BigDecimal`（小数 2 桁 `HALF_UP`）を設定。全有効子が `null` の場合は `null` とする。
  - **進捗率（FR-004）**:
    - 合計工数 $> 0$ の場合: 数学的に $\frac{\sum (\text{子工数} \times \text{子進捗率}/100)}{\text{合計工数}} \times 100 = \frac{\sum (\text{子工数} \times \text{子進捗率})}{\text{合計工数}}$ であるため、分子 `Σ (childHours × child.doneRatio)` を合計工数で除算し `RoundingMode.HALF_UP` で整数（0〜100 クランプ）へ丸める（途中丸め誤差を防止）。
    - 合計工数 $= 0$（全有効子の工数が `null` または `0`）の場合: ゼロ除算を避け、有効子の `doneRatio` 単純平均（`HALF_UP` 整数）とする。
  - **ステータス（FR-003）**:
    - 有効子すべてが `"新規"` → `"新規"`
    - 有効子すべてが `"完了"` → `"完了"`
    - 上記以外 → `"進行中"`
    - 該当ステータス名は `IssueStatusRepository.findByName(...)` で取得し、万一マスタに存在しないテスト環境等では既存ステータスを維持する。
  - **多階層連鎖（FR-007）**: `visited` ID 集合で循環参照を防ぎながら `parent -> parent.getParent() -> ...` へボトムアップで再帰（反復ループ）適用する。
- **Rationale**:
  - 途中除算を省いた厳密な `BigDecimal` 演算により浮動小数点誤差を排除でき、全境界条件（ゼロ除算、未設定混在、全子却下、循環参照）を安全に処理できる。

## Decision 3: 子チケットを持つ親チケットの編集保護（FR-006）

- **Decision**:
  - **API レスポンス**: `IssueResponse` および Frontend `ApiDtos.IssueDto` の末尾に `boolean hasChildren` を追加（既存コンストラクタ・ファクトリは `false` 委譲で完全後方互換）。`findIssue`（詳細・編集フォーム取得）および `updateIssue` で `issueRollupService.hasChildren(id)` を設定する。
  - **Frontend 編集画面（`issues/form.html`）**: `isEdit && issue.hasChildren` の場合、`statusId` を `disabled`＋送信用 hidden input、`estimatedHours`・`doneRatio` を `readonly` とし、「※ 子チケットから自動集計されます」の案内を表示する。
  - **Backend 更新保護**: 単体更新（`IssueService.updateIssue`）・一括編集（`IssueBulkCsvService.bulkEditIssues`）・CSV インポート更新（`IssueBulkCsvService.importIssues`）のすべてで、`hasChildren == true` の親チケットに対する `status`・`estimatedHours`・`doneRatio` の手動変更指定をエラーにせず無視（既存値を維持）し、他項目の更新は通常どおり適用する。
- **Rationale**:
  - UI とサーバー側の双方で保護することで、ブラウザ編集・一括編集・CSV 更新・API 直接呼び出しのいずれの経路でも親子間の不整合を防げる。
  - `disabled` な `<select>` はフォーム送信されないため hidden input を併用することで既存フロントエンドコントローラの `@RequestParam Long statusId` 契約を壊さずに済む。

## Decision 4: 自動反映時の変更履歴記録（FR-008）

- **Decision**: 親チケットの `statusId`・`estimatedHours`・`doneRatio` のいずれかが実際に変化した場合（`BigDecimal` は `compareTo == 0` で同値判定）のみ、`IssueJournal` を 1 件作成し、`user = 操作ユーザー`、`notes = "子チケットの更新に伴い自動反映しました。"`、`details` に変更項目差分（`statusId`, `estimatedHours`, `doneRatio`）を記録する。変化がない場合は履歴を追加しない。
- **Rationale**:
  - 既存の `issue_journals` テーブル構造と `IssueService` の差分フォーマット（`field`, `oldValue`, `newValue`）をそのまま再利用でき、監査追跡性とノイズ抑止を両立できる。
