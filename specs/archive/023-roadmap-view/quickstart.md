# Quickstart Validation Guide: ロードマップ画面（バージョン別進捗・達成状況）

**Feature**: `023-roadmap-view`  
**Date**: 2026-12-22

---

## 1. 自動テスト・品質ゲート実行

```powershell
# Backend（単体・MockMvc 統合テスト + Checkstyle + Spotless）
Set-Location backend
mvn spotless:apply test checkstyle:check spotless:check

# Frontend（Controller テスト + Checkstyle + Spotless）
Set-Location ..\frontend
mvn spotless:apply test checkstyle:check spotless:check
```

- 期待結果：両モジュールともに `BUILD SUCCESS`、テスト失敗 0 件、Checkstyle 違反 0 件、Spotless 差分 0 件。

---

## 2. 検証シナリオ（契約・データモデル準拠）

詳細は [contracts/roadmap-api.md](contracts/roadmap-api.md)・[contracts/roadmap-ui.md](contracts/roadmap-ui.md)・[data-model.md](data-model.md) を参照。

1. **基本表示・進捗算出・遅延判定（US1）**:
   - プロジェクト詳細画面（`/projects/{id}`）の「ロードマップ」ボタンから `/projects/{id}/roadmap` を開く。
   - 進行中バージョンが期日昇順（期日未設定は末尾）で表示され、完了済みバージョンは初期非表示であることを確認する。
   - 却下ステータスを除く完了／未完了件数、進捗率（完了＝100%、未完了＝`doneRatio` の平均四捨五入）、および JST 当日超過＋未完了ありバージョンの遅延強調を確認する。
2. **完了済み表示・トラッカー絞り込み・チケット詳細遷移（US2）**:
   - 「完了済みバージョンも表示」を ON にして `CLOSED` バージョンが表示されることを確認する。
   - トラッカーを選択して適用し、配下チケット一覧および各バージョンの件数・進捗率・工数合計が対象トラッカーのみで再集計されることを確認する。
   - 完了・却下チケットが視覚的に区別され、題名クリックで `/issues/{id}` へ遷移できることを確認する。
3. **工数予実・バージョン未設定チケット・非公開アクセス制御（US3）**:
   - 予定工数・実績工数合計および実績＞予定時の工数超過強調を確認する。
   - バージョン未設定の未完了チケット件数・折りたたみ一覧（最大 10 件）・プロジェクト未完了チケット一覧リンクを確認する。
   - 非公開プロジェクトの非メンバーで `GET /api/projects/{id}/roadmap` および `/projects/{id}/roadmap` へアクセスし、`403` で拒否されることを確認する。
