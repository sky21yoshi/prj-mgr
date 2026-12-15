# Quickstart Validation Guide: 親チケットへの子チケット自動反映

**Feature**: `014-parent-issue-rollup` | **Date**: 2026-12-15

## 前提条件

- Java 21 / Maven 3.9+ が利用可能であること
- 設計仕様・契約:
  - 仕様書: [spec.md](spec.md)
  - データモデル: [data-model.md](data-model.md)
  - API / UI 契約: [contracts/parent-rollup-api.md](contracts/parent-rollup-api.md)

## 1. 自動テスト・品質ゲート検証

### Backend テスト & Lint

```powershell
cd backend
mvn clean spotless:apply test checkstyle:check spotless:check
```

期待結果:

- 新規テスト（全子新規→新規、全子完了＋却下混在→完了、混在→進行中、予定工数合計上書き、加重平均進捗率四捨五入、工数 0/未設定時のゼロ除算回避・単純平均、全子却下時現状維持、3 階層ボトムアップ連鎖、循環参照安全停止、子削除・親付け替え時の旧親/新親再計算、親手動更新・一括編集・CSV 更新時の 3 項目保護、テンプレート一括起票連携、自動反映履歴記録、変化なし時の不要履歴抑止、`hasChildren` 返却）および既存テストすべてが PASS すること。
- Checkstyle 違反 0 件、Spotless チェックパス。

### Frontend テスト & Lint

```powershell
cd frontend
mvn clean spotless:apply test checkstyle:check spotless:check
```

期待結果:

- 新規テスト（`hasChildren=true` の編集画面で `statusId` disabled＋hidden、`estimatedHours`・`doneRatio` readonly、自動集計案内表示、`hasChildren=false` および新規画面では通常編集可能）および既存テストすべてが PASS すること。
- Checkstyle 違反 0 件、Spotless チェックパス。

## 2. 手動確認シナリオ（Docker / ローカル起動時）

1. **基本集計（US1）**: 親チケットを作成し、子チケット 2 件（予定工数 `2.0h` / `6.0h`、進捗率 `50%` / `100%`）を登録・更新して、親の予定工数が `8.00`、進捗率が `88%`、ステータスがルールどおり自動更新されること、および親詳細の履歴に自動反映差分が記録されることを確認する。
2. **編集画面の読み取り専用（FR-006）**: 子チケットを持つ親チケットの編集画面を開き、ステータス・予定工数・進捗率が読み取り専用（「子チケットから自動集計されます」表示）になっていることを確認する。
3. **却下除外・3 階層連鎖（US2）**: 子チケットの 1 件を「却下」にしたとき工数・進捗率・ステータス判定から除外されること、および孫チケット更新時に子→親へ連鎖反映されることを確認する。
