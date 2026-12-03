# Quickstart & Validation Guide: 管理者による他ユーザーのパスワード初期化

**Feature**: `003-admin-password-reset`
**Date**: 2026-12-03

## 1. 前提条件

- Java 21、Maven が利用可能であること
- データモデルおよび API/画面契約は [data-model.md](data-model.md) および [contracts/admin-password-reset-contract.md](contracts/admin-password-reset-contract.md) を参照

## 2. 自動テスト・品質ゲート検証

実装およびテスト追加後、以下をリポジトリルートから実行し、すべて成功（テスト失敗 0 件・Checkstyle 違反 0 件・Spotless クリーン）することを確認する。

```powershell
mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

### 確認すべき自動テスト観点

1. **バックエンド統合テスト** (`backend/src/test/java/.../security/SecurityTest.java`):
   - システム管理者が他の有効ユーザーに対して `POST /api/users/{id}/reset-password` を実行すると `200 OK` で 12 文字以上の `temporaryPassword` が返却されること
   - 初期化直後に旧パスワードでのログインが `401` で拒否され、返却された `temporaryPassword` でログインが `200 OK` となること
   - 他の管理者ユーザー（有効）に対しても初期化できること
   - 非管理者ユーザーによる実行が `403 Forbidden`、未認証による実行が `401 Unauthorized` で拒否されること
   - 管理者自身の ID 指定・非アクティブユーザー指定が `400 Bad Request`、存在しないユーザー ID 指定が `404 Not Found` となること
   - ログ出力（`CapturedOutput`）に生成された `temporaryPassword` 平文が含まれないこと
2. **フロントエンド統合テスト** (`frontend/src/test/java/.../controller/FrontendControllersTest.java`):
   - 管理者ユーザーで `GET /admin/users` を開くとユーザー一覧画面が表示され、一般ユーザーでは権限エラーでリダイレクトされること
   - 管理者による `POST /admin/users/{id}/reset-password` 後に `/admin/users` へリダイレクトされ、Flash 属性経由で一時パスワードが 1 回だけ表示され、再度の `GET /admin/users` では表示されないこと

## 3. 手動確認（任意・Docker 起動時）

1. システム管理者（例: `admin`）でログインし、ヘッダーの「ユーザー管理」から `/admin/users` を開く。
2. 他の有効ユーザーの「パスワード初期化」を実行し、一時パスワードが 1 回だけ表示されることを確認する。
3. ページを再読み込みし、一時パスワードが消えることを確認する。
4. ログアウト後、対象ユーザーが旧パスワードでログインできず、新しい一時パスワードでログインできることを確認する。
