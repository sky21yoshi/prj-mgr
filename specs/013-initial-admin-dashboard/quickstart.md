# Quickstart Validation Guide: ダッシュボード画面の改善

**Feature**: `013-initial-admin-dashboard` | **Date**: 2026-12-11

## 前提条件

- Java 21 / Maven 3.9+ が利用可能であること
- 設計仕様・契約:
  - 仕様書: [spec.md](spec.md)
  - データモデル: [data-model.md](data-model.md)
  - API / UI 契約: [contracts/bootstrap-health-api.md](contracts/bootstrap-health-api.md)

## 1. 自動テスト・品質ゲート検証

### Backend テスト & Lint

```powershell
cd backend
mvn spotless:apply test checkstyle:check spotless:check
```

期待結果:

- 新規テスト（0 人時の `GET /api/health` の `hasUsers=false`、1 人目の `admin=true` 登録、1 人以上時の `hasUsers=true`、2 人目の `admin=false` 登録、無効化済みユーザー存在時の `hasUsers=true`・非管理者登録、同時登録競合で管理者 1 名のみ）および既存テストすべてが PASS すること。
- Checkstyle 違反 0 件、Spotless チェックパス。

### Frontend テスト & Lint

```powershell
cd frontend
mvn spotless:apply test checkstyle:check spotless:check
```

期待結果:

- 新規テストおよび既存テスト（`hasUsers=false` 時のダッシュボード・ヘッダー・ログイン画面の登録導線表示および登録画面の初回管理者案内、`hasUsers=true` 時の 3 箇所非表示・文言整合・直接登録画面アクセス維持、管理者登録完了メッセージ、バックエンド `DOWN` 時の安全側非表示、ログイン済みダッシュボード非影響）がすべて PASS すること。
- Checkstyle 違反 0 件、Spotless チェックパス。

## 2. 手動確認シナリオ（Docker / ローカル起動時）

1. **ユーザー 0 人の初期環境（US1 / US2）**:
   - 未ログインで `/` を開き、ダッシュボード本文の「新規ユーザー登録」ボタンおよびヘッダーの「新規登録」ボタンが表示されることを確認する。
   - `/register` を開き、「最初の登録ユーザーはシステム管理者として登録されます。」が表示されることを確認し、最初のユーザーを登録する。
   - 「システム管理者としてユーザー登録が完了しました。」が表示され、ヘッダーに「ユーザー管理」リンクが表示されることを確認する。
2. **ユーザー 1 人以上の通常運用（US2）**:
   - ログアウトし、`/`・`/login` を開いたとき、ダッシュボード本文・共通ヘッダー・ログイン画面のいずれにも新規登録ボタン／リンクが表示されないことを確認する。
   - `/register` へ直接アクセスして 2 人目を登録した場合、一般ユーザー（非管理者）として登録され「ユーザー登録が完了しました。」と表示されることを確認する。
