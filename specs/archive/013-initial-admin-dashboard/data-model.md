# Data Model: ダッシュボード画面の改善（初回管理者自動設定とユーザー登録ボタン表示制御）

**Feature**: `013-initial-admin-dashboard` | **Date**: 2026-12-11

## 1. データベーススキーマへの影響

- **変更なし（DDL 追加・変更なし）**
- 既存の `users` テーブル（`is_admin BOOLEAN NOT NULL DEFAULT FALSE`, `is_active BOOLEAN NOT NULL DEFAULT TRUE`）をそのまま利用する。

## 2. 論理エンティティおよび DTO 変更

### 2.1 Backend: `GET /api/health` レスポンス（拡張）

| フィールド名 | 型 | 説明 | 制約 |
| :--- | :--- | :--- | :--- |
| `status` | `String` | サービス稼働状態（`"UP"`） | 既存維持 |
| `service` | `String` | サービス名（`"prj-mgr-backend"`） | 既存維持 |
| `timestamp` | `String` | 応答時刻（ISO-8601） | 既存維持 |
| `hasUsers` | `boolean` | 登録済みユーザーが 1 件以上存在するか（有効・無効問わず全件基準） | `true`（1 件以上）/ `false`（0 件） |

### 2.2 Backend: `User` エンティティ登録時の不変条件

- 登録トランザクション開始時（排他ロック内）に `userRepository.count() == 0` であれば `user.setAdmin(true)`、1 件以上であれば `user.setAdmin(false)` とする。
- 登録レスポンス `AuthResponse.user().admin()`（既存 `UserResponse.admin`）に確定した管理者フラグがそのまま返却される。

### 2.3 Frontend: `ApiDtos.HealthStatusDto`（新規）

| フィールド名 | 型 | 説明 | デフォルト / フェイルセーフ |
| :--- | :--- | :--- | :--- |
| `status` | `String` | バックエンド稼働状態（`"UP"` / `"DOWN"` / `"UNKNOWN"`） | 通信失敗時は `"DOWN"` |
| `hasUsers` | `boolean` | 登録済みユーザーが 1 件以上存在するか | 通信失敗時・フィールド欠損時は安全側 `true`（登録ボタン非表示） |
