# UML 設計図（実装済み機能）

対象システム: `prj-mgr`  
対象範囲: 実装済みおよび一部実装済みの現行機能（`docs/99_implement.md` 準拠）  
記法: Mermaid

---

## 1. ユースケース図

システムを利用するアクター（未認証ユーザー、一般ユーザー、システム管理者）と、実装済みユースケースの対応を示します。

```mermaid
flowchart LR
  Guest["未認証ユーザー"]
  Member["一般ユーザー\n(プロジェクトメンバー)"]
  Admin["システム管理者"]

  subgraph System["prj-mgr システム"]
    direction TB

    subgraph AuthUC["認証・ダッシュボード"]
      UC_Reg["ユーザー登録"]
      UC_Login["ログイン / ログアウト"]
      UC_Dash["ダッシュボード閲覧\n(プロジェクト・最近チケット)"]
      UC_Profile["ユーザー情報・パスワード変更\n(自己降格 / 下位ロール追加)"]
    end

    subgraph ProjectUC["プロジェクト管理"]
      UC_ProjView["プロジェクト閲覧\n(一覧 / 詳細)"]
      UC_ProjEdit["プロジェクト作成・編集・削除"]
      UC_Member["メンバー / ロール管理"]
      UC_Version["バージョン管理"]
    end

    subgraph IssueUC["チケット管理"]
      UC_IssueSearch["チケット検索・フィルタ"]
      UC_IssueCrud["チケット起票・編集・削除\n(親子・関連・ウォッチャー)"]
      UC_IssueBulkCsv["チケット一括編集・\nCSVエクスポート／インポート"]
      UC_Journal["コメント・変更履歴記録"]
    end

    subgraph TemplateUC["テンプレート管理"]
      UC_TplCrud["テンプレート管理\n(一覧・作成・編集・削除)"]
      UC_Bulk["テンプレートからの\nチケット一括起票"]
    end

    subgraph TimeUC["工数管理"]
      UC_TimeCrud["作業時間記録・削除"]
      UC_TimeSum["工数一覧・合計集計閲覧"]
    end

    subgraph AdminUC["管理者機能"]
      UC_UserList["ユーザー一覧閲覧"]
      UC_PwReset["パスワード初期化"]
    end
  end

  Guest --> UC_Reg
  Guest --> UC_Login

  Member --> UC_Login
  Member --> UC_Dash
  Member --> UC_Profile
  Member --> UC_ProjView
  Member --> UC_ProjEdit
  Member --> UC_Member
  Member --> UC_Version
  Member --> UC_IssueSearch
  Member --> UC_IssueCrud
  Member --> UC_IssueBulkCsv
  Member --> UC_Journal
  Member --> UC_TplCrud
  Member --> UC_Bulk
  Member --> UC_TimeCrud
  Member --> UC_TimeSum

  Admin --> Member
  Admin --> UC_UserList
  Admin --> UC_PwReset
```

> **補足**: グループ作成・メンバー追加（`/api/groups`）は Backend REST API として実装済みです（Frontend 画面は未実装）。

---

## 2. アクティビティ図

### 2.1 チケット起票〜対応・工数記録フロー

```mermaid
flowchart TD
  Start(["開始"]) --> Login["ログイン"]
  Login --> SelectMode{"起票方法を選択"}

  SelectMode -- "通常起票" --> InputSingle["プロジェクト・トラッカー・題名・\n担当者・期日・予定工数等を入力"]
  InputSingle --> HasParent{"親チケットを指定?"}
  HasParent -- "はい" --> PreviewParent["親チケットID入力時に\n題名プレビューを取得・確認"]
  PreviewParent --> CreateSingle["チケット登録"]
  HasParent -- "いいえ" --> CreateSingle

  SelectMode -- "テンプレート一括起票" --> SelectTpl["プロジェクトと\nテンプレートを選択"]
  SelectTpl --> OptionalParent["共通親チケットIDを指定\n(題名プレビュー確認)"]
  OptionalParent --> CreateBulk["複数チケット一括登録"]

  CreateSingle --> WorkLoop["チケット対応・進捗更新"]
  CreateBulk --> WorkLoop

  WorkLoop --> Action{"実施操作"}
  Action -- "状態・進捗更新 / コメント" --> UpdateIssue["チケット更新・変更履歴\n(issue_journals) 自動記録"]
  Action -- "関連・ウォッチャー設定" --> UpdateRel["関連チケット / ウォッチャー\n追加・削除"]
  Action -- "工数記録" --> LogTime["作業時間・作業分類・作業日を登録"]

  UpdateIssue --> CheckDone{"完了?"}
  UpdateRel --> CheckDone
  LogTime --> CheckDone

  CheckDone -- "いいえ" --> WorkLoop
  CheckDone -- "はい" --> End(["終了"])
```

### 2.2 リクエスト認証・認可フロー

```mermaid
flowchart TD
  Req(["画面 / API リクエスト"]) --> HasSession{"Frontend セッションに\nJWT トークンあり?"}
  HasSession -- "いいえ" --> RedirectLogin["/login へリダイレクト"]
  RedirectLogin --> EndFail(["終了"])

  HasSession -- "はい" --> CallBackend["Backend API へ\nAuthorization: Bearer JWT 付きで送信"]
  CallBackend --> ValidJwt{"JWT 署名・期限は有効?"}
  ValidJwt -- "いいえ (401)" --> ClearSession["セッション破棄し\n/login へリダイレクト"]
  ClearSession --> EndFail

  ValidJwt -- "はい" --> NeedPerm{"ロール / 管理者権限が\n必要な操作?"}
  NeedPerm -- "不要 (公開閲覧など)" --> Exec["ビジネスロジック実行"]
  NeedPerm -- "必要" --> IsAdmin{"is_admin == true ?"}
  IsAdmin -- "はい" --> Exec
  IsAdmin -- "いいえ" --> CheckRole{"ProjectMember の Role に\n対象 permission が含まれる?"}
  CheckRole -- "はい" --> Exec
  CheckRole -- "いいえ (403)" --> Denied["AccessDeniedException\n(403 Forbidden)"]
  Denied --> EndFail

  Exec --> EndOk(["レスポンス返却"])
```

---

## 3. シーケンス図

### 3.1 ログイン認証とダッシュボード表示

```mermaid
sequenceDiagram
  autonumber
  actor User as ユーザー
  participant FE_Auth as Frontend AuthController
  participant FE_Home as Frontend HomeController
  participant API_Client as BackendApiClient
  participant BE_Auth as Backend AuthController
  participant AuthSvc as AuthService
  participant JWT as JwtTokenProvider
  participant DB as PostgreSQL

  User->>FE_Auth: POST /login (username, password)
  FE_Auth->>API_Client: login(username, password)
  API_Client->>BE_Auth: POST /api/auth/login
  BE_Auth->>AuthSvc: login(LoginRequest)
  AuthSvc->>DB: ユーザー検索 & パスワード照合
  DB-->>AuthSvc: User エンティティ
  AuthSvc->>JWT: generateToken(user)
  JWT-->>AuthSvc: JWT アクセストークン
  AuthSvc-->>BE_Auth: AuthResponse (accessToken, user)
  BE_Auth-->>API_Client: 200 OK (AuthResponse)
  API_Client-->>FE_Auth: AuthResponse
  FE_Auth->>FE_Auth: HttpSession に token と currentUser を保存
  FE_Auth-->>User: 302 Redirect -> /

  User->>FE_Home: GET /
  FE_Home->>API_Client: listProjects(token) / searchIssues(token)
  API_Client->>DB: Backend API 経由でプロジェクト・最近チケット取得
  FE_Home-->>User: 200 OK (ダッシュボード HTML)
```

### 3.2 テンプレートからの一括起票（親チケットプレビュー含む）

```mermaid
sequenceDiagram
  autonumber
  actor User as ユーザー
  participant Browser as ブラウザ (JS)
  participant FE_Issue as Frontend IssueController
  participant API_Client as BackendApiClient
  participant BE_Issue as Backend IssueController
  participant BE_Tpl as Backend IssueTemplateController
  participant Authz as AuthorizationService
  participant TplSvc as IssueTemplateService
  participant DB as PostgreSQL

  Note over User,DB: 親チケット番号入力時の題名プレビュー
  User->>Browser: 親チケットIDを入力
  Browser->>FE_Issue: GET /issues/{id}/summary
  FE_Issue->>API_Client: getIssue(token, id)
  API_Client->>BE_Issue: GET /api/issues/{id}
  BE_Issue->>Authz: requireProjectView(project, userId)
  BE_Issue-->>API_Client: IssueResponse
  API_Client-->>FE_Issue: IssueDto
  FE_Issue-->>Browser: JSON (id, subject, projectId)

  Note over User,DB: テンプレート一括起票の実行（個別調整・変数展開・親子セット対応）
  User->>FE_Issue: POST /issues/bulk-new (templateId, projectId, createParentChildSet, variables, items)
  FE_Issue->>API_Client: bulkCreateIssues(token, templateId, request)
  API_Client->>BE_Tpl: POST /api/issue-templates/{id}/bulk-create
  BE_Tpl->>TplSvc: bulkCreateIssues(templateId, request, userId)
  TplSvc->>Authz: requireProjectPermission(projectId, userId, "ISSUE_CREATE")
  Authz->>DB: メンバー・ロール権限確認
  TplSvc->>DB: 明細フィルタ・変数置換・親チケット連鎖設定 & Issue 一括 INSERT
  DB-->>TplSvc: 作成済み Issue リスト
  TplSvc-->>BE_Tpl: BulkIssueCreateResponse
  BE_Tpl-->>API_Client: 201 Created
  API_Client-->>FE_Issue: BulkIssueCreateResponse
  FE_Issue-->>User: 一括登録結果画面 (bulk-form.html)
```

---

## 4. クラス図（ドメインエンティティ）

実装済みの主要エンティティクラスと関連を示します。

```mermaid
classDiagram
  class User {
    +Long id
    +String username
    +String email
    +String displayName
    +boolean admin
    +boolean active
    +String language
  }

  class UserGroup {
    +Long id
    +String name
  }

  class UserGroupMember {
    +UserGroupMemberId id
  }

  class Role {
    +Long id
    +String name
    +int position
    +List~String~ permissions
  }

  class Project {
    +Long id
    +String identifier
    +String name
    +String description
    +String status
    +boolean publicProject
  }

  class ProjectMember {
    +Long id
  }

  class Version {
    +Long id
    +String name
    +String description
    +LocalDate effectiveDate
    +String status
  }

  class Tracker {
    +Long id
    +String name
    +int position
  }

  class IssueStatus {
    +Long id
    +String name
    +boolean closed
    +int position
  }

  class Priority {
    +Long id
    +String name
    +int position
  }

  class Issue {
    +Long id
    +String subject
    +String description
    +LocalDate startDate
    +LocalDate dueDate
    +BigDecimal estimatedHours
    +short doneRatio
  }

  class IssueJournal {
    +Long id
    +String notes
    +String details
    +OffsetDateTime createdAt
  }

  class IssueRelation {
    +Long id
    +String relationType
  }

  class IssueWatcher {
    +IssueWatcherId id
  }

  class TimeEntry {
    +Long id
    +String activityName
    +LocalDate spentOn
    +BigDecimal hours
    +String comments
  }

  class IssueTemplate {
    +Long id
    +String name
    +String description
    +boolean active
    +replaceItems(newItems) void
  }

  class IssueTemplateItem {
    +Long id
    +int displayOrder
    +String subject
    +String description
    +BigDecimal estimatedHours
  }

  Project "0..1" <-- "0..*" Project : parent
  Project "1" <-- "0..*" ProjectMember : project
  User "1" <-- "0..*" ProjectMember : user
  ProjectMember "0..*" --> "0..*" Role : roles
  Project "1" <-- "0..*" Version : project

  UserGroup "1" <-- "0..*" UserGroupMember : group
  User "1" <-- "0..*" UserGroupMember : user

  Project "1" <-- "0..*" Issue : project
  Issue "0..1" <-- "0..*" Issue : parent
  Tracker "1" <-- "0..*" Issue : tracker
  IssueStatus "1" <-- "0..*" Issue : status
  Priority "1" <-- "0..*" Issue : priority
  Version "0..1" <-- "0..*" Issue : version
  User "1" <-- "0..*" Issue : author
  User "0..1" <-- "0..*" Issue : assignee
  UserGroup "0..1" <-- "0..*" Issue : assigneeGroup

  Issue "1" <-- "0..*" IssueJournal : issue
  User "1" <-- "0..*" IssueJournal : user
  Issue "1" <-- "0..*" IssueRelation : issueFrom
  Issue "1" <-- "0..*" IssueRelation : issueTo
  Issue "1" <-- "0..*" IssueWatcher : issue
  User "1" <-- "0..*" IssueWatcher : user

  Project "1" <-- "0..*" TimeEntry : project
  Issue "0..1" <-- "0..*" TimeEntry : issue
  User "1" <-- "0..*" TimeEntry : user

  Project "0..1" <-- "0..*" IssueTemplate : project
  User "1" <-- "0..*" IssueTemplate : createdBy
  IssueTemplate "1" *-- "0..*" IssueTemplateItem : items
  Tracker "1" <-- "0..*" IssueTemplateItem : tracker
  IssueStatus "1" <-- "0..*" IssueTemplateItem : status
  Priority "1" <-- "0..*" IssueTemplateItem : priority
```

---

## 5. コンポーネント図

Docker Compose 上で稼働する Frontend・Backend・PostgreSQL の 3 層コンポーネント構成を示します。

```mermaid
flowchart TB
  Browser["Web ブラウザ"]
  RestClient["外部 REST クライアント"]

  subgraph FrontendContainer["frontend コンテナ (Spring Boot + Thymeleaf)"]
    FE_Sec["FrontendSecurityConfig\nSessionAuthHelper"]
    FE_Views["Thymeleaf Templates\n(index / projects / issues / gantt / calendar / kanban /\nactivities / news / search / wiki / issue-templates / time-entries / profile / admin)"]
    FE_Ctrl["Frontend Controllers\n(Home / Auth / Profile / Project / Issue / Gantt / Calendar / Kanban /\nActivity / News / GlobalSearch / Wiki / Roadmap / IssueTemplate / TimeEntry / Admin* / MarkdownPreview)"]
    FE_Svc["Frontend Services\n(MarkdownRenderer: commonmark + jsoup / SearchHighlightHelper)"]
    FE_Client["BackendApiClient\n(RestClient + LoggingInterceptor)"]

    FE_Views <--> FE_Ctrl
    FE_Ctrl --> FE_Sec
    FE_Ctrl --> FE_Svc
    FE_Ctrl --> FE_Client
  end

  subgraph BackendContainer["backend コンテナ (Spring Boot REST API)"]
    BE_Sec["SecurityConfig\nJwtAuthenticationFilter\nJwtTokenProvider"]
    BE_Ctrl["REST Controllers\n(Auth / Health / Master / User / Project / Issue /\nGantt / Calendar / Kanban / Activity / News / GlobalSearch / Wiki / Roadmap / Holiday / IssueTemplate / TimeEntry)"]
    BE_Svc["Business Services\n(Auth / Authorization / Master / User / Project / Issue /\nGantt / Calendar / Kanban / Activity / News / GlobalSearch / Wiki / Roadmap / Holiday / IssueTemplate / TimeEntry)"]
    BE_Repo["JPA Repositories\n(Spring Data JPA)"]

    BE_Sec --> BE_Ctrl
    BE_Ctrl --> BE_Svc
    BE_Svc --> BE_Repo
  end

  subgraph DBContainer["db コンテナ (PostgreSQL 18)"]
    PG[("prjmgr DB\n22 テーブル (news / news_comments 含む)")]
  end

  Browser -- "HTTP / HTML" --> FE_Ctrl
  RestClient -- "HTTPS/HTTP + Bearer JWT" --> BE_Sec
  FE_Client -- "REST API (JSON + Bearer JWT)" --> BE_Sec
  BE_Repo -- "JDBC / JPA" --> PG
```
