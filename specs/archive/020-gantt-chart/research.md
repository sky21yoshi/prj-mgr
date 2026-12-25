# Technical Research: ガントチャート描画機能

**Feature**: `020-gantt-chart`  
**Date**: 2026-12-21  
**Spec**: [spec.md](spec.md)

## 1. バックエンド API 設計方針（専用エンドポイント vs 既存 `/api/issues` 拡張）

- **Decision**: 新規の専用 REST API エンドポイント `GET /api/gantt`（`GanttController` + `GanttService`）を追加し、既存の認可・動的検索条件ロジックを再利用してガントチャート描画に必要なデータ一式（階層・開始予定日順チケット、対象マイルストーン、JST 当日、初期表示期間、上限超過情報）を 1 回のリクエストで返却する。
- **Rationale**:
  - 既存の `GET /api/issues` は 1 ページ 20 件のページネーションかつ「更新日時降順」前提で設計されており、ガントチャート固有の「最大 500 件一括取得」「開始予定日昇順の階層並べ替え」「マイルストーン（バージョン）同時返却」「初期表示期間（`rangeStart`〜`rangeEnd`）および `today` 算出」を既存エンドポイントへ混在させると契約が肥大化する。
  - 専用エンドポイントに分離することで、既存チケット一覧画面および外部 API 互換性を一切損なわず、フロントエンドとの HTTP 往復も 1 回に抑えられる（SC-002 の 2 秒以内応答に有利）。
  - 認可チェック（`AuthorizationService`）およびチケット検索の共通述語ロジックは共有・再利用できるため、Constitution 原則 V（最小変更・既存資産の再利用）にも合致する。
- **Alternatives considered**:
  - `GET /api/issues?size=500&hierarchical=true&sortMode=gantt` のように既存 API を拡張し、バージョン一覧は別途プロジェクトごとに API 呼び出しする案：複数プロジェクト横断時にバージョン取得の N+1 リクエストが発生し、初期期間や上限超過フラグの算出責任もフロントエンドに分散するため不採用。

## 2. フロントエンド描画方式（外部ライブラリ不使用の Vanilla JS + HTML/CSS）

- **Decision**: 外部 CDN や npm バンドラを導入せず、既存のフロントエンド方針（Spring Boot + Thymeleaf + Vanilla JS）に従い、専用のクライアントスクリプト（`static/js/gantt-chart.js`）とスタイルシート（`static/css/gantt.css`）でガントチャートを描画する。
- **Rationale**:
  - `prj-mgr` は Maven のみのビルド構成であり、オフライン環境やクローズドな Docker 環境でも追加の Node.js ビルドや外部 CDN 接続なしで動作することが前提となっている。
  - 既存の `issue-list-selection.js` や `markdown-preview.js` と同じ Vanilla JS パターンを踏襲することで保守性を維持し、セキュリティ上の外部依存リスクも排除できる。
  - Thymeleaf で取得した `GanttResponseDto` を HTML 内の `<script id="gantt-data" type="application/json">` として埋め込み、クライアント側で描画・スケール切替（日／週／月）・期間移動・折りたたみ・実績バー ON/OFF・ツールチップを完結させることで、操作ごとのサーバー再取得を不要にし、滑らかかつ高速な操作感を実現できる。
- **Alternatives considered**:
  - Frappe Gantt / dhtmlxGantt 等のサードパーティ JS ライブラリを CDN または静的同梱する案：親子階層の折りたたみ・2 段予実バー・単日マーカー・マイルストーン同時表示といった本仕様固有の要件に対してカスタマイズ負荷が高く、ライセンス管理やオフライン運用面のコストも増えるため不採用。
  - Thymeleaf 側で全日付セルをサーバーサイド HTML レンダリングする案：日単位で数か月〜1 年分のセルを生成すると HTML サイズが肥大化し、粒度切替や期間移動のたびにサーバー再リクエストが必要になるため不採用。

## 3. 左右ペインの行高さ・縦スクロール同期アーキテクチャ

- **Decision**: ガントチャート全体を 1 つのスクロールコンテナ（横・縦スクロール対応）内に配置し、ヘッダー行は `position: sticky; top: 0`、各チケット行の左ペインセルは `position: sticky; left: 0`（左上角のヘッダーは `top: 0; left: 0` かつ最前面 `z-index`）で構成する「単一コンテナ＋Sticky 左ペイン方式」を採用する。
- **Rationale**:
  - 左右ペインを別々の DOM コンテナに分けて JavaScript の `scroll` イベントで `scrollTop` を同期させる方式は、ブラウザの慣性スクロールやズーム倍率変更・フォントサイズ差異によって数 px の行ずれやスクロール遅延が発生しやすい。
  - 1 つの行要素（`.gantt-row`）の中に左ペインセル（sticky）と右ペインのタイムラインセルを同居させることで、**物理的に同一行としてレイアウトされるため、縦スクロール同期ズレおよび行高さズレが構造上 0 件（SC-004）**となる。
  - 実績バー ON/OFF 切替時も、コンテナへのクラス切替（例：`.gantt-compact`）で共通の CSS 変数（`--gantt-row-height: 46px` / `32px`）を切り替えるだけで左右が完全に同期して伸縮する。
- **Alternatives considered**:
  - 左右 2 つの独立 `div` コンテナを配置し JS で `scrollTop` を相互同期する案：スクロールイベントのラグやボーダー 1px の累積誤差で行ずれが起きるリスクがあるため不採用。

## 4. 階層ソート・500 件上限・権限境界の扱い

- **Decision**:
  - 同一階層内のソートは `startDate` 昇順（null は末尾）→ `dueDate` 昇順（null は末尾）→ `id` 昇順とし、既存の `IssueService.buildHierarchicalIssueResponses` と同様に反復 DFS で親直下に子・孫を再帰配置する（循環参照・親除外時のトップレベル昇格も安全に処理）。
  - 上限 500 件の適用は階層展開後の表示リストに対して行い、`totalCount`（上限適用前の総件数）と `truncated`（`totalCount > 500`）を返却する。
  - `projectId` が明示指定された場合は `AuthorizationService.requireProjectView` により閲覧権限を検証し、非公開プロジェクトへの直接アクセスを確実に拒否（403）する。`projectId` 未指定時は既存の権限述語（システム管理者は全件、一般ユーザーは公開プロジェクトまたは所属プロジェクトのみ）でチケットおよびバージョンを厳密に絞り込む。
- **Rationale**:
  - 階層展開前に 500 件で切ると、親チケットの配下にあるはずの子チケットが途中で分断される可能性があるが、階層展開後に先頭 500 件を切り出すことで、表示される範囲の親子階層構造の一貫性を保てる。
  - `projectId` 指定時の明示的権限チェックにより、非公開プロジェクトの存在推測や情報漏洩（SC-005）を防止できる。
- **Alternatives considered**:
  - SQL の `LIMIT 500` で先に切り出してからメモリ上で階層構築する案：親チケットが 501 件目以降に落ちた場合に子チケットが誤ってルート昇格する不整合が生じるため不採用。

## 5. JST 当日基準と初期表示期間・粒度シフト計算

- **Decision**:
  - バックエンドの `GanttService` に `Clock` を注入可能とし（デフォルトは `ZoneId.of("Asia/Tokyo")`）、`today`（JST 当日）を算出してレスポンスに含める。
  - 遅延判定（`delayed`）はバックエンド側で `!closed && dueDate != null && dueDate.isBefore(today)` として一貫算出する。
  - 初期表示期間（`rangeStart` / `rangeEnd`）は、描画対象 500 件内の `startDate`, `dueDate`, `actualStartDate`, `actualEndDate`（実績開始日あり・完了日なし・未クローズの場合は `today` も含む）および表示対象マイルストーンの `dueDate` の最小値〜最大値を求め、最小値から 7 日前・最大値から 14 日後を余白として付与する。日付が 1 件も存在しない場合は `today.minusMonths(1)` 〜 `today.plusMonths(1)` とする。
  - クライアント側の粒度別 1 日あたりの基準幅と「前の期間」「次の期間」シフト幅は以下とする：
    - **日（`day`）**: 1 日 = `32px`、前後シフト = `1 か月`
    - **週（`week`）**: 1 日 = `14px`（1 週 = `98px`）、前後シフト = `3 か月`
    - **月（`month`）**: 1 日 = `5px`（1 か月 ≈ `150px`）、前後シフト = `6 か月`
- **Rationale**:
  - `today` をバックエンドから JST で供給することで、利用者の PC タイムゾーン設定に依存せず、サーバー側の実績日付自動入力（018）と完全に一致した当日ライン・遅延判定を保証できる。
  - `Clock` 注入により単体テストで任意の日付を固定した決定論的テストが可能になる。
- **Alternatives considered**:
  - クライアント側の `new Date()` で今日を判定する案：端末のタイムゾーンや時計ずれによりサーバー側の遅延判定や実績日付と食い違う可能性があるため不採用。

## 6. データベース・スキーマ影響

- **Decision**: データベーススキーマおよび DDL の変更は不要（新規テーブル・カラム追加なし）。
- **Rationale**: 既存の `issues`（`start_date`, `due_date`, `actual_start_date`, `actual_end_date`, `done_ratio`, `parent_id`, `status_id`, `version_id`, `assignee_id`, `assignee_group_id`）、`versions`（`due_date`, `name`, `status`）、`projects`、`issue_statuses`（`is_closed`）のカラムと既存インデックスで全要件を満たせる。
