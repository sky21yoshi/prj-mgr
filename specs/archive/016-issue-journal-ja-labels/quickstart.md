# Quickstart & Validation Guide: チケット更新履歴の日本語ラベル表示

**Feature**: `016-issue-journal-ja-labels`  
**Date**: 2026-12-16

## 前提条件

- Java 21 / Maven が利用可能であること。
- `specs/016-issue-journal-ja-labels/data-model.md` および `contracts/issue-journal-labels-api.md` に沿った変更が適用済みであること。

## 1. 自動テスト・静的解析の実行

```powershell
# Backend（単体・統合テスト + Checkstyle + Spotless）
mvn -f backend/pom.xml clean spotless:apply test checkstyle:check spotless:check

# Frontend（MockMvc コントローラテスト + Checkstyle + Spotless）
mvn -f frontend/pom.xml clean spotless:apply test checkstyle:check spotless:check
```

### 期待結果

- Backend / Frontend ともに全テスト PASS、Checkstyle 0 違反、Spotless clean。
- 以下の新規検証ケースがすべて成功すること：
  1. **Backend**: 単体編集で全 13 項目（トラッカー・ステータス・優先度・題名・説明・担当者・担当グループ・対象バージョン・親チケット・開始日・期日・予定工数・進捗率）を変更した際、すべての差分が記録され、`GET /api/issues/{id}/journals` の `displayDetails` に日本語項目名・名称・単位・「未設定」・「説明を更新しました」・担当者 1 行統合が返ること。
  2. **Backend**: 変更なし＆コメント空の単体更新では不要な履歴が作成されないこと。
  3. **Backend**: 削除済み参照先・閲覧権限のない非公開プロジェクトの親チケット・未知キーを含む過去履歴でもエラーにならず、`#ID` や元の値へ安全にフォールバックし非公開親の題名が露出しないこと。
  4. **Backend**: 親チケット自動反映履歴（`IssueRollupService`）も日本語ラベル・名称・単位付きで返ること。
  5. **Frontend**: `GET /issues/{id}` で `displayDetails` の日本語ラベルがそのまま描画され、英語キー名や生 `null` が出ないこと。

## 2. 手動確認シナリオ（任意・Docker 起動時）

1. チケット詳細画面から編集を開き、ステータス・優先度・担当者（グループ⇔ユーザー）・開始日・期日・予定工数・進捗率・説明を変更して保存する。
2. 詳細画面下部の「履歴・コメント」欄に、日本語項目名・名称・単位・担当者 1 行統合・「説明を更新しました」が表示されることを確認する。
3. 既存の過去履歴を持つチケットを開き、過去履歴も日本語ラベルで表示されることを確認する。
