# Data Model: 横断検索（チケット・Wiki・コメント・コミット・ニュース・ニュースコメント）

**Feature**: `034-global-search`  
**Date**: 2026-12-24

## 1. データベース変更

- **新規テーブル・DDL マイグレーション**: **なし**（既存 6 テーブルに対する読み取り専用クエリのみで構成）。

## 2. 検索対象 6 エンティティと対象フィールド対応表

| 種別コード (`type`) | 表示ラベル | エンティティ / テーブル | 通常検索対象フィールド | `titleOnly=true` 時対象 | 基準日時（降順ソート用） | 遷移先 URL |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `ISSUE` | チケット | `Issue` (`issues`) | `subject`, `description` | `subject` のみ | `updatedAt` | `/issues/{id}` |
| `WIKI` | Wiki | `WikiPage` (`wiki_pages`) | `title`, `content` | `title` のみ | `updatedAt` | `/projects/{projectId}/wiki/{id}` |
| `COMMENT` | チケットコメント | `IssueJournal` (`issue_journals`) | `notes`（非空のみ） | 対象外（0 件） | `createdAt` | `/issues/{parentId}#journal-{id}` |
| `COMMIT` | コミット | `RepositoryCommit` (`repository_commits`) | `message`, `commitSha` | 対象外（0 件） | `committedAt` | `/projects/{projectId}/repository` |
| `NEWS` | お知らせ | `News` (`news`) | `title`, `summary`, `content` | `title` のみ | `createdAt` | `/news/{id}` |
| `NEWS_COMMENT` | お知らせコメント | `NewsComment` (`news_comments`) | `content` | 対象外（0 件） | `createdAt` | `/news/{parentId}#comment-{id}` |

## 3. クエリパラメータ・バリデーション制約

| パラメータ (`GlobalSearchQuery`) | 型 | 制約・正規化ルール | 違反時挙動 |
| :--- | :--- | :--- | :--- |
| `q` | `String` | トリム後最大 200 文字。空・空白のみの場合は検索を実行せず空レスポンス（`executed=false`）を返す。全角・半角空白でトークン分割し重複除去・**先頭最大 5 語**を採用（AND 検索）。 | 200 文字超過時は `400 Bad Request` |
| `types` | `List<String>` | `ISSUE`, `WIKI`, `COMMENT`, `COMMIT`, `NEWS`, `NEWS_COMMENT` の任意組み合わせ。未指定・空・無効値のみの場合は全 6 種別を選択したものとみなす。 | 不明な種別名は無視 |
| `projectId` | `Long` | 任意。指定時はプロジェクト存在確認（不存在時 `404 Not Found`）および閲覧権限確認（未権限時 `403 Forbidden`）。 | `404` / `403` |
| `titleOnly` | `boolean` | 任意（既定 `false`）。`true` の場合はタイトル系フィールドのみ対象。 | — |
| `page` | `int` | 0 始まり（負数は `0` へ補正）。 | — |
| `size` | `int` | 既定 `20`、最小 `1`、最大 `50`（一覧全体の統合上限は `200` 件）。 | 範囲外はクランプ |

## 4. レスポンス DTO モデル

### 4.1 `GlobalSearchResponse`

- `query` (`String`): 正規化済み検索文字列
- `terms` (`List<String>`): 実際に AND 検索に使用したトークン一覧（最大 5 語）
- `executed` (`boolean`): 検索が実行されたか（空キーワード時は `false`）
- `projectId` (`Long`): 絞り込み対象プロジェクト ID（任意）
- `titleOnly` (`boolean`): タイトルのみ検索フラグ
- `selectedTypes` (`List<String>`): 選択された種別一覧
- `facetCounts` (`Map<String, Long>`): 全 6 種別ごとの正確な一致総件数（キー順序固定）
- `totalCount` (`long`): 選択された種別の合計一致総件数
- `displayedTotalCount` (`long`): 統合一覧で閲覧可能な件数（`min(totalCount, 200)`）
- `truncated` (`boolean`): 選択種別の合計一致件数が `200` を超えたか
- `page` (`int`): 現在のページ番号（0 始まり）
- `size` (`int`): ページサイズ（既定 20）
- `totalPages` (`int`): ページ総数
- `items` (`List<GlobalSearchItemResponse>`): 当該ページの結果項目一覧

### 4.2 `GlobalSearchItemResponse`

- `type` (`String`): 種別コード（`ISSUE` / `WIKI` / `COMMENT` / `COMMIT` / `NEWS` / `NEWS_COMMENT`）
- `typeLabel` (`String`): 表示ラベル
- `id` (`Long`): 対象レコード ID
- `parentId` (`Long`): 親 ID（`COMMENT` 時はチケット ID、`NEWS_COMMENT` 時はニュース ID、それ以外は `null`）
- `projectId` (`Long`): プロジェクト ID（システム全体のお知らせ／コメント時は `null`）
- `projectName` (`String`): プロジェクト名（システム全体のお知らせ／コメント時は `"システム全体"`）
- `title` (`String`): 表示タイトル（コメント時は親チケット題名や親ニュースタイトル、コミット時は短縮 SHA + 1 行目）
- `snippet` (`String`): 一致箇所抜粋スニペット（プレーンテキスト・最大 200 文字程度）
- `authorName` (`String`): 作成／更新者名
- `occurredAt` (`OffsetDateTime`): 基準日時
