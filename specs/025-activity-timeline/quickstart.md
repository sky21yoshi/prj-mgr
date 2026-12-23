# Quickstart Validation Guide: 活動（アクティビティ）タイムラインの追加

**Feature**: `025-activity-timeline`  
**Date**: 2026-12-23

---

## 1. 自動テスト・品質ゲート実行

```powershell
# Backend（単体・MockMvc 統合テスト + Checkstyle + Spotless + JaCoCo）
Set-Location backend
mvn spotless:apply test checkstyle:check spotless:check

# Frontend（Controller テスト + Checkstyle + Spotless + JaCoCo）
Set-Location ..\frontend
mvn spotless:apply test checkstyle:check spotless:check
```

- 期待結果：両モジュールともに `BUILD SUCCESS`、テスト失敗 0 件、Checkstyle 違反 0 件、Spotless 差分 0 件。

---

## 2. 検証シナリオ（契約・データモデル準拠）

詳細は [contracts/activity-api.md](contracts/activity-api.md)・[contracts/activity-ui.md](contracts/activity-ui.md)・[data-model.md](data-model.md) を参照。

1. **4 種別イベントの時系列表示・リンク遷移（US1）**:
   - 共通ヘッダー「活動」またはプロジェクト詳細「活動」から `/activities` を開く。
   - チケット起票・更新／コメント・工数記録・コミットが JST 日付見出しごとに降順表示され、チケット関連は `/issues/{id}`、コミットは `/projects/{id}/repository` へ遷移できることを確認する。
2. **絞り込み・期間移動・権限保護（US2）**:
   - プロジェクト・イベント種別（全チェック解除時は全 4 種別フォールバック）・期間指定・前／次 30 日移動が機能することを確認する。
   - 非公開プロジェクトの非メンバーで全体表示した際に非公開イベントが 0 件であること、および非公開プロジェクト直接指定で `403` となることを確認する。
3. **マイページ「最近の活動」（US3）**:
   - ログイン状態で `/` を開き、「最近の活動」カード（最大 10 件）および「すべての活動を見る」リンクが表示されること、未ログイン時表示や 401 フォールバックが維持されることを確認する。
