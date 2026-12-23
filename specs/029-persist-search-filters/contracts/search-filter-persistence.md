# Interface Contracts: 検索条件の保存と作業完了後の自動復元 (`029-persist-search-filters`)

**Date**: 2026-12-23

## 1. Backend REST API Contract

変更なし（既存の REST API 契約をそのまま利用する）。

## 2. Frontend URL / Session Behavior Contract

### 2.1 リセットクエリ契約（対象 9 画面共通）

- `GET <screenPath>?reset=1`
  - セッションから当該画面の保存済み検索条件を削除し、`302 Found` で `<screenPath>`（クエリなし初期状態）へリダイレクトする。

### 2.2 作業完了後・条件未指定アクセス時の復元契約

- `GET <screenPath>`（対象画面の検索パラメータが 1 つもクエリに含まれない場合）
  - セッションに保存済み条件が存在する → 保存済み条件を適用して画面を描画し、フォーム入力値へも反映する（フラッシュメッセージ維持）。
  - セッションに保存済み条件が存在しない → 各画面の既定初期条件で描画する。

### 2.3 明示的条件付きアクセス時の優先・更新契約

- `GET <screenPath>?<filterParam>=...`（例: `/issues?projectId=2`, `/kanban?projectId=2`, `/issues?assignee=user:1`）
  - リンク・フォームで指定された条件を優先して描画し、エラーがなければその条件でセッション保存内容を上書きする。

### 2.4 チケット一覧ページ番号自動補正契約

- `GET /issues`（復元または指定の `page > 0`）
  - 取得結果で `totalElements == 0` または `page >= totalPages` の場合、`correctedPage = Math.max(0, totalPages - 1)` で再取得し、補正後ページ番号で描画・保存する。

### 2.5 エラー時自動クリア契約

- 保存済み条件を復元して API 呼び出しした際に `BackendApiException`（403 / 404 等）が発生した場合、エラーメッセージを画面上部へ表示しつつ、当該画面の保存済み条件をセッションから自動削除する。
