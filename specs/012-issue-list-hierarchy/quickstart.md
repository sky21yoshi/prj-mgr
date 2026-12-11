# Quickstart Validation Guide: チケット一覧の親子チケット階層表示改善

**Feature**: `012-issue-list-hierarchy` | **Date**: 2026-12-11

## 前提条件

- Java 21 / Maven 3.9+ が利用可能であること
- 設計仕様・契約:
  - 仕様書: [spec.md](spec.md)
  - データモデル: [data-model.md](data-model.md)
  - API / UI 契約: [contracts/issues-hierarchy-api.md](contracts/issues-hierarchy-api.md)

## 1. 自動テスト・品質ゲート検証

### Backend テスト & Lint

```powershell
cd backend
mvn spotless:apply test checkstyle:check spotless:check
```

期待結果:

- 既存テストおよび新規階層検索テスト（親直下配置、3 階層以上、兄弟更新日時降順・ID 降順、フィルタによる親除外、20 件超のページ境界跨ぎ、循環参照、フラット後方互換）がすべて PASS すること。
- Checkstyle 違反 0 件、Spotless チェックパス。

### Frontend テスト & Lint

```powershell
cd frontend
mvn spotless:apply test checkstyle:check spotless:check
```

期待結果:

- 既存テストおよび新規階層表示テスト（`hierarchical=true` 送信、`depth=0` の通常表示、`depth>=1` の `issue-row-child`・`└` 記号・インデント設定、6 階層以上の上限 5 段固定、チェックボックス共存、`HomeController` のフラット表示維持）がすべて PASS すること。
- Checkstyle 違反 0 件、Spotless チェックパス。

## 2. 手動確認シナリオ（Docker / ローカル起動時）

1. **基本親子・3 階層表示（US1）**:
   - 親チケット A、子チケット A-1・A-2、孫チケット A-1-1、および無関係なチケット B を作成し、`/issues` を開く。
   - 親 A の直下に子 A-1（インデント 1 段 + `└`）→ 孫 A-1-1（インデント 2 段 + `└`）→ 子 A-2（インデント 1 段 + `└`）が連続表示され、無関係なチケット B が間に割り込まないことを確認する。
2. **絞り込み・親除外（US2 / FR-005）**:
   - 親チケットをクローズ、子チケットを未クローズのまま「未クローズ」フィルタで表示し、子チケットがトップレベル（インデント 0・`└` なし）として表示されることを確認する。
3. **一括操作・ダッシュボード非影響（US2 / FR-007）**:
   - 階層表示された親子チケットをチェックボックス選択し、一括編集・CSV エクスポートが正常動作することを確認する。
   - トップページ（`/`）の「最近のチケット」が従来どおりフラットな更新日時順で表示されることを確認する。
