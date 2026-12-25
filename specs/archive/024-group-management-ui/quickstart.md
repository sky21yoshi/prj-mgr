# Quickstart Validation Guide: グループ管理画面（Frontend）

**Feature**: `024-group-management-ui`  
**Date**: 2026-12-22

---

## 1. 自動テスト・品質ゲート実行

```powershell
# Backend（単体・MockMvc 統合テスト + Checkstyle + Spotless）
Set-Location backend
mvn spotless:apply test checkstyle:check spotless:check

# Frontend（Controller テスト + Checkstyle + Spotless）
Set-Location ..\frontend
mvn spotless:apply test checkstyle:check spotless:check
```

- 期待結果：両モジュールともに `BUILD SUCCESS`、テスト失敗 0 件、Checkstyle 違反 0 件、Spotless 差分 0 件。

---

## 2. 検証シナリオ（契約・データモデル準拠）

詳細は [contracts/group-api.md](contracts/group-api.md)・[contracts/group-ui.md](contracts/group-ui.md)・[data-model.md](data-model.md) を参照。

1. **権限制御・一覧・新規作成（US1）**:
   - 一般ユーザーではヘッダーに「グループ管理」が表示されず、`/admin/groups` 直接アクセスでエラー付き `/` リダイレクト、API 変更系が `403` となることを確認する。
   - 管理者で `/admin/groups` を開き、新規グループを作成して名称昇順一覧へ反映されること、同名重複が `409` エラーとなることを確認する。
2. **メンバー追加・削除（US2）**:
   - メンバー追加ドロップダウンに「有効かつ未所属のユーザー」のみが表示されることを確認する。
   - メンバー追加後に所属一覧とメンバー数が増え、追加済みユーザーが候補から消えること、および「除外」でメンバー一覧から削除されることを確認する。
3. **グループ編集・削除・チケット参照解除（US3）**:
   - グループ名・説明を更新して反映されること（自身の名称維持更新可、他グループ名重複は `409`）を確認する。
   - チケットの担当グループに割り当てられたグループを削除した際、エラーにならずグループが削除され、該当チケットの担当グループが未割り当て（`null`）になることを確認する。
