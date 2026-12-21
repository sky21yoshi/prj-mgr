# Technical Research: ガントチャート機能拡張（祝日・休日表示、表示件数選択、イナズマ線）

**Feature**: `021-gantt-chart-enhancements`  
**Date**: 2026-12-21  
**Spec**: [spec.md](spec.md)

## 1. 祝日・休日マスタの永続化とマイグレーション方針

- **Decision**: 新規テーブル `holidays`（`id`, `holiday_date` UNIQUE, `name`, `holiday_type`, `created_at`, `updated_at`）を `DDL/01_create_tables.sql` へ追加するとともに、既存データベース向けの冪等マイグレーション `DDL/07_create_holidays.sql` を作成し、2026〜2028 年（3 年分）の日本の国民の祝日（振替休日・国民の休日を含む）を `INSERT ... ON CONFLICT (holiday_date) DO NOTHING` で投入する。また新規構築用 `DML/01_initial_data.sql` にも同一の初期データを冪等に追加する。
- **Rationale**:
  - Constitution 原則 IV（新規構築用 `DDL/01_create_tables.sql` と既存環境向け冪等マイグレーションの両立）に完全準拠する。
  - 祝日区分（`NATIONAL` / `COMPANY` / `OTHER`）を持たせることで、国民の祝日と会社独自休業日を分かりやすく管理できる。
  - `holiday_date` に `UNIQUE` 制約を設けることで同一日付の重複登録を DB レベル・サービス層双方で防ぎ（409 Conflict）、日付昇順検索もインデックスで高速化できる。
- **Alternatives considered**:
  - アプリケーションコード内の固定配列のみで祝日を保持する案：仕様で「祝日テーブルを追加」「システム管理者による登録・編集・削除」が求められているため不採用。

## 2. ガントチャートへの祝日データ供給方式

- **Decision**: `GET /api/gantt` のレスポンス（`GanttResponse`）に `holidays` 配列（登録済みの祝日・休日一覧、日付昇順）を含めて一括返却する。
- **Rationale**:
  - 3 年分の日本の祝日は約 50 件（10 年分でも 180 件程度）と極めて軽量であるため、登録済み祝日を 1 回の `GET /api/gantt` でまとめて返すことで、クライアント側で「前の期間」「次の期間」により年を跨いで移動しても追加 Ajax リクエストなしで即座に祝日背景・祝日名を描画できる。
  - 既存の単一リクエスト完結型アーキテクチャ（`020-gantt-chart`）を維持できる。
- **Alternatives considered**:
  - 期間移動のたびに `GET /api/holidays?from=...&to=...` を非同期フェッチする案：クライアント状態管理とエラー処理が複雑化し、期間移動時のちらつきが発生するため不採用。

## 3. 一覧表示件数選択の設計（ガントチャート＋チケット一覧）

- **Decision**:
  - 共通の許容選択肢として `20, 50, 100, 200, 500` を採用し、既定値はガントチャート画面 `100` 件、チケット一覧画面 `20` 件（既存互換）とする。
  - バックエンド `GET /api/gantt` に任意の `limit` クエリパラメータを追加（未指定時は `100`、範囲外は `1`〜`500` に安全補正し、`GanttResponse.maxItems` に適用上限値を返却）。
  - バックエンド `GET /api/issues` は既存の Spring Data `Pageable` の `size` パラメータをそのまま活用し、フロントエンド `IssueController.list()` で `size` を許容選択肢へ検証・補正して `apiClient.searchIssues(..., size)` へ渡す。
- **Rationale**:
  - 既存の `GET /api/issues` のコントローラ・サービス契約を変更せずにチケット一覧の表示件数切替を実現でき、最小変更原則（Constitution 原則 V）に合致する。
  - 許容リスト外の不正値（負数、0、10000、非数値等）をフロントエンド・バックエンド双方で安全に既定値または上限へ補正することで、大量取得による負荷・DoS リスクを防ぐ。
- **Alternatives considered**:
  - ユーザーの表示件数設定をセッションや DB に永続化する案：仕様上はフォームパラメータおよびページングリンク引き継ぎで完結するため不要（将来拡張）。

## 4. イナズマ線（進捗線）の描画方式

- **Decision**: ガントチャート本体（`.gantt-body`）のタイムライン領域上に、単一 `<svg class="gantt-progress-line-svg">` オーバーレイ（`position: absolute; top: 0; left: var(--gantt-left-width); pointer-events: none; z-index: 4;`）を配置し、`<polyline>`（折れ線）と各行の屈曲点 `<circle>`、および基準日補助線を描画する。
- **Rationale**:
  - 既存の単一スクロールコンテナ＋Sticky 左ペイン構造（`020-gantt-chart`）の内側に SVG を配置するため、横・縦スクロールにブラウザネイティブで追従し、JS スクロール同期不要でずれが 0 件となる（SC-004）。
  - 表示中の行のみを反復描画する際に行インデックス `rowIdx` を数え、中心 Y 座標を `(rowIdx + 0.5) * rowHeight` として算出するため、親チケットの折りたたみ／展開や実績バー ON/OFF（行高さ 46px ↔ 34px）にも常に 1px の狂いなく追従する。
  - 基準日入力欄（`<input type="date">`）の変更・粒度切替・期間移動のすべてで既存の `render()` を再実行するだけで即座に再描画される。
- **Alternatives considered**:
  - HTML `<canvas>` で描画する案：高 DPI（Retina）対応や極端に横幅が広いタイムラインでの最大キャンバスサイズ制限（一部ブラウザで 16384px/32767px 上限）に引っかかる恐れがあるため、ベクター描画で上限問題が起きにくい SVG を採用。
