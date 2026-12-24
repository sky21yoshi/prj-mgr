# Interface Contracts: 工数集計・予実レポートの実装 (`032-time-report`)

**Date**: 2026-12-24

## 1. Backend REST API Contracts (`/api/time-entries/report`)

すべてのエンドポイントは Bearer JWT 認証必須（未認証時 `401 Unauthorized`）。非公開プロジェクトを権限外ユーザーが直接指定した場合は `403 Forbidden`、存在しないプロジェクト指定時は `404 Not Found`。

### 1.1 `GET /api/time-entries/report/summary`（多軸集計・期間推移）

- **クエリパラメータ**:
  - `projectId` (`Long`, 任意): 指定プロジェクトのみ
  - `userId` (`Long`, 任意): 指定作業者のみ
  - `activityName` (`String`, 任意): 指定作業分類のみ
  - `from` (`LocalDate`, `yyyy-MM-dd`, 任意): 開始日（未指定時は JST 当月 1 日）
  - `to` (`LocalDate`, `yyyy-MM-dd`, 任意): 終了日（未指定時は JST 当月末日、逆転時は自動入替）
  - `groupBy` (`String`, 任意): `PROJECT`（既定） / `USER` / `ACTIVITY` / `TRACKER`
  - `granularity` (`String`, 任意): `MONTHLY`（既定） / `WEEKLY` / `DAILY`
- **レスポンス**: `200 OK` + `TimeReportSummaryResponse`

### 1.2 `GET /api/time-entries/report/budget`（予実比較レポート）

- **クエリパラメータ**:
  - `projectId` (`Long`, 任意): 指定プロジェクトのみ
  - `versionId` (`Long`, 任意): 指定バージョンのみ（`projectId` 併用可）
  - `overrunOnly` (`boolean`, 任意, 既定 `false`): `true` 時は予定工数超過チケットのみ抽出
  - `includeClosed` (`boolean`, 任意, 既定 `true`): クローズ済みチケットを含むか
- **レスポンス**: `200 OK` + `TimeBudgetReportResponse`（チケット単位の累計実績工数で算出）

---

## 2. Frontend Web Contracts (`/time-entries/report`)

すべてのルートはセッション認証必須。

| HTTP | パス | テンプレート / 応答 | 概要 |
| :---: | :--- | :--- | :--- |
| `GET` | `/time-entries/report` | `time-entries/report.html` | 工数集計・予実レポート画面（`tab=summary` / `tab=budget`、検索条件自動保存・`?reset=1` リセット対応） |
| `GET` | `/time-entries/report/export-summary` | `text/csv; charset=UTF-8`（BOM 付き） | 現在の絞り込み条件による多軸集計・期間推移 CSV ダウンロード |
| `GET` | `/time-entries/report/export-budget` | `text/csv; charset=UTF-8`（BOM 付き） | 現在の絞り込み条件による予実比較 CSV ダウンロード |
