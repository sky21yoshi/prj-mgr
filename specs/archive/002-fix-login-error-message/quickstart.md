# Quickstart & Validation Guide: 認証失敗時エラーメッセージの文言修正

**Feature**: `002-fix-login-error-message`
**Date**: 2026-12-03

## 1. 前提条件

- Java 21、Maven が利用可能であること
- インターフェース契約は [contracts/auth-error-message-contract.md](contracts/auth-error-message-contract.md) を参照

## 2. 自動テスト・品質ゲート検証

変更後、以下をリポジトリルートから実行し、すべて成功（テスト失敗 0 件・Checkstyle 違反 0 件・Spotless クリーン）することを確認する。

```powershell
mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

### 確認すべき自動テスト観点

1. **バックエンド統合テスト** (`backend/src/test/java/.../security/SecurityTest.java`):
   - 登録済みユーザーに対して誤ったパスワードで `POST /api/auth/login` を呼び出した場合、HTTP `401` と `$.message == "ユーザー名またはパスワードが違います。"` が返却されること
   - 存在しないユーザー名で `POST /api/auth/login` を呼び出した場合も、同一の HTTP `401` と `$.message == "ユーザー名またはパスワードが違います。"` が返却されること
   - 正しい認証情報でのログインは従来どおり HTTP `200` で JWT を返却すること
2. **フロントエンド統合テスト** (`frontend/src/test/java/.../controller/FrontendControllersTest.java` 等):
   - バックエンドから 401（`"ユーザー名またはパスワードが違います。"`）が返却された際、`POST /login` が `auth/login` を表示し、`errorMessage` に `"ユーザー名またはパスワードが違います。"` が設定されること

## 3. 手動確認（任意・Docker 起動時）

1. ログイン画面（`/login`）で誤ったパスワードまたは存在しないユーザー名を入力してログインを実行する。
2. 画面上部に「ユーザー名またはパスワードが違います。」が表示され、未ログインのままであることを確認する。
