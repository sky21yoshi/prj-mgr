# Research & Technical Decisions: 工数集計・予実レポートの実装

**Date**: 2026-12-24
**Feature**: [spec.md](spec.md)

## 1. 新規テーブル不要の動的集計アプローチ

- **Decision**: 新規 DB テーブルを追加せず、既存の `time_entries`・`issues`・`projects`・`users`・`trackers`・`versions` から `TimeReportService` で動的集計する。
- **Rationale**: 既存データとリアルタイムに完全整合し、同期バッチやマイグレーションのリスクがない。閲覧可能プロジェクト ID 集合を事前解決してから取得することで、非公開プロジェクトの隔離と N+1 回避を同時に実現できる。
- **Alternatives considered**: 集計マテリアライズドテーブルの新設（更新トリガー・整合性保守コストが過大なため却下）。

## 2. 親子チケット予定工数の二重計上防止アルゴリズム

- **Decision**: 対象プロジェクト群のチケット一覧を取得した際、各チケットの `parent.id` から「子チケットを持つ親チケット ID 集合（`parentIdsWithChildren`）」を算出し、プロジェクト／全体サマリーの予定工数合計では `parentIdsWithChildren` に含まれないリーフチケットの `estimatedHours` のみを加算する。チケット明細一覧では親チケットにも `hasChildren = true` フラグを付与して「（子から自動集計）」の注記付きで表示し、合計との整合を明示する。
- **Rationale**: `prj-mgr` では子チケットの予定工数が親チケットへ自動ロールアップされるため、単純合算すると 2 倍以上に膨らむ。親 ID 集合の除外により 3 階層以上の親子構造でも 100% 二重計上を防止できる。
- **Alternatives considered**: 全チケット単純合算（二重計上バグとなるため却下）。

## 3. 期間粒度（月次・週次・日次）のグルーピング規約

- **Decision**: `TimeEntry.spentOn`（`LocalDate`）を基準に、`MONTHLY` は `yyyy-MM`、`WEEKLY` は ISO 週の月曜開始 `yyyy-MM-dd〜`（`TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)`）、`DAILY` は `yyyy-MM-dd` でグルーピングして昇順ソートする。
- **Rationale**: `spentOn` はタイムゾーン非依存の作業日であるため、JST/UTC の日付ズレが起きず、期間境界が明確。

## 4. UTF-8 BOM 付き CSV と数式インジェクション対策

- **Decision**: Frontend に `TimeReportCsvExporter` を設け、先頭に UTF-8 BOM（`0xEF, 0xBB, 0xBF`）を付与し、RFC 4180 準拠のダブルクォートエスケープに加えて先頭文字が `=`, `+`, `-`, `@`, `\t`, `\r` のセル値（純粋な負の数値セルを除く）には先頭にシングルクォート `'` を付与して Excel 数式実行を防止する。
- **Rationale**: 既存のチケット CSV エクスポート（`IssueCsvCodec`）と一貫した安全基準を満たしつつ、数値列（差異 `-2.50` 等）の正常表示も維持できる。
