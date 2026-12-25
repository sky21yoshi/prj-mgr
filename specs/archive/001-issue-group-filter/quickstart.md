# Quickstart & Validation Guide: チケット一覧画面の担当グループ絞り込みフィルター

**Feature**: `001-issue-group-filter`
**Date**: 2026-12-03

## 1. 前提条件

- Java 21、Maven が利用可能であること
- 設計詳細および契約は [data-model.md](data-model.md) および [contracts/issue-group-filter-contract.md](contracts/issue-group-filter-contract.md) を参照

## 2. 自動テスト・品質ゲート検証

実装およびテスト追加後、以下をリポジトリルートから実行し、すべて成功（失敗 0 件・Checkstyle 違反 0 件・Spotless クリーン）することを確認する。

```powershell
mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

### 確認すべき自動テスト観点

1. **バックエンド統合テスト** (`backend/src/test/java/.../BackendApiIntegrationTest.java`):
   - `GET /api/issues?assigneeGroupId={id}` で指定グループ担当チケットのみ返ること
   - `GET /api/issues?unassignedGroup=true` で担当グループ未設定チケットのみ返ること
   - 他条件（例: `statusId`）との複合検索および非管理者ユーザーのアクセス権制限が機能すること
2. **フロントエンド統合テスト** (`frontend/src/test/java/.../FrontendControllersTest.java`):
   - `GET /issues` でモデル属性 `groups` が設定され、担当グループ選択肢（「すべて」「未設定」・各グループ）が描画されること
   - `GET /issues?assigneeGroupId=2` で `BackendApiClient.searchIssues` へ `assigneeGroupId=2L, unassignedGroup=false` が渡され、モデルに `assigneeGroupId="2"` が保持されること
   - `GET /issues?assigneeGroupId=unassigned` で `BackendApiClient.searchIssues` へ `assigneeGroupId=null, unassignedGroup=true` が渡され、モデルに `assigneeGroupId="unassigned"` が保持されること
   - `GET /issues?assigneeGroupId=invalid` のような不正値でも 400/500 エラーにならず安全に表示されること

## 3. 手動エンドツーエンド確認（任意・Docker 起動時）

1. Docker Compose 環境を起動し、ログインする。
2. チケット一覧画面（`/issues`）を開き、検索フォームに「担当グループ」ドロップダウン（「すべて」「未設定」および登録済みグループ）が表示されることを確認する。
3. 特定グループを選択して「絞り込み」を押下し、該当グループのチケットのみ表示されること・選択値が保持されることを確認する。
4. 「未設定」を選択して「絞り込み」を押下し、担当グループ未設定チケットのみ表示されることを確認する。
5. 他条件との組み合わせ、ページ移動（「次へ」「前へ」）、および「リセット」ボタンの動作を確認する。
