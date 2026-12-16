[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-09: 工数管理 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| **画面 ID** | `SCR-09` |
| **画面名** | 工数管理 |
| **URL・HTTP メソッド** | ・一覧・検索・集計表示: `GET /time-entries`<br>・工数記録追加: `POST /time-entries`<br>・工数記録削除: `POST /time-entries/{id}/delete` |
| **テンプレートパス** | `frontend/src/main/resources/templates/time-entries/list.html` |
| **対応 Controller** | `org.parfait.prjmgr.frontend.controller.TimeEntryController`（`list`, `create`, `delete`） |
| **認証・権限要件** | ログイン必須（HTTP セッション上の JWT トークン必須）。<br>・閲覧・集計: システム管理者は全プロジェクトの工数、一般ユーザーは公開プロジェクトおよび自身が所属するプロジェクトの工数のみ対象。<br>・工数登録: 対象プロジェクトの `TIME_LOG` 権限（またはシステム管理者権限）が必要。<br>・工数削除: 記録者本人であれば削除可能。他者の工数を削除する場合は対象プロジェクトの `PROJECT_MANAGE` 権限（またはシステム管理者権限）が必要。 |
| **概要** | 作業時間（工数）記録の絞り込み検索、合計件数・合計時間のサマリー表示、一覧閲覧・削除、および新規工数記録の追加を 1 画面で行う管理画面。 |

---

## 2. レイアウト構成

![SCR-09: 工数管理 詳細設計書](images/SCR-09_time_entries_list.png)

共通レイアウト（`fragments/layout.html`）の下に、上部「検索・サマリー・工数一覧カード（`section.card`）」と下部「工数記録を追加カード（`section.card`）」の 2 段カード構成で表示する。

### 主要セクション解説

1. **上部カード（検索・サマリー・一覧）**:
   - **ページヘッダー（`.page-header`）**: タイトル `工数管理` と、右端に `summary != null` のとき集計バッジ（`件数: N 件` / `合計: X 時間`）を表示する。
   - **絞り込み検索フォーム（`.form-inline` / `GET /time-entries`）**: プロジェクト・開始日・終了日で絞り込みを行う。
   - **工数一覧テーブル**: 検索結果（1 ページ最大 20 件、`spentOn` 降順）を表示する。0 件時は `工数記録がありません。` を表示する。
2. **下部カード（工数記録を追加）**:
   - **登録フォーム（`POST /time-entries`）**: 2 カラムグリッド（`.grid-2`）に 6 つの入力項目を配置し、下部に `記録する` ボタンを配置する。

---

## 3. 項目定義

### 3.1 サマリー・絞り込み検索セクション

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| 合計件数バッジ | なし | バッジ (`span.badge`) | - | `'件数: ' + ${summary.entryCount} + ' 件'` | - | `summary != null` のとき表示。フィルタ条件に合致する全件数（ページ上限 20 件に依らない全件） |
| 合計時間バッジ | なし | バッジ (`span.badge.badge-up`) | - | `'合計: ' + ${summary.totalHours} + ' 時間'` | - | `summary != null` のとき表示。フィルタ条件に合致する合計時間 |
| プロジェクト（検索） | `name="projectId"`<br>`id="f-project"` | セレクト (`select`) | 任意 | `""`（`すべて`）またはクエリ `projectId` | - | 選択肢: `すべて` + 閲覧可能な `projects` 一覧 |
| 開始日 | `name="from"`<br>`id="f-from"` | 日付入力 (`input[type=date]`) | 任意 | クエリ `from`（未指定時は空） | ・Controller: `@DateTimeFormat(iso = ISO.DATE)` | `spentOn >= from` で絞り込み |
| 終了日 | `name="to"`<br>`id="f-to"` | 日付入力 (`input[type=date]`) | 任意 | クエリ `to`（未指定時は空） | ・Controller: `@DateTimeFormat(iso = ISO.DATE)` | `spentOn <= to` で絞り込み |
| 絞り込みボタン | なし | 送信ボタン (`button[type=submit].btn.btn-primary`) | - | `絞り込み` | - | `GET /time-entries` へ送信 |
| リセットボタン | なし | リンクボタン (`a.btn`) | - | `リセット` | - | 遷移先: `/time-entries`（全検索条件クリア） |

### 3.2 工数一覧テーブル

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| 空状態メッセージ | なし | テキスト (`p.muted`) | - | `工数記録がありません。` | - | `entryPage.content == null \|\| entryPage.content.isEmpty()` のとき表示 |
| 作業日 | なし | 表示項目 (`td`) | - | `${e.spentOn}` | - | ISO 日付形式 (`yyyy-MM-dd`) |
| プロジェクト | なし | 表示項目 (`td`) | - | `${e.projectName}` | - | |
| チケット | なし | テキストリンク / テキスト (`td`) | - | `'#' + ${e.issueId} + ' ' + ${e.issueSubject}` | - | `e.issueId != null` のとき `/issues/{issueId}` へのリンクを表示。`null` のときは `-` を表示 |
| 作業者 | なし | 表示項目 (`td`) | - | `${e.userName}` | - | |
| 作業分類 | なし | バッジ (`span.badge`) | - | `${e.activityName}` | - | |
| 時間 | なし | 表示項目 (`td`) | - | `${e.hours} + ' h'` | - | |
| メモ | なし | 表示項目 (`td`) | - | `${e.comments != null ? e.comments : '-'}` | - | `null` 時は `-` を表示 |
| 削除ボタン | なし | 送信ボタン (`button[type=submit].btn.btn-danger.btn-sm`) | - | `削除` | - | `POST /time-entries/{id}/delete`。クリック時に確認ダイアログ表示。<br>※ 本人・権限による表示制御は行わず全行に表示し、削除時にバックエンドで検証 |

### 3.3 工数記録を追加フォーム

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| プロジェクト | `name="projectId"`<br>`id="t-project"` | セレクト (`select`) | 必須 | 先頭プロジェクト | ・HTML: `required`<br>・Backend: `@NotNull`（「プロジェクトIDは必須です」）、存在チェック（404） | ラベル: `プロジェクト *`。選択肢は閲覧可能な `projects` 一覧 |
| チケットID（任意） | `name="issueId"`<br>`id="t-issue"` | 数値入力 (`input[type=number]`) | 任意 | 空文字 | ・HTML: `min="1"`, `placeholder="例: 1"`<br>・Backend: 指定時はチケット存在チェック（404） | |
| 作業分類 | `name="activityName"`<br>`id="t-activity"` | セレクト (`select`) | 必須 | `開発` | ・HTML: `required`<br>・選択肢固定（5 種）: `開発`, `設計`, `調査`, `レビュー`, `テスト`<br>・Backend: `@NotBlank`（「作業分類は必須です」）, `@Size(max = 64)` | ラベル: `作業分類 *` |
| 作業日 | `name="spentOn"`<br>`id="t-date"` | 日付入力 (`input[type=date]`) | 必須 | `${today}`（サーバー側の当日日付 `LocalDate.now()`） | ・HTML: `required`<br>・Controller: `@DateTimeFormat(iso = ISO.DATE)`<br>・Backend: `@NotNull`（「作業日は必須です」） | ラベル: `作業日 *` |
| 作業時間（時間） | `name="hours"`<br>`id="t-hours"` | 数値入力 (`input[type=number]`) | 必須 | 空文字 | ・HTML: `step="0.25"`, `min="0"`, `required`<br>・Backend: `@NotNull`（「作業時間は必須です」）, `@DecimalMin(value = "0.0")`（「作業時間は0以上で指定してください」） | ラベル: `作業時間（時間） *` |
| メモ | `name="comments"`<br>`id="t-comments"` | テキスト入力 (`input[type=text]`) | 任意 | 空文字 | ・HTML: `maxlength="512"`<br>・Backend: `@Size(max = 512)` | |
| 記録するボタン | なし | 送信ボタン (`button[type=submit].btn.btn-primary`) | - | `記録する` | - | `POST /time-entries` へ送信 |

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | HTTP メソッド / URL | 処理フロー・JS 動作 | 遷移先 |
| :--- | :--- | :--- | :--- | :--- |
| 初期表示・絞り込み検索 | ヘッダー「工数管理」リンク / 「絞り込み」ボタン | `GET /time-entries`（任意クエリ: `projectId`, `from`, `to`, `page`） | 1. JWT 検証。<br>2. プロジェクト一覧、工数ページ検索（`size=20`, `sort=spentOn,desc`）、工数サマリー集計の 3 API を呼び出し。<br>3. 検索条件および `today=LocalDate.now()` を Model に設定し表示。 | 自画面 (`time-entries/list.html`) |
| 検索条件リセット | 「リセット」ボタン | `GET /time-entries` | クエリパラメータなしで再表示し、全検索条件を初期化。 | 自画面 (`/time-entries`) |
| チケット詳細表示 | 一覧の「チケット」列リンク | `GET /issues/{issueId}` | 紐づくチケットの詳細画面へ遷移。 | チケット詳細 (`/issues/{issueId}`) |
| 工数記録追加 | 「記録する」ボタン | `POST /time-entries` | 1. JWT 検証。<br>2. `apiClient.createTimeEntry(token, TimeEntryRequest)` を呼び出し。<br>3. 成功時: ログ出力し `successMessage="作業時間を記録しました。"` を設定。<br>4. `BackendApiException` 発生時: `errorMessage=ex.getMessage()` を設定。<br>5. 検索条件クエリは引き継がず `/time-entries` へリダイレクト。 | 自画面へリダイレクト (`GET /time-entries`) |
| 工数記録削除 | 各行の「削除」ボタン | `POST /time-entries/{id}/delete` | 1. インライン JS: `onclick="return confirm('この工数記録を削除しますか？')"` を実行。キャンセル時は送信中止。<br>2. 承認時: `apiClient.deleteTimeEntry(token, id)` を呼び出し。<br>3. 成功時: `successMessage="作業時間記録を削除しました。"` を設定し `/time-entries` へリダイレクト。 | 成功: 自画面へリダイレクト (`GET /time-entries`) |

---

## 5. 連携 API・データ入出力

### 初期表示・検索時（`TimeEntryController#list`）

| 呼び出し順 | メソッド | Backend エンドポイント | クエリパラメータ | 主なレスポンス型・使用項目 |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `GET` | `/api/projects` | なし | `List<ProjectDto>`（`id`, `name`） |
| 2 | `GET` | `/api/time-entries` | `page` (既定 `0`), `size=20`, `sort=spentOn,desc`, 任意: `projectId`, `from`, `to` | `PageDto<TimeEntryDto>`（`content`: `id`, `projectName`, `issueId`, `issueSubject`, `userName`, `activityName`, `spentOn`, `hours`, `comments`） |
| 3 | `GET` | `/api/time-entries/summary` | 任意: `projectId`, `from`, `to` | `TimeSummaryDto`（`totalHours`, `entryCount`） |

※ 全リクエストに `Authorization: Bearer <token>` ヘッダを付与する。

### 操作時

| 操作 | メソッド | Backend エンドポイント | リクエストボディ | レスポンス |
| :--- | :--- | :--- | :--- | :--- |
| 工数記録追加 | `POST` | `/api/time-entries` | `TimeEntryRequest` (`projectId`, `issueId`, `activityName`, `spentOn`, `hours`, `comments`) | `TimeEntryDto` |
| 工数記録削除 | `DELETE` | `/api/time-entries/{id}` | なし | ボディなし |

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | システム挙動・表示メッセージ |
| :--- | :--- | :--- |
| **入力バリデーションエラー（400）** | 必須項目未入力、`hours < 0`、`comments` 512 文字超など | `TimeEntryController#create` が `BackendApiException` を捕捉し、`errorMessage` フラッシュ属性付きで `GET /time-entries` へリダイレクトして表示する。 |
| **対象未存在（404 Not Found）** | 存在しない `projectId`（`プロジェクトが見つかりません: <id>`）、存在しない `issueId`（`チケットが見つかりません: <id>`）、削除対象の工数記録未存在（`工数記録が見つかりません: <id>`） | ・登録時（`create`）: Controller で catch し、`errorMessage` 付きで `GET /time-entries` へリダイレクト。<br>・削除時（`delete`）: Controller で catch していないため、`FrontendExceptionHandler` が `errorMessage` 付きで `/`（ダッシュボード）へリダイレクトする。 |
| **権限不足（403 Forbidden）** | ・登録時: 対象プロジェクトの `TIME_LOG` 権限がない（`このプロジェクトのメンバーではありません` / `必要な権限がありません: TIME_LOG`）<br>・削除時: 他ユーザーの工数記録を `PROJECT_MANAGE` 権限なしで削除しようとした（`必要な権限がありません: PROJECT_MANAGE` 等） | ・登録時（`create`）: `errorMessage` 付きで `GET /time-entries` へリダイレクト。<br>・削除時（`delete`）: `FrontendExceptionHandler` により `errorMessage` 付きで `/`（ダッシュボード）へリダイレクト。 |
| **未ログイン / セッション切れ（401）** | セッション未認証、または API 応答が HTTP `401` | `FrontendExceptionHandler` がセッションを破棄して `/login` へリダイレクト（未ログイン: `ログインしてください。` / 401: `セッションが切れました。再度ログインしてください。`）。<br>※ `create` で `401` が返った場合は一度 `GET /time-entries` へリダイレクトされ、その初期表示 API 呼び出しの `401` により `/login` へ遷移する。 |
| **フラッシュメッセージ** | 工数記録の追加・削除時 | ・追加成功: `作業時間を記録しました。`<br>・削除成功: `作業時間記録を削除しました。`<br>・エラー時: `errorMessage` を赤色アラートで表示 |
| **空データ（0 件）** | 絞り込み条件に一致する工数記録が 0 件の場合 | 一覧テーブルを非表示とし、`工数記録がありません。` を表示する。サマリーバッジには `件数: 0 件` / `合計: 0 時間` が表示される。 |
| **ページネーション UI 未実装** | 該当する工数記録が 21 件以上ある場合 | Controller は `page` パラメータ（デフォルト `0`）を受け取り 1 ページ 20 件で `/api/time-entries` を呼び出すが、テンプレート `time-entries/list.html` にページ切り替えリンク（「前へ / 次へ」）は実装されていない。先頭 20 件のみ画面表示され、合計サマリー（`summary`）には全件の集計値が表示される。 |
| **閲覧可能プロジェクトが 0 件の場合** | ユーザーが閲覧できるプロジェクトが存在しない場合 | 工数記録追加フォームの `プロジェクト *` セレクトが空になり、`required` 制約により登録不可となる。 |
| **CSRF トークン保護** | 工数記録追加・削除の POST フォーム | Spring Security の CSRF 保護により、各 `<form th:action=... method="post">` に自動埋め込みされる `_csrf` トークンが必須。 |
