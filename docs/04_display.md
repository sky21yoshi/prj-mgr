# 画面レイアウト定義書

`prj-mgr` フロントエンド（Spring Boot + Thymeleaf）の画面一覧、共通レイアウト、画面遷移および各画面の構成定義です。

---

## 1. 画面一覧

| No. | 画面名 | URL | テンプレート | 認証 | 概要 |
| :---: | :--- | :--- | :--- | :---: | :--- |
| 1 | ダッシュボード | `/` | [index.html](../frontend/src/main/resources/templates/index.html) | 任意 | バックエンド接続状態、ログイン中はプロジェクト・最新チケットを表示 |
| 2 | ログイン | `/login` | [auth/login.html](../frontend/src/main/resources/templates/auth/login.html) | 不要 | ユーザー名・パスワードによるログイン |
| 3 | 新規ユーザー登録 | `/register` | [auth/register.html](../frontend/src/main/resources/templates/auth/register.html) | 不要 | 新規アカウント登録 |
| 4 | プロジェクト一覧 | `/projects` | [projects/list.html](../frontend/src/main/resources/templates/projects/list.html) | 必須 | 登録済みプロジェクトの一覧表示 |
| 5 | プロジェクト作成・編集 | `/projects/new`, `/projects/{id}/edit` | [projects/form.html](../frontend/src/main/resources/templates/projects/form.html) | 必須 | プロジェクトの新規作成・編集 |
| 6 | プロジェクト詳細 | `/projects/{id}` | [projects/detail.html](../frontend/src/main/resources/templates/projects/detail.html) | 必須 | プロジェクト概要、バージョン管理、メンバー管理 |
| 7 | チケット一覧 | `/issues` | [issues/list.html](../frontend/src/main/resources/templates/issues/list.html) | 必須 | 複数条件によるチケット検索・ページング一覧 |
| 8 | チケット起票・編集 | `/issues/new`, `/issues/{id}/edit` | [issues/form.html](../frontend/src/main/resources/templates/issues/form.html) | 必須 | チケットの新規起票・更新 |
| 9 | チケット詳細 | `/issues/{id}` | [issues/detail.html](../frontend/src/main/resources/templates/issues/detail.html) | 必須 | チケット詳細、関連チケット、ウォッチャー、履歴・コメント |
| 10 | 工数管理 | `/time-entries` | [time-entries/list.html](../frontend/src/main/resources/templates/time-entries/list.html) | 必須 | 工数検索、合計サマリー、工数記録の登録・削除 |
| 11 | ユーザー管理 | `/admin/users` | [admin/users.html](../frontend/src/main/resources/templates/admin/users.html) | 必須（管理者） | ユーザー一覧表示および他ユーザーのパスワード初期化 |
| 12 | テンプレート一覧・登録・編集 | `/issue-templates`, `/issue-templates/new`, `/issue-templates/{id}/edit` | [issue-templates/list.html](../frontend/src/main/resources/templates/issue-templates/list.html), [form.html](../frontend/src/main/resources/templates/issue-templates/form.html) | 必須 | チケットテンプレート（複数明細）の登録・編集・削除 |
| 13 | テンプレート一括チケット起票 | `/issues/bulk-new` | [issues/bulk-form.html](../frontend/src/main/resources/templates/issues/bulk-form.html) | 必須 | 選択テンプレートと共通条件からの一括チケット起票 |

---

## 2. 画面遷移図

```mermaid
flowchart LR
    Home["/ (ダッシュボード)"]
    Login["/login (ログイン)"]
    Register["/register (新規登録)"]
    PrjList["/projects (プロジェクト一覧)"]
    PrjForm["/projects/new, /edit"]
    PrjDetail["/projects/{id} (詳細)"]
    IssList["/issues (チケット一覧)"]
    IssForm["/issues/new, /edit"]
    IssDetail["/issues/{id} (詳細)"]
    Time["/time-entries (工数管理)"]

    Home --> Login
    Home --> Register
    Login --> Home
    Register --> Home
    Home --> PrjList
    Home --> IssList
    Home --> Time

    PrjList --> PrjForm
    PrjList --> PrjDetail
    PrjDetail --> PrjForm
    PrjDetail --> IssList
    PrjDetail --> IssForm

    IssList --> IssForm
    IssList --> IssDetail
    IssDetail --> IssForm
    Time --> IssDetail
```

※ 認証必須画面へ未ログインまたはセッション切れでアクセスした場合は、`/login` へリダイレクトされます。

---

## 3. 共通レイアウト構成

共通フラグメント（[layout.html](../frontend/src/main/resources/templates/fragments/layout.html)）およびスタイルシート（[style.css](../frontend/src/main/resources/static/css/style.css)）により全画面のレイアウトを統一しています。

```text
+-----------------------------------------------------------------------+
| [prj-mgr]  プロジェクト  チケット  工数管理      表示名 (@username) [ログアウト] |
+-----------------------------------------------------------------------+
| (フラッシュメッセージ領域: 成功アラート / エラーアラート)               |
+-----------------------------------------------------------------------+
|                                                                       |
|  メインコンテンツ領域 (max-width: 1120px 中央寄せ / カードベース)      |
|                                                                       |
+-----------------------------------------------------------------------+
```

- **未ログイン時のヘッダー右部**: `[ログイン]` `[新規登録]` ボタンを表示し、「プロジェクト」「チケット」「工数管理」のナビゲーションリンクは非表示。
- **ログイン時のヘッダー右部**: ログインユーザーの表示名・ユーザー名と `[ログアウト]` ボタンを表示。

---

## 4. 各画面レイアウト・項目定義

### 4.1 ダッシュボード (`/`)

- **上部カード**: システムタイトルとバックエンド API 接続状態バッジ（`UP` / `DOWN`）。未ログイン時はログイン・新規登録ボタンを表示。
- **2 カラムグリッド（ログイン時）**:
  - 左カード「プロジェクト一覧」: 新規作成ボタン、識別子・プロジェクト名（詳細リンク）・状態バッジの一覧表。
  - 右カード「最近のチケット」: 起票ボタン、最新 5 件のチケット ID・題名（詳細リンク）・ステータスバッジの一覧表。

### 4.2 ログイン (`/login`)・新規ユーザー登録 (`/register`)

- **ログイン**: 中央配置カード（最大幅 `480px`）。`ユーザー名`、`パスワード`、ログインボタン、新規登録リンク。
- **新規登録**: 中央配置カード（最大幅 `520px`）。`ユーザー名`（3〜64文字）、`メールアドレス`、`表示名`、`パスワード`（8文字以上）、登録ボタン、ログインリンク。

### 4.3 プロジェクト関連画面

#### プロジェクト一覧 (`/projects`)
- ヘッダー部に「新規プロジェクト作成」ボタン。
- 一覧テーブル列: `ID` / `識別子` / `プロジェクト名`（詳細画面へのリンク）/ `ステータス` / `公開` / `操作`（チケット一覧リンク、編集リンク）。

#### プロジェクト作成・編集 (`/projects/new`, `/projects/{id}/edit`)
- 入力項目: `プロジェクト名 *`、`識別子 *`、`親プロジェクト`（セレクト）、`ステータス`（`ACTIVE` / `ARCHIVED` / `CLOSED`）、`公開プロジェクトにする`（チェックボックス）、`概要・説明`。

#### プロジェクト詳細 (`/projects/{id}`)
- **概要カード**: プロジェクト名、識別子、ステータス、説明、操作ボタン群（`チケット一覧`、`チケット起票`、`編集`、`削除`）。
- **2 カラムグリッド**:
  - 左カード「バージョン（マイルストーン）」: バージョン名・期日・状態の一覧表 + 下部に「バージョン追加」フォーム（`バージョン名 *`、`期日`、`説明`）。
  - 右カード「メンバー管理」: ユーザー・ロールバッジ・削除ボタンの一覧表 + 下部に「メンバー追加・ロール変更」フォーム（`ユーザー` セレクト、`ロール` 複数チェックボックス）。

### 4.4 チケット関連画面

#### チケット一覧 (`/issues`)
- **絞り込み検索フォーム（横並び）**: `プロジェクト`、`トラッカー`、`ステータス`、`優先度`、`担当グループ`（`すべて` / `未設定` / 登録済みグループ）、`キーワード`（題名・説明）、`絞り込み` / `リセット` ボタン。
- **一覧テーブル列**: `#` / `プロジェクト` / `トラッカー` / `ステータス` / `優先度` / `題名`（詳細リンク）/ `担当者` / `期日` / `進捗`。
- **ページング**: 1 ページ 20 件表示、2 ページ以上の場合は「前へ / 次へ」リンクを表示。

#### チケット起票・編集 (`/issues/new`, `/issues/{id}/edit`)
- 2 カラムグリッドでマスタ項目（`プロジェクト *`、`トラッカー *`、`ステータス *`、`優先度 *`）を配置。
- `題名 *`、`説明`。
- 2 カラムグリッドでスケジュール・担当項目（`担当者（ユーザー）`、`担当グループ`、`対象バージョン`、`開始日`、`期日`、`予定工数`、`進捗率（%）`）を配置。
- 編集時のみ `更新コメント`（`notes`）入力欄を表示。

#### チケット詳細 (`/issues/{id}`)
- **メインカード**: トラッカー・ステータスバッジ、`#ID 題名`、プロジェクト・作成者、操作ボタン（`編集`、`一覧へ`、`削除`）、属性テーブル（優先度・担当者・開始日/期日・バージョン・予定工数・進捗率プログレスバー）、説明文。
- **2 カラムグリッド**:
  - 左カード「関連チケット」: 関連種別バッジ・対象チケットリンク・解除ボタン、関連追加フォーム（種別 `relates` / `blocks` / `duplicates` + チケット ID）。
  - 右カード「ウォッチャー」: ユーザー一覧・削除ボタン、ウォッチャー追加フォーム（ユーザーセレクト）。
- **下部カード「履歴・コメント」**: 時系列の変更履歴（更新者・日時・変更フィールド差分 `oldValue → newValue`・コメント本文）および「コメントを投稿」フォーム。

### 4.5 工数管理 (`/time-entries`)

- **一覧・集計カード**:
  - ヘッダー右部に `件数` と `合計時間` のサマリーバッジを表示。
  - 絞り込みフォーム: `プロジェクト`、`開始日`、`終了日`。
  - 一覧テーブル列: `作業日` / `プロジェクト` / `チケット`（詳細リンク）/ `作業者` / `作業分類` / `時間` / `メモ` / `操作`（削除ボタン）。
- **登録カード「工数記録を追加」**:
  - 2 カラムグリッドで入力項目を配置: `プロジェクト *`、`チケットID（任意）`、`作業分類 *`（開発 / 設計 / 調査 / レビュー / テスト）、`作業日 *`（デフォルト当日）、`作業時間 *`、`メモ`。

### 4.6 ユーザー管理 (`/admin/users`)

- **アクセス制御**: システム管理者（`admin`）のみヘッダーに「ユーザー管理」リンクを表示し、画面アクセスを許可。
- **一時パスワード表示カード**: 初期化実行直後に Flash 属性経由で `1 回限り` 表示（ページ再読み込み時は非表示）。
- **一覧テーブル列**: `ID` / `ユーザー名` / `表示名` / `メールアドレス` / `権限` / `状態` / `操作`（他の有効ユーザー行のみ「パスワード初期化」ボタンを表示）。

### 4.7 チケットテンプレート管理 (`/issue-templates`)・一括起票 (`/issues/bulk-new`)

- **テンプレート一覧 (`/issue-templates`)**: 適用プロジェクト絞り込み、テンプレート名・適用範囲（`全プロジェクト共通` / プロジェクト名）・明細数・状態・操作（`一括起票`、`編集`、`削除`）。
- **テンプレート登録・編集 (`/issue-templates/new`, `/issue-templates/{id}/edit`)**: テンプレート名、対象プロジェクト（空時は全プロジェクト共通）、説明、有効フラグ、および動的追加/削除可能な定型チケット明細（トラッカー・ステータス・優先度・題名・説明・予定工数）。
- **一括チケット起票 (`/issues/bulk-new`)**: 対象プロジェクト、利用可能な有効テンプレート、共通任意条件（対象バージョン、親チケット番号プレビュー、担当者ユーザー、担当グループ）、および作成結果（作成件数・各チケットリンク）。
