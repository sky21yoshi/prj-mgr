# Quickstart & Validation Guide: ガントチャート機能拡張

**Feature**: `021-gantt-chart-enhancements`  
**Date**: 2026-12-21  
**References**: [spec.md](spec.md) | [data-model.md](data-model.md) | [contracts/holiday-gantt-api.md](contracts/holiday-gantt-api.md) | [contracts/gantt-enhancements-ui.md](contracts/gantt-enhancements-ui.md)

---

## 1. 既存環境へのマイグレーション適用（PostgreSQL 18）

既存 DB コンテナを使用している場合は、冪等マイグレーション SQL を適用する（新規構築時は `DDL/01_create_tables.sql` および `DML/01_initial_data.sql` に含まれる）。

```powershell
Get-Content DDL/07_create_holidays.sql | docker compose exec -T db psql -U prjmgr -d prjmgr
```

---

## 2. 自動テスト・品質ゲート実行手順

### Backend

```powershell
Set-Location backend
mvn test checkstyle:check spotless:check
```

### Frontend

```powershell
Set-Location frontend
mvn test checkstyle:check spotless:check
```

---

## 3. エンドツーエンド検証シナリオ

### シナリオ 1: 祝日・休日管理とガントチャート表現（P1 / SC-001, SC-002）

1. システム管理者でログインし、ヘッダーメニューの「祝日管理」（`/admin/holidays`）を開く。
2. 初期データ（2026〜2028 年の日本の国民の祝日）が一覧表示されることを確認し、任意の会社休日（例：`2026-12-29`「年末休業」・区分 `COMPANY`）を新規登録する。
3. 同一日付の重複登録がエラーで拒否されること、および編集・削除が正常に動作することを確認する。
4. 一般ユーザーでログインし、`/admin/holidays` へのアクセスが拒否されること、および `POST /api/holidays` が `403 Forbidden` となることを確認する。
5. ガントチャート画面（`/gantt`）の日単位表示を開き、登録した祝日・休日列が背景色強調され、ヘッダーから名称を確認できることを確認する。

### シナリオ 2: ガントチャート・チケット一覧の表示件数選択（P1 / SC-003）

1. `/gantt` で表示件数を `20` / `50` / `100`（既定） / `200` / `500` に切り替え、表示行数・件数サマリー・超過警告が選択値と一致することを確認する。
2. 絞り込み条件変更時に選択件数が維持され、「リセット」で既定値 `100` 件に戻ることを確認する。
3. `/issues` で表示件数を `20`（既定） / `50` / `100` / `200` / `500` に切り替え、ページ送り（「前へ／次へ」）でも選択件数が維持され、「リセット」で既定値 `20` 件に戻ることを確認する。

### シナリオ 3: イナズマ線オプションと基準日変更（P2 / SC-004, SC-005）

1. `/gantt` で初期状態がイナズマ線 OFF（基準日入力欄が無効）であることを確認する。
2. 「イナズマ線を表示」を ON にし、基準日（初期値：JST 当日）を起点として遅れ（左折れ）・前倒し（右折れ）・完了済み／着手予定前／日程未設定（基準線上通過）が正しく描画されることを確認する。
3. 基準日を別の日付へ変更し、折れ線が即座に再描画されることを確認する。
4. 粒度切替（日／週／月）、期間移動、親チケット折りたたみ／展開、実績バー ON/OFF（行高さ変化）のすべてでイナズマ線が各行中央にずれなく追従することを確認する。
