# Quickstart & Validation Guide: GitHub リポジトリ連携機能

**Feature**: `019-github-repo-integration` | **Date**: 2026-12-18

## 前提条件

- Java 21 / Maven が利用可能であること
- 既存 PostgreSQL 18 環境へ適用する場合は `DDL/06_create_github_repositories.sql` を適用すること（新規環境は `DDL/01_create_tables.sql` に反映済み）
- 本番運用時は環境変数 `APP_CRYPTO_SECRET` に十分に長いランダム文字列を設定すること（未設定時は `JWT_SECRET` から鍵を導出）

## 1. 自動テスト・静的解析の実行

```powershell
# Backend テスト・Checkstyle・Spotless
cd backend
mvn test checkstyle:check spotless:check

# Frontend テスト・Checkstyle・Spotless
cd ..\frontend
mvn test checkstyle:check spotless:check
```

すべて失敗・違反 0 件で完了すること。

## 2. エンドツーエンド検証シナリオ

詳細なデータモデルおよび API/Webhook 仕様は [data-model.md](./data-model.md) および [contracts/api-and-webhook-contract.md](./contracts/api-and-webhook-contract.md) を参照。

### シナリオ A: リポジトリ連携設定・接続確認・機密保護（US1）
1. プロジェクト管理者でプロジェクト詳細画面（`/projects/{id}`）を開き、「リポジトリ」ボタンから `/projects/{id}/repository` へ遷移する。
2. オーナー名・リポジトリ名・対象ブランチ（既定 `main`）・Webhook シークレット（およびプライベート時は PAT）を入力して保存する。
3. 保存後、Webhook 受信先 URL（`/webhooks/github/{webhookToken}`）が表示され、PAT・シークレットの平文が表示されないこと、および「接続テスト」ボタンで到達可否が判定されることを確認する。
4. 権限のない一般メンバーが設定変更・削除・接続テストを実行できない（403）ことを確認する。

### シナリオ B: Webhook リアルタイム受信・署名検証・チケット紐付け・冪等性（US2）
1. 不正な `X-Hub-Signature-256` 署名で `POST /webhooks/github/{webhookToken}` を送信し、`401 Unauthorized` で拒否されることを確認する。
2. 正当な署名付きの `ping` イベントで `200 OK`（`PING_OK`）となることを確認する。
3. 対象ブランチ（`refs/heads/main`）への正当な署名付き `push` イベント（メッセージに `#123` を含む）を送信し、コミット一覧画面（`/projects/{id}/repository`）およびチケット `#123` の詳細画面（`/issues/123`）の「関連コミット」欄に表示されることを確認する。
4. 同じ `push` イベントを再度送信し、コミットおよびチケット紐付けが重複登録されないことを確認する。
5. 対象外ブランチ（`refs/heads/feature/test`）へのプッシュが安全にスキップされることを確認する。

### シナリオ C: クローズキーワードによる自動完了化・進捗率 100%・親集計連動（US3）
1. 連携プロジェクト内の未完了子チケット `#124` に対し、`fixes #124` を含む正当な `push` Webhook を対象ブランチで送信する。
2. チケット `#124` のステータスが「完了」、進捗率が `100%`、開始日・完了日が JST 当日で自動入力され、変更履歴にコミット由来注記が記録され、親チケットの自動集計も連動することを確認する。
3. 別プロジェクトのチケット番号や存在しないチケット番号、既に「完了」「却下」のチケット、および子チケットを持つ親チケットに対して誤ったステータス更新が行われないことを確認する。
