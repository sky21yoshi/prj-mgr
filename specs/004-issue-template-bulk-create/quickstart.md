# Quickstart & Validation Guide: チケットテンプレート登録およびテンプレート一括チケット登録

**Feature**: `004-issue-template-bulk-create`
**Date**: 2026-12-03

## 1. 前提条件

- Java 21、Maven が利用可能であること
- データモデル・契約は [data-model.md](data-model.md) および [contracts/issue-template-contract.md](contracts/issue-template-contract.md) を参照

## 2. 自動テスト・品質ゲート検証

```powershell
mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

### 確認すべき自動テスト観点

1. **バックエンド統合テスト**:
   - グローバルテンプレートおよびプロジェクト専用テンプレートの作成・取得・更新・削除が動作すること
   - 複数明細を持つテンプレートから `POST /api/issue-templates/{id}/bulk-create` で全明細分のチケットが一括作成され、共通条件（`versionId`, `assigneeId`, `assigneeGroupId`, `parentId`）が反映されること
   - 途中明細が制約違反・不存在マスタ等で失敗した場合、トランザクションロールバックにより 1 件も残らないこと
   - 非管理者によるグローバルテンプレート作成、権限外ユーザーによるプロジェクトテンプレート操作・他プロジェクト専用テンプレート使用、`ISSUE_CREATE` 権限なしユーザーによる一括登録が拒否（`403` / `401`）されること
2. **フロントエンド統合テスト**:
   - `/issue-templates`、`/issue-templates/new` の表示およびテンプレート作成 POST が動作すること
   - `/issues/bulk-new` の表示および一括登録 POST 後に作成件数・作成チケット一覧（Flash 属性）が表示されること
   - 一括登録エラー時にエラーメッセージが表示されること

## 3. 既存 Docker DB へのマイグレーション（手動確認時）

```powershell
Get-Content DDL/03_create_issue_templates.sql | docker compose exec -T db psql -U prjmgr -d prjmgr
```
