# Data Model: 管理者による他ユーザーのパスワード初期化

**Feature**: `003-admin-password-reset`
**Date**: 2026-12-03

本機能では既存の `users` テーブルおよび `User` エンティティをそのまま利用するため、DDL 変更やマイグレーションは不要である。

## 1. 既存エンティティと利用フィールド

### User（ユーザー）

- **物理テーブル**: `users`
- **利用フィールド**:
  - `id` (`Long`): 対象ユーザーおよび操作実行ユーザーの識別子
  - `username` (`String`): 画面表示・ログ記録用識別子
  - `passwordHash` (`String`, not null): `BCryptPasswordEncoder` でハッシュ化した一時パスワードを保存する対象カラム
  - `admin` (`boolean`): システム管理者権限フラグ（`true` のユーザーのみ初期化を実行可能）
  - `active` (`boolean`): アカウント有効状態（`true` のユーザーのみ初期化対象として許可、`false` は拒否）
  - `updatedAt` (`OffsetDateTime`): 更新日時（保存時に自動更新）

## 2. DTO モデル

### PasswordResetResponse（バックエンド API レスポンス / フロントエンド Flash DTO）

- `userId` (`Long`): 初期化されたユーザーの ID
- `username` (`String`): 初期化されたユーザーのユーザー名
- `temporaryPassword` (`String`): 自動生成されたランダム一時パスワード（12 文字・英大小文字数字、レスポンスの 1 回限りのみ使用し永続化・ログ出力しない）
