# Quickstart & Validation Guide: 親チケット・バージョン・関連チケットのプロジェクト認可チェック強化

**Feature**: `017-issue-cross-project-authz`  
**Date**: 2026-12-16

## 前提条件

- Java 21 / Maven が利用可能であること。
- `specs/017-issue-cross-project-authz/data-model.md` および `contracts/cross-project-authz-api.md` に沿った変更が適用済みであること。

## 1. 自動テスト・静的解析の実行

```powershell
# Backend（単体・統合・セキュリティテスト + Checkstyle + Spotless）
mvn -f backend/pom.xml clean spotless:apply test checkstyle:check spotless:check

# Frontend（回帰確認 + Checkstyle + Spotless）
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

### 期待結果

- Backend / Frontend ともに全テスト PASS、Checkstyle 0 違反、Spotless clean。
- 以下の新規セキュリティ検証ケースがすべて成功すること：
  1. 権限のない非公開プロジェクトのチケット ID を `parentId` に指定した単体作成・単体更新・テンプレート一括起票・CSV インポートがすべて `403 Forbidden` で拒否され、非公開親チケットのステータス・予定工数・進捗率・履歴が一切変わらないこと（エラー本文に非公開親の題名を含まないこと）。
  2. 権限のある親プロジェクト（同一プロジェクトまたはメンバー参加済み別プロジェクト）への `parentId` 指定、および既に紐付いている親を維持したままの子チケット更新は正常に成功すること。
  3. 単体作成・単体更新（プロジェクト移動含む）で別プロジェクトの `versionId` を指定した場合に `400 Bad Request` で拒否されること（システム管理者含む）。
  4. 関連チケット追加で閲覧権限のない非公開プロジェクトのチケット ID を指定した場合に `403 Forbidden` で拒否され、閲覧権限のあるチケットへの関連付けは成功すること。
