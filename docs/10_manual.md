# 動作マニュアル

`prj-mgr`（プロジェクト管理システム）の起動方法・初期利用手順・動作確認・テスト/Lint 実行手順をまとめます。

---

## 1. 前提環境

- **Docker で全体を起動する場合**:
  - Docker / Docker Compose
- **ローカルでビルド・テスト・単体起動する場合**:
  - Java 21
  - Apache Maven 3.9 系

---

## 2. システムの起動方法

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
# コンテナの停止・削除（DB データはボリュームに保持されます）
docker compose down

# DB ボリューム（postgres_data）も含めて完全に初期化する場合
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

### 2.3 構成サービスとデフォルトポート

| サービス名 | コンテナ名 | 役割 | デフォルトポート |
| :--- | :--- | :--- | :---: |
| `db` | `prj-mgr-db` | PostgreSQL 18 | `5432` |
| `backend` | `prj-mgr-backend` | REST API サーバー（Spring Boot） | `8080` |
| `frontend` | `prj-mgr-frontend` | Web UI サーバー（Spring Boot + Thymeleaf） | `8081` |

### 2.4 環境変数による設定変更

`compose.yaml` および各 `application.yml` は以下の環境変数（デフォルト値あり）を参照します。

| 環境変数 | デフォルト値 | 説明 |
| :--- | :--- | :--- |
| `POSTGRES_DB` | `prjmgr` | PostgreSQL データベース名 |
| `POSTGRES_USER` | `prjmgr` | PostgreSQL ユーザー名 |
| `POSTGRES_PASSWORD` | `prjmgr` | PostgreSQL パスワード |
| `POSTGRES_PORT` | `5432` | ホスト側の DB 公開ポート |
| `BACKEND_PORT` | `8080` | ホスト側のバックエンド公開ポート |
| `FRONTEND_PORT` | `8081` | ホスト側のフロントエンド公開ポート |
| `BACKEND_API_BASE_URL` | `http://localhost:8080` | フロントエンドからバックエンドへの接続先 URL |
| `JWT_SECRET` | `prj-mgr-default-dev-secret-key-please-change-in-prod` | JWT 署名用シークレットキー |
| `JWT_EXPIRATION_SECONDS` | `86400` | JWT トークンの有効期限（秒） |
| `APP_LOG_LEVEL` | `DEBUG` | アプリのログレベル（本番は `INFO` 推奨） |
| `LOG_FILE` | `./logs/backend.log` 等 | ログファイル出力先（Docker では `/var/log/prj-mgr/*.log`） |

### 2.5 ログ出力先（永続化）

Docker Compose 起動時、各サービスのログ（デバッグログ含む）は Docker 名前付きボリュームに永続化されます。

| サービス | コンテナ内パス | Docker ボリューム名 | ローテーション設定 |
| :--- | :--- | :--- | :--- |
| `db` | `/var/log/postgresql/postgresql-%Y-%m-%d.log` | `db_logs` | 1日 / 10MB ごと |
| `backend` | `/var/log/prj-mgr/backend.log` | `backend_logs` | 10MB / 30世代 |
| `frontend` | `/var/log/prj-mgr/frontend.log` | `frontend_logs` | 10MB / 30世代 |

ログファイルを確認する場合は以下を実行します。

```bash
docker compose exec backend tail -f /var/log/prj-mgr/backend.log
docker compose exec frontend tail -f /var/log/prj-mgr/frontend.log
docker compose exec db sh -c "tail -f /var/log/postgresql/postgresql-*.log"
```

※ `docker compose down -v` を実行すると、DB データ（`postgres_data`）とあわせて各ログボリュームも削除されます。

---

## 3. 起動後の利用・動作確認手順

### 3.1 画面からの利用開始（Web UI）

1. ブラウザで `http://localhost:8081/` にアクセスします。
2. ダッシュボード右上の「**バックエンド API**」バッジが **`UP`** になっていることを確認します。
3. 「**新規ユーザー登録**」（`http://localhost:8081/register`）からユーザーアカウントを作成します（登録後、自動的にログイン状態になります）。
4. ナビゲーションメニューから以下の機能を利用できます。
   - **プロジェクト**（`/projects`）: プロジェクトの作成・編集、バージョンやメンバーの管理
   - **チケット**（`/issues`）: チケットの起票、絞り込み検索、コメント・関連チケット・ウォッチャー管理
   - **工数管理**（`/time-entries`）: 作業時間の記録・期間絞り込み・合計時間確認

### 3.2 バックエンド API の単体確認

```bash
curl http://localhost:8080/api/health
```

以下のような JSON が返却されます。

```json
{
  "status": "UP",
  "service": "prj-mgr-backend",
  "timestamp": "2026-12-02T13:00:00+09:00"
}
```

### 3.3 Spring Boot Actuator の確認

- バックエンド: `http://localhost:8080/actuator/health`
- フロントエンド: `http://localhost:8081/actuator/health`

### 3.4 データベース（PostgreSQL）の確認

Docker コンテナ内の PostgreSQL に接続し、テーブルと初期データを確認できます。

```bash
# テーブル一覧の確認
docker compose exec db psql -U prjmgr -d prjmgr -c "\dt"

# 初期マスタデータの確認例（トラッカー一覧）
docker compose exec db psql -U prjmgr -d prjmgr -c "SELECT id, name, description FROM trackers ORDER BY display_order;"
```

---

## 4. テスト・Lint の実行

開発時やコミット前の確認は、以下の Maven コマンドで行います。

### テスト・Checkstyle・Spotless の実行

```bash
# バックエンド
mvn -f backend/pom.xml test checkstyle:check spotless:check

# フロントエンド
mvn -f frontend/pom.xml test checkstyle:check spotless:check
```

※ クリーンビルドを行いたい場合は `clean` を追加してください（Windows 等で IDE が `target/` をロックしている場合は `clean` を外して実行してください）。

### フォーマット自動整形（Spotless）

Spotless のフォーマットチェックでエラーが出た場合は、以下で自動整形できます。

```bash
mvn -f backend/pom.xml spotless:apply
mvn -f frontend/pom.xml spotless:apply
```

---

## 5. トラブルシューティング

- **フロントエンド画面でバックエンド接続状態が `DOWN` になる**
  - バックエンドがまだ起動中、または起動に失敗している可能性があります。`docker compose logs backend` でログを確認してください。
  - ローカル実行時は環境変数 `BACKEND_API_BASE_URL`（デフォルト: `http://localhost:8080`）がバックエンドの待ち受け URL と一致しているか確認してください。
- **DDL / DML を変更したのに DB に反映されない**
  - PostgreSQL の `/docker-entrypoint-initdb.d/` は、データボリュームが空の初回起動時のみ実行されます。再作成する場合は `docker compose down -v` でボリュームを削除してから再起動してください。
- **ポートがすでに使用されている**
  - `5432`、`8080`、`8081` が他プロセスと競合している場合は、環境変数 `POSTGRES_PORT` / `BACKEND_PORT` / `FRONTEND_PORT` を変更して起動してください。
- **バックエンド API を直接呼び出すと `401 Unauthorized` が返る**
  - `/api/health` および `/api/auth/register`・`/api/auth/login` 以外の `/api/**` は認証必須です。ログイン等で取得した JWT を `Authorization: Bearer <accessToken>` ヘッダに付与してください。
