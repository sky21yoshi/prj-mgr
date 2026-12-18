# 環境構築マニュアル

`prj-mgr`（プロジェクト管理システム）の環境構築、起動・停止、ログ確認、テスト／Lint 実行手順をまとめます。

---

## 1. 前提環境

- **Docker で全体を起動する場合**:
  - Docker / Docker Compose
- **ローカルでビルド・テスト・単体起動する場合**:
  - Java 21
  - Apache Maven 3.9 系

---

## 2. システムの起動・停止方法

### 2.1 パターン A：Docker Compose で一括起動（推奨）

リポジトリルートで以下のコマンドを実行すると、PostgreSQL 18・バックエンド・フロントエンドが一括でビルド・起動します。

```bash
# フォアグラウンドでビルド＆起動（ログをリアルタイム表示）
docker compose up --build

# バックグラウンドで起動する場合
docker compose up --build -d
```

初回起動時、`db` コンテナは [01_create_tables.sql](../DDL/01_create_tables.sql) と [01_initial_data.sql](../DML/01_initial_data.sql) を自動実行し、テーブル作成および初期マスタデータの投入を行います。

#### 停止・初期化

```bash
# コンテナの停止・削除（DB データおよびログボリュームは保持されます）
docker compose down

# DB データおよびログボリュームも含めて完全に初期化する場合
docker compose down -v
```

---

### 2.2 パターン B：DB のみ Docker で起動し、アプリをローカル起動（開発時）

ソースコードを頻繁に編集しながら確認する場合は、PostgreSQL のみ Docker で起動し、バックエンドとフロントエンドをそれぞれ Maven で起動できます。

```bash
# 1. PostgreSQL コンテナのみバックグラウンド起動
docker compose up -d db

# 2. バックエンドを起動（ポート 8080）
mvn -f backend/pom.xml spring-boot:run

# 3. 別ターミナルでフロントエンドを起動（ポート 8081）
mvn -f frontend/pom.xml spring-boot:run
```

---

## 3. 構成・環境変数・ログ永続化

### 3.1 構成サービスとデフォルトポート

| サービス名 | コンテナ名 | 役割 | デフォルトポート |
| :--- | :--- | :--- | :---: |
| `db` | `prj-mgr-db` | PostgreSQL 18 | `5432` |
| `backend` | `prj-mgr-backend` | REST API サーバー（Spring Boot） | `8080` |
| `frontend` | `prj-mgr-frontend` | Web UI サーバー（Spring Boot + Thymeleaf） | `8081` |

### 3.2 環境変数による設定変更

[compose.yaml](../compose.yaml) および各 `application.yml` は以下の環境変数（デフォルト値あり）を参照します。

| 環境変数 | デフォルト値 | 説明 |
| :--- | :--- | :--- |
| `POSTGRES_DB` | `prjmgr` | PostgreSQL データベース名 |
| `POSTGRES_USER` | `prjmgr` | PostgreSQL ユーザー名 |
| `POSTGRES_PASSWORD` | `prjmgr` | PostgreSQL パスワード |
| `POSTGRES_PORT` | `5432` | ホスト側の DB 公開ポート |
| `BACKEND_PORT` | `8080` | ホスト側のバックエンド公開ポート |
| `FRONTEND_PORT` | `8081` | ホスト側のフロントエンド公開ポート |
| `BACKEND_API_BASE_URL` | `http://localhost:8080` | フロントエンドからバックエンドへの接続先 URL |
| `JWT_SECRET` | `prj-mgr-default-dev-secret-key-please-change-in-prod` | JWT 署名用シークレットキー（本番では必ず変更） |
| `JWT_EXPIRATION_SECONDS` | `86400` | JWT トークンの有効期限（秒） |
| `APP_LOG_LEVEL` | `DEBUG` | アプリのログレベル（本番は `INFO` 推奨） |
| `LOG_FILE` | `./logs/backend.log` 等 | ログファイル出力先（Docker では `/var/log/prj-mgr/*.log`） |

### 3.3 ログ出力先（永続化）

Docker Compose 起動時、各サービスのログ（デバッグログ含む）はバインドマウントによりホスト側の `./logs/` 配下に永続化されます。

| サービス | コンテナ内パス | ホスト側パス | ローテーション設定 |
| :--- | :--- | :--- | :--- |
| `db` | `/var/log/postgresql/postgresql-%Y-%m-%d.log` | `./logs/db/` | 1日 / 10MB ごと |
| `backend` | `/var/log/prj-mgr/backend.log` | `./logs/backend/` | 10MB / 30世代 |
| `frontend` | `/var/log/prj-mgr/frontend.log` | `./logs/frontend/` | 10MB / 30世代 |

ホスト上の `./logs/backend/backend.log` や `./logs/frontend/frontend.log` を直接開いて確認できるほか、起動中は以下でもリアルタイムに確認できます。

```bash
docker compose exec backend tail -f /var/log/prj-mgr/backend.log
docker compose exec frontend tail -f /var/log/prj-mgr/frontend.log
docker compose exec db sh -c "tail -f /var/log/postgresql/postgresql-*.log"
```

---

## 4. 環境構築後の疎通・動作確認

### 4.1 バックエンド API・Actuator の確認

```bash
curl http://localhost:8080/api/health
```

- バックエンド Actuator: `http://localhost:8080/actuator/health`
- フロントエンド Actuator: `http://localhost:8081/actuator/health`
- フロントエンド画面: `http://localhost:8081/`（ダッシュボード上のバックエンド API 状態が `UP` であること）

### 4.2 データベース（PostgreSQL）の確認

```bash
# テーブル一覧の確認
docker compose exec db psql -U prjmgr -d prjmgr -c "\dt"

# 初期マスタデータの確認例（トラッカー一覧）
docker compose exec db psql -U prjmgr -d prjmgr -c "SELECT id, name, description FROM trackers ORDER BY display_order;"
```

---

## 5. テスト・Lint の実行

```bash
# バックエンド
mvn -f backend/pom.xml test checkstyle:check spotless:check

# フロントエンド
mvn -f frontend/pom.xml test checkstyle:check spotless:check
```

※ クリーンビルドを行いたい場合は `clean` を追加してください（Windows 等で IDE が `target/` をロックしている場合は `clean` を外して実行してください）。

```bash
# Spotless フォーマット自動整形
mvn -f backend/pom.xml spotless:apply
mvn -f frontend/pom.xml spotless:apply
```

---

## 6. トラブルシューティング

- **フロントエンド画面でバックエンド接続状態が `DOWN` になる**
  - バックエンドがまだ起動中、または起動に失敗している可能性があります。`docker compose logs backend` でログを確認してください。
  - ローカル実行時は環境変数 `BACKEND_API_BASE_URL`（デフォルト: `http://localhost:8080`）がバックエンドの待ち受け URL と一致しているか確認してください。
- **DDL / DML を変更したのに DB に反映されない**
  - PostgreSQL の `/docker-entrypoint-initdb.d/` は、データボリュームが空の初回起動時のみ実行されます。再作成する場合は `docker compose down -v` でボリュームを削除してから再起動してください。
- **ポートがすでに使用されている**
  - `5432`、`8080`、`8081` が他プロセスと競合している場合は、環境変数 `POSTGRES_PORT` / `BACKEND_PORT` / `FRONTEND_PORT` を変更して起動してください。
- **バックエンド API を直接呼び出すと `401 Unauthorized` が返る**
  - `/api/health` および `/api/auth/register`・`/api/auth/login` 以外の `/api/**` は認証必須です。ログイン等で取得した JWT を `Authorization: Bearer <accessToken>` ヘッダに付与してください。


---

## 5. GitHub リポジトリ連携の環境設定

- **既存 DB へのマイグレーション適用**:
  ```powershell
  Get-Content -Raw -Encoding UTF8 DDL\06_create_github_repositories.sql | docker compose exec -T db psql -U prjmgr -d prjmgr
  ```
- **環境変数（任意）**:
  - `APP_CRYPTO_SECRET`: `backend` が PAT および Webhook シークレットを AES-256-GCM 暗号化する際の鍵シークレット（未設定時は `JWT_SECRET` から導出）。
  - `APP_WEBHOOK_PUBLIC_BASE_URL`: `frontend` の `/projects/{id}/repository` 画面に表示する GitHub Webhook 受信先 URL のベース URL（未設定時は `BACKEND_API_BASE_URL` を使用）。
