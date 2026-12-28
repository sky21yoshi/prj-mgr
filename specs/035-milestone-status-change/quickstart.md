# Quickstart Validation Guide: マイルストーンのステータス変更機能

**Feature**: `035-milestone-status-change`  
**Date**: 2026-12-28

## 前提条件

- Java 21 / Maven がインストールされていること。
- 関連契約は [contracts/milestone-status-api.md](./contracts/milestone-status-api.md)、データモデルは [data-model.md](./data-model.md) を参照。

## 1. 自動テスト・品質ゲート検証

### Backend 検証

```powershell
Set-Location backend
mvn spotless:check checkstyle:check test spotbugs:check
```

**期待結果**:
- Spotless 違反 0 件、Checkstyle 違反 0 件。
- マイルストーンステータス変更（`PATCH /api/projects/{id}/versions/{vid}/status`）、不正ステータス 400、非権限者 403、他属性不変、および `LOCKED`/`CLOSED` バージョンへの新規チケット割当 400（既存割当維持・解除は 200）を検証する統合テストを含む全テストがパスすること。

### Frontend 検証

```powershell
Set-Location frontend
mvn spotless:check checkstyle:check test spotbugs:check
```

**期待結果**:
- Spotless 違反 0 件、Checkstyle 違反 0 件。
- ロードマップ画面・プロジェクト詳細画面でのステータス変更フォーム描画・権限制御（非権限者非表示）・POST 送信処理、およびチケット起票／編集フォームでの `OPEN` バージョン絞り込み（既存 `LOCKED`/`CLOSED` 割当の維持表示）を検証する MockMvc テストを含む全テストがパスすること。

## 2. 手動エンドツーエンド確認シナリオ

1. **ロードマップ画面からのステータス変更（US2 / FR-003 / FR-009）**:
   - プロジェクト管理者でログインし、対象プロジェクトのロードマップ（`/projects/{id}/roadmap`）を開く。
   - 未完了チケットが残っている「進行中」マイルストーンでステータスを「完了（CLOSED）」へ変更し、「変更」をクリックする。
   - 未完了件数を含む確認ダイアログが表示され、承認後に「完了」へ更新されること。
   - 「完了済みバージョンも表示」をオンにして「完了」バッジ付きで表示されることを確認し、「進行中」へ再オープンできることを確認する。
2. **プロジェクト詳細画面からのステータス変更（US1 / FR-004）**:
   - `/projects/{id}` を開き、バージョン一覧行のステータス選択から「ロック（LOCKED）」→「進行中（OPEN）」へ変更する。
   - 名称・期日・説明が変更前のまま維持されていることを確認する。
3. **権限のないユーザーでの制御確認（US3 / FR-006）**:
   - 閲覧者ロールのユーザーで `/projects/{id}` および `/projects/{id}/roadmap` を開き、ステータス変更フォームが表示されないことを確認する。
4. **ロック／完了マイルストーンへのチケット割当制限（FR-008）**:
   - チケット新規起票（`/issues/new`）の「対象バージョン」選択肢に `LOCKED`/`CLOSED` マイルストーンが表示されないことを確認する。
   - `CLOSED` マイルストーンに既に紐づくチケットの編集画面で、対象バージョンを変えずに進捗率やコメントを更新できること、および対象バージョンを「なし」へ解除できることを確認する。
   - 工数予実レポート（`/time-entries/report?tab=budget`）では引き続き `CLOSED` マイルストーンをフィルタ選択できることを確認する。
