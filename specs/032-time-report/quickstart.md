# Quickstart & Validation Guide: 工数集計・予実レポートの実装

**Date**: 2026-12-24
**Feature**: [spec.md](spec.md) | [data-model.md](data-model.md) | [contracts/time-report-api.md](contracts/time-report-api.md)

## 1. マイグレーション

新規テーブル・カラム追加はありません（既存 `time_entries`・`issues` 等からの動的集計）。

## 2. 自動テスト・Lint 品質ゲート

```powershell
cd backend; mvn spotless:apply test checkstyle:check spotless:check
cd frontend; mvn spotless:apply test checkstyle:check spotless:check
```

## 3. 主要検証シナリオ（End-to-End）

1. **多軸集計・期間推移（US1）**:
   - 工数管理画面（`/time-entries`）の「工数レポート」ボタンから `/time-entries/report` を開き、初期期間が JST 当月 1 日〜月末になっていること、「今月」「先月」「直近30日」「今年」クイック切替が動作することを確認する。
   - 集計軸（プロジェクト／ユーザー／作業分類／トラッカー）と期間粒度（月次／週次／日次）を切り替え、合計工数・件数・構成比が登録データと一致することを確認する。
2. **予実比較・二重計上防止（US2）**:
   - 「予実比較」タブで予定工数・累計実績工数・差異・消化率（%）が表示され、超過チケット（100% 超）が強調表示および「超過のみ表示」で抽出できることを確認する。
   - 予定工数未設定・0 時間のチケットで消化率が `-` になること、親子チケット存在時にプロジェクト予定工数合計が二重計上されないことを確認する。
3. **CSV 出力・権限制御・検索条件保持（US3）**:
   - 「集計CSV」「予実CSV」をダウンロードし、UTF-8 BOM 付きで文字化けせず数値が画面と一致することを確認する。
   - 非公開プロジェクト外ユーザーで全体集計に非公開データが含まれないこと、非公開プロジェクト直接指定で `403` 拒否されることを確認する。
   - 絞り込み後にチケット詳細へ遷移して戻った際に条件が自動復元され、「リセット」で初期化されることを確認する。
