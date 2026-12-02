# 動作マニュアル

`prj-mgr`（プロジェクト管理システム）の起動・動作確認・テスト・Lint 実行手順をまとめます。

---

## 1. 前提環境

- **Docker で全体を起動する場合**:
  - Docker / Docker Compose
- **ローカルでビルド・テスト・単体起動する場合**:
  - Java 21
  - Apache Maven 3.9 系

---

## 2. Docker Compose による起動・停止（推奨）

リポジトリルートで以下のコマンドを実行すると、PostgreSQL 18・バックエンド・フロントエンドが一括でビルド・起動します。

### 起動

```bash
# フォアグラウンドでビルド＆起動（ログをリアルタイム表示）
docker compose up --build

# バックグラウンドで起動する場合
docker compose up --build -d
```

初回起動時、`db` コンテナは [01_create_tables.sql](../DDL/01_create_tables.sql) と [01_initial_data.sql](../DML/01_initial_data.sql) を自動実行し、テーブル作成および初期マスタデータの投入を行います。

### 構成サービスとデフォルトポート

| サービス名 | コンテナ名 | 役割 | デフォルトポート |
| :--- | :--- | :--- | :--- |
| `db` | `prj-mgr-db` | PostgreSQL 18 | `5432` |
| `backend` | `prj-mgr-backend` | REST API サーバー（Spring Boot） | `8080` |
| `frontend` | `prj-mgr-frontend` | Web UI サーバー（Spring Boot + Thymeleaf） | `8081` |

### 停止

```bash
# コンテナの停止・削除（DB データはボリュームに保持されます）
docker compose down

# DB ボリューム（postgres_data）も含めて完全に初期化する場合
docker compose down -v
```

### 環境変数による設定変更

`compose.yaml` は以下の環境変数（デフォルト値あり）を参照します。ポート競合時などは実行環境や `.env` で上書きできます。

| 環境変数 | デフォルト値 | 説明 |
| :--- | :--- | :--- |
| `POSTGRES_DB` | `prjmgr` | PostgreSQL データベース名 |
| `POSTGRES_USER` | `prjmgr` | PostgreSQL ユーザー名 |
| `POSTGRES_PASSWORD` | `prjmgr` | PostgreSQL パスワード |
| `POSTGRES_PORT` | `5432` | ホスト側の DB 公開ポート |
| `BACKEND_PORT` | `8080` | ホスト側のバックエンド公開ポート |
| `FRONTEND_PORT` | `8081` | ホスト側のフロントエンド公開ポート |

---

## 3. 動作確認

### 3.1 フロントエンド画面の確認

ブラウザで以下にアクセスします。

- URL: `http://localhost:8081/`

初期基盤ページが表示され、「**バックエンド API 接続状態**」が **`UP`** となっていれば、フロントエンド〜バックエンド間の通信は正常です。

### 3.2 バックエンド API の確認

ブラウザまたは `curl` で疎通確認用エンドポイントにアクセスします。

```bash
curl http://localhost:8080/api/health
```

以下のような JSON が返却されます。

```json
{
  "status": "UP",
  "service": "prj-mgr-backend",
  "timestamp": "2026-12-02T11:00:00+09:00"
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

## 4. ローカル（Maven）での実行・テスト・Lint

開発時や CI 前の確認は、以下の Maven コマンドで行います。

### テスト・Checkstyle・Spotless の実行

```bash
# バックエンド
mvn -f backend/pom.xml clean test checkstyle:check spotless:check

# フロントエンド
mvn -f frontend/pom.xml clean test checkstyle:check spotless:check
```

### フォーマット自動整形（Spotless）

Spotless のフォーマットチェックでエラーが出た場合は、以下で自動整形できます。

```bash
mvn -f backend/pom.xml spotless:apply
mvn -f frontend/pom.xml spotless:apply
```

### ローカルでの単体起動

PostgreSQL が `localhost:5432` で起動している状態で、各アプリを個別に起動できます（接続先は各 `application.yml` の環境変数で変更可能）。

```bash
# 1. バックエンド起動（ポート 8080）
mvn -f backend/pom.xml spring-boot:run

# 2. 別ターミナルでフロントエンド起動（ポート 8081）
mvn -f frontend/pom.xml spring-boot:run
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
