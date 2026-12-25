# Quickstart & Validation Guide: カンバンボードの追加 (`028-kanban-board`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md) | **Contracts**: [kanban-api.md](contracts/kanban-api.md)

## 1. 前提条件

- Java 21 / Maven が利用可能であること
- 追加のデータベースマイグレーション（DDL 実行）は**不要**

## 2. 自動テスト・品質ゲート検証コマンド

### Backend

```powershell
cd backend
mvn clean test checkstyle:check spotless:check
```

- 確認ポイント:
  - `KanbanServiceTest` / `KanbanControllerTest` が全件パスすること
  - ステータス順列構築・カード並び順（期日昇順→優先度順→更新日時降順→ID 昇順）・`includeClosed` 切替・上限 500 件 `truncated`・非公開プロジェクト保護が正しいこと
  - `PATCH /api/kanban/issues/{id}/status` による履歴記録・実績日自動入力・親自動集計・子持ち親 400 拒否・閲覧専用 403 拒否・同一ステータス無変更応答が正しいこと

### Frontend

```powershell
cd frontend
mvn clean test checkstyle:check spotless:check
```

- 確認ポイント:
  - `KanbanControllerTest` が全件パスすること
  - 共通ヘッダー・プロジェクト詳細画面に `/kanban` 導線が含まれること
  - `GET /kanban` のボード描画（列件数・期限超過・子持ち親移動不可表示・クローズ列トグル・絞り込み）および `POST /kanban/issues/{id}/status` の成功／エラー応答が検証されること

## 3. 手動 E2E 検証シナリオ（アプリ起動時）

1. **P1（ボード表示・詳細遷移）**:
   - ヘッダーの「カンバン」から `/kanban` を開き、全ステータス列と各列件数・カード情報・期限超過強調を確認する。
   - カード題名クリックで `/issues/{id}` へ遷移できることを確認する。
2. **P2（ドラッグ＆ドロップ＆ルール連動）**:
   - 通常チケットのカードを「新規」から「進行中」や「完了」へドラッグ＆ドロップし、列件数と再読み込み後の永続化・チケット詳細の変更履歴および開始日／完了日自動入力を確認する。
   - 子チケットを持つ親チケットのカードが移動不可（「自動集計」表示）であることを確認する。
   - 親を持つ子チケットを移動した際、ボードが自動再読み込みされて親チケットのステータス・進捗率も同期されることを確認する。
3. **P3（絞り込み・クローズ列切替・プロジェクト導線）**:
   - 「クローズ済み列を表示」チェックを OFF にして絞り込むと未クローズ列のみ表示されることを確認する。
   - プロジェクト詳細画面の「カンバン」ボタンから `/kanban?projectId={id}` が対象プロジェクト選択済みで開くことを確認する。
