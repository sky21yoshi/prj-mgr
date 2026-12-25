# Research: カレンダー表示の追加 (`027-calendar-view`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md)

## 1. バックエンド API 設計（専用エンドポイント vs 既存チケット一覧 API 流用）

- **Decision**: 専用の読み取り API `GET /api/calendar`（`CalendarController` + `CalendarService`）を新設し、既存の `IssueService.buildSearchSpecification(...)`・`VersionRepository`・`HolidayRepository`・`AuthorizationService` を再利用する。
- **Rationale**:
  - 既存の `GET /api/issues` はページング前提であり、日付範囲（`startDate` または `dueDate` がカレンダーグリッド期間内に該当するチケット）での一括抽出や、同期間のバージョンマイルストーン・祝日マスタ・JST 当日判定を 1 リクエストで返す責務を持たない。
  - 既存の `GET /api/gantt`（`GanttController` + `GanttService`）と対になる構成にすることで、設計一貫性・保守性・テスト容易性を高められる。
  - `IssueService.buildSearchSpecification` をそのまま合成（`.and(dateRangeOverlapSpec)`）することで、プロジェクト閲覧権限・未クローズ絞り込み・統合担当者（ユーザー／グループ／未割り当て）・バージョン・キーワード検索の挙動がチケット一覧・ガントチャートと 100% 一致する。
- **Alternatives considered**:
  - Frontend から `GET /api/issues` + `GET /api/projects/{id}/versions` + `GET /api/holidays` を複数回呼び出して組み立てる方式 → リクエスト数が増え、プロジェクト横断時のバージョン収集や上限 500 件の制御、日付範囲フィルタが非効率・複雑になるため不採用。

## 2. カレンダー期間算出（月表示・週表示・日曜日始まり）

- **Decision**: バックエンド側で `view`（`month` 既定 / `week`）と基準日パラメータ（月表示: `year`・`month` または `date`、週表示: `date`）を JST（`Asia/Tokyo`）基準で正規化し、表示対象期間（`periodStart`〜`periodEnd`）および日曜始まり・土曜終わりのカレンダーグリッド範囲（`gridStart`〜`gridEnd`）を算出して返却する。
- **Rationale**:
  - 月表示では月初日の直前（または当日）の日曜日を `gridStart`、月末日の直後（または当日）の土曜日を `gridEnd` とすることで、常に 7 列 × 4〜6 行の完全なグリッドを構成できる。はみ出し日付（前月末・翌月初）のイベントも含めて取得することで、カレンダー上の見切れを防げる。
  - 週表示では基準日（未指定時は JST 当日）の直前（または当日）の日曜日を `gridStart`、`gridStart + 6 日` を `gridEnd` とする。
  - 不正な `year`（1900〜2100 範囲外等）・`month`（1〜12 範囲外）・不正形式の `date`・未知の `view` が指定された場合は、エラーで停止せず JST 当月（または今週）へ安全にフォールバックする（Edge Cases 準拠）。
- **Alternatives considered**:
  - フロントエンド JS のみで日付範囲を計算する方式 → ブラウザのローカルタイムゾーン差（非 JST 環境）による当日・期限超過判定のズレを防ぐため、基準日と期間算出はサーバー側（JST `Clock` 注入可能）で一元管理する方式を採用。

## 3. 日付マーカー展開とソート・折りたたみルール

- **Decision**:
  - チケットの「開始予定日（`startDate`）」と「期日（`dueDate`）」のうち、グリッド範囲 `[gridStart, gridEnd]` に含まれる日付に対してマーカーを生成する。
    - `startDate` と `dueDate` が同一日 → 種別 `SINGLE`（「単日」）として 1 件のみ表示。
    - 異なる日付で両方設定 → `startDate` セルに `START`（「開始」）、`dueDate` セルに `DUE`（「期日」）をそれぞれ配置（表示範囲外の片方は描画しない）。
    - 片方のみ設定 → 設定されている日付セルに `START` または `DUE` を配置。
    - 両方未設定 → カレンダーには表示せず（DB 検索条件で除外）。
  - 同一日付セル内の表示順は「マイルストーン（バージョン期日）→ 期日超過チケット → 期日（`DUE`）／単日（`SINGLE`）→ 開始（`START`）」とし、同種内は ID 昇順で決定的に並べる。
  - 月表示では 1 日セルあたり最大 **4 件** を表示し、5 件以上ある場合は 4 件表示＋「他 N 件」ボタンを配置する。クリック時は軽量な Vanilla JS モーダル（外部ライブラリ不要）でその日の全マイルストーン・全チケットを一覧表示し、詳細画面・ロードマップ画面への直接リンクを提供する。週表示では縦方向の空間が広いため全件表示する。
- **Rationale**:
  - 明確化セッション（Q1〜Q3）の合意内容に完全に適合し、既存の Thymeleaf + Vanilla JS + `style.css` の技術スタックだけで軽量・高速・アクセシブルに実現できる。
- **Alternatives considered**:
  - FullCalendar 等の外部 JS ライブラリ導入 → CDN 依存やビルドツール（npm/webpack）追加が必要になり、本プロジェクトの「Spring Boot + Thymeleaf + 素の CSS/JS」方針に反するため不採用。

## 4. データベーススキーマへの影響

- **Decision**: 新規テーブル・カラム追加および DDL/DML 変更は **不要**。
- **Rationale**: 必要なデータはすべて既存の `issues`（`start_date`, `due_date`, `status_id`, `project_id` 等）、`versions`（`due_date`, `project_id`）、`holidays`（`holiday_date`, `name`, `holiday_type`）に揃っており、インデックス・リポジトリメソッドも既存で十分カバーできる。

## 5. マイルストーン（バージョン）の権限フィルタリング

- **Decision**:
  - `projectId` 指定時: `authorizationService.requireProjectView(project, userId)` で検証済みの対象プロジェクトから `dueDate BETWEEN gridStart AND gridEnd` のバージョンを取得（`versionId` 指定時はさらに該当 ID のみに絞る）。
  - `projectId` 未指定時: ログインユーザーが閲覧可能な全プロジェクト（公開プロジェクト・システム管理者なら全件・メンバー所属プロジェクト）を対象に `dueDate BETWEEN gridStart AND gridEnd` のバージョンを取得する。
- **Rationale**: 閲覧権限のない非公開プロジェクトのバージョンが一切漏洩せず、かつチケットが 0 件の月であっても閲覧可能プロジェクトのマイルストーン期日をカレンダーで確認できる。
