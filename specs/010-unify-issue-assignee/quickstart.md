# Quickstart Validation Guide: チケット・チケットテンプレートの担当者欄と担当グループ欄の統合

**Feature**: `010-unify-issue-assignee` | **Date**: 2026-12-10

## 1. 自動テストおよび品質ゲート検証コマンド

### Backend

```powershell
mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check
```

**期待結果**:

- 既存テストに加え、排他バリデーション（単発作成／更新・一括編集・テンプレート一括起票・CSV インポート）、一括編集および CSV 部分更新での自動排他切替＋履歴記録、および `GET /api/issues?unassigned=true` 検索の統合テストが全 PASS。
- Checkstyle 0 違反、Spotless clean。

### Frontend

```powershell
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

**期待結果**:

- 既存テスト（パラメータ更新含む）に加え、起票・編集・一括編集・テンプレート一括起票（共通／個別）・一覧フィルタにおける統合「担当者」セレクト（`user:<id>` / `group:<id>` / `unassigned` / `__CLEAR__`）の MockMvc テストが全 PASS。
- Checkstyle 0 違反、Spotless clean。

## 2. 既存 DB マイグレーション確認（PostgreSQL 稼働環境）

```powershell
# 既存コンテナ DB に対して冪等に実行可能であること
Get-Content DDL/04_enforce_exclusive_issue_assignee.sql | docker compose exec -T db psql -U prjmgr -d prjmgr
```

## 3. エンドツーエンド手動確認シナリオ

1. **チケット起票・編集・詳細（US1）**:
   - `/issues/new` で「担当者」欄が 1 つ（「未割り当て」「ユーザー」「グループ」）になっていることを確認し、ユーザーを選択して起票する。
   - `/issues/{id}/edit` でグループへ切り替えて更新し、詳細画面でグループのみ表示され変更履歴にユーザー解除＋グループ設定の差分が記録されることを確認する。
2. **テンプレート一括起票（US2）**:
   - `/issues/bulk-new` で共通担当者にグループを指定し、明細 1 は「共通設定に従う」、明細 2 は「特定ユーザー」、明細 3 は「未割り当て」を指定して一括起票し、3 件の担当が期待どおり排他設定されることを確認する。
3. **一括編集・一覧フィルタ・CSV（US3）**:
   - `/issues/bulk-edit` で統合「担当者」からグループまたはクリアを指定して更新できることを確認する。
   - `/issues` の「担当者」フィルタで「未割り当て」「特定ユーザー」「特定グループ」それぞれで正しく絞り込めることを確認する。
   - `/issues/import` で `担当者` と `担当グループ` 両方入力された行がエラー（全行ロールバック）になり、部分更新 CSV で片方のみ指定した場合は自動排他切替されることを確認する。

契約・データモデルの詳細は [contracts/unify-issue-assignee-api.md](contracts/unify-issue-assignee-api.md) および [data-model.md](data-model.md) を参照。
