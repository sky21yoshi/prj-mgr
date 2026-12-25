[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-27: 工数集計・予実レポート 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-27` |
| 画面名 | 工数集計・予実レポート |
| URL・HTTP メソッド | レポート表示: `GET /time-entries/report`<br>集計 CSV 出力: `GET /time-entries/report/export-summary`<br>予実 CSV 出力: `GET /time-entries/report/export-budget` |
| テンプレート | `frontend/src/main/resources/templates/time-entries/report.html` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.TimeReportController` |
| 認証・権限要件 | ログイン必須。閲覧権限を持つプロジェクトのみ集計対象とし、非公開プロジェクトの直接指定は `403` で拒否する。 |

## 2. 画面構成

1. **多軸集計・期間推移タブ (`tab=summary`)**:
   - クイック期間リンク（今月／先月／直近30日／今年）および「集計CSV出力」ボタン。
   - 絞り込み：プロジェクト、作業者、作業分類、開始日・終了日（未指定時は JST 当月月初〜月末）、集計軸（プロジェクト別／ユーザー別／作業分類別／トラッカー別）、期間粒度（月次／週次／日次）。
   - 集計軸別内訳テーブル（工数・件数・構成比・プログレスバー）および期間推移テーブル。
2. **予実比較タブ (`tab=budget`)**:
   - チケット単位の累計実績工数で算出する旨の注記および「予実CSV出力」ボタン。
   - 絞り込み：プロジェクト、対象バージョン（プロジェクト選択時）、超過チケットのみ表示、クローズ済み（含む／含まない）。
   - 全体サマリー（予定合計・実績合計・未紐付け実績・差異・消化率・超過件数）、プロジェクト別予実テーブル、チケット別予実明細（親子二重計上防止・超過行強調）。

## 3. 連携 API・セッション保持

- `GET /api/time-entries/report/summary`
- `GET /api/time-entries/report/budget`
- 絞り込み条件は `SearchFilterSessionStore.SCREEN_TIME_REPORT` で自動保存・復元され、`?reset=1` で初期化される。
