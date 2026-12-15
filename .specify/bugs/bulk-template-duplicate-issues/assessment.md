# Bug Assessment: チケットテンプレート一括登録時のチケット二重登録

- **Slug**: bulk-template-duplicate-issues
- **Created**: 2026-12-15
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> チケットテンプレートから一括登録時にチケットが二重に登録される

## Symptom

チケットテンプレートからの一括チケット起票画面（`/issues/bulk-new`）で「一括登録を実行」を送信した際、意図せず同一内容のチケット群が二重に登録されてしまう。本来は 1 回の起票操作につきテンプレート明細分のみ 1 回だけ登録され、連打・再送・戻る操作からの再送信によって重複作成されないことが期待される。

## Reproduction

1. ブラウザでチケットテンプレート一括起票画面（`GET /issues/bulk-new`）を開き、プロジェクト・テンプレート・必要な変数を入力する。
2. 「一括登録を実行」ボタンを素早く 2 回クリックする（ダブルクリック、またはバックエンドの一括 INSERT 応答待ち中の再クリック）、あるいはブラウザの「戻る」で前画面へ戻り再度「一括登録を実行」を押下する。
3. 同一の `POST /issues/bulk-new` リクエストが 2 回バックエンド（`POST /api/issue-templates/{id}/bulk-create`）へ送信され、テンプレート内の全明細チケットが 2 倍の件数でデータベースに作成される。

- [NEEDS CLARIFICATION: ボタンを 1 回だけクリックした場合にも毎回必ず 2 倍の件数が登録される再現ケースがある場合は、対象テンプレートの明細登録状態（重複明細の有無）やブラウザの開発者ツール Network タブで `POST /issues/bulk-new` の送信回数を確認する必要がある。]

## Suspected Code Paths

- `frontend/src/main/resources/templates/issues/bulk-form.html:31,118` — `<form th:action="@{/issues/bulk-new}" method="post">` および `<button type="submit">` に送信中ガード（二重送信抑止・送信ボタン無効化）が一切実装されていない。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java:254-334` — `bulkCreateForm`（`GET /issues/bulk-new`）および `bulkCreate`（`POST /issues/bulk-new`）にサーバー側のワンタイム送信トークン（Synchronizer Token）による重複送信検知・排他消費が存在せず、同一フォームの再送がそのまま `apiClient.bulkCreateIssues(...)` を再実行する。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java:201-322` — `bulkCreateIssues` 自体は 1 回の呼び出しにつき `targetItems` を 1 回だけループして `issueService.createIssue(...)` を実行しており、単一リクエスト内で二重生成するロジックバグは見当たらない（ただし冪等性キーによる重複リクエスト排除も持たないため、同一 POST が 2 回到達するとそのまま 2 回作成される）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java:28-55` — `execution.execute(request, body)` は 1 回のみの呼び出しであり、インターセプタ起因の二重送信ではないことを確認済み。

## Root Cause Hypothesis

チケットテンプレート一括起票は複数件のチケットを単一トランザクション内で順次 `INSERT` し、フロントエンドからバックエンド REST API 経由で同期応答を待つため、通常の単一操作よりも処理時間が長くなりやすい。しかし、(1) フロントエンド画面（`bulk-form.html`）にフォーム送信開始時の二重送信防止（送信中フラグ＋ボタン無効化）がなく、(2) フロントエンドコントローラ（`IssueController.bulkCreate`）にもサーバー側のワンタイム送信トークン（Synchronizer Token）による重複 POST 遮断が存在しないため、ボタンのダブルクリック・応答待ち中の再クリック・ブラウザバック後の再送信により `POST /issues/bulk-new` が複数回実行され、チケットが丸ごと二重登録される。**Confidence: high**（コード上に二重送信防止機構がクライアント・サーバー双方とも完全に欠落しているため）。

## Proposed Remediation

**Preferred**: クライアント側とサーバー側の 2 層（多層防御）で二重送信を確実に防止する。

1. **フロントエンド UI ガード（`bulk-form.html`）**:
   - 一括起票フォームに `submit` イベントハンドラを追加し、送信中フラグ（`isSubmitting`）が立っている間の再送信を `event.preventDefault()` で抑止する。
   - 初回送信時に送信ボタンを `disabled = true` にしてラベルを「登録中...」へ切り替え、応答待ち中の連打・ダブルクリックを視覚的かつ操作上ブロックする。
2. **フロントエンドサーバー側ワンタイム送信トークン（`IssueController.java` + `bulk-form.html`）**:
   - `GET /issues/bulk-new`（`bulkCreateForm`）でランダムなワンタイムトークン（UUID）を発行し、`HttpSession` 内の有効トークン集合（複数タブ併用時に互いを無効化しないよう上限付き `LinkedHashSet`、例：最大 10 件）へ保存するとともに、フォームの hidden input（`name="submissionToken"`）へ埋め込む。
   - `POST /issues/bulk-new`（`bulkCreate`）受信時に、セッション単位の排他ブロック内で `submissionToken` を**原子的に消費（削除）**する。トークンが未設定・無効・すでに消費済みの場合は `apiClient.bulkCreateIssues(...)` を呼ばずに「すでに一括登録が実行されたか、画面の有効期限が切れました。チケット一覧で登録結果をご確認ください。」等のエラー／案内メッセージを設定して `/issues/bulk-new` へリダイレクトする。

**Alternatives**:
- **フロントエンド JS のボタン無効化のみ**: 実装は最小だが、ブラウザの「戻る」からの再送信、Enter キー連打のタイミング競合、JS 無効環境やネットワーク再送を防げないため不十分。
- **バックエンド API へ `Idempotency-Key` ヘッダー＋DB テーブル永続化を追加**: 外部 API 直接呼び出しの冪等性まで保証できるが、DDL 追加や有効期限クリーンアップが必要となり変更範囲が大きい。Web 画面経由の二重登録対策としては、まずフロントエンド 2 層防御（UI ガード＋セッション Synchronizer Token）が最小変更かつ高効果。

**Files likely to change**:
- `frontend/src/main/resources/templates/issues/bulk-form.html`
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java`
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java`（または専用の二重送信防止テスト追加）
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueUnifiedAssigneeControllerTest.java`（既存 `/issues/bulk-new` POST テストへ `submissionToken` 引き渡し追従が必要な場合）

**Tests to add or update**:
- `GET /issues/bulk-new` が hidden input `submissionToken` をレンダリングし、セッションへトークンを保持することを検証するテスト。
- 同一 `submissionToken` で `POST /issues/bulk-new` を 2 回連続送信したとき、1 回目のみ `apiClient.bulkCreateIssues(...)` が呼ばれ、2 回目はバックエンドを呼び出さず警告メッセージ付きでリダイレクトされることを検証するテスト。
- 無効な `submissionToken` またはトークン欠損での `POST /issues/bulk-new` がバックエンドを呼び出さずに拒否されることを検証するテスト。
- 複数タブ想定（`GET /issues/bulk-new` を 2 回呼び出した後）でも、それぞれのトークンが 1 回ずつ正常に消費できることを検証するテスト。
- テンプレート HTML に送信中ガード（`submit` イベントでの二重送信抑止・ボタン無効化スクリプト）が含まれることを検証するテスト。

## Risks & Considerations

- **既存テストへの影響**: `POST /issues/bulk-new` を直接呼び出している既存 Frontend コントローラテスト（`IssueUnifiedAssigneeControllerTest`, `FrontendControllersTest` 等）が `submissionToken` を渡していない場合、必須検証にすると既存テストの追従修正が必要になる。
- **エラー再表示・再操作時の UX**: 1 回目の `POST /issues/bulk-new` 完了後は必ず `redirect:/issues/bulk-new`（PRG パターン）により新しい `GET /issues/bulk-new` が実行され新トークンが発行されるため、続けて別のテンプレート起票を行う通常操作は阻害されない。
- **バックエンド直叩き API の冪等性**: 本修正はフロントエンド Web 画面からの二重送信を防ぐものであり、REST API（`POST /api/issue-templates/{id}/bulk-create`）を直接 2 回叩いた場合の重複排除はスコープ外となる。

## Open Questions

- [NEEDS CLARIFICATION: もし「ボタンを 1 回だけ押したのに毎回必ず 2 倍登録される」現象であれば、修正前にブラウザの Network タブで `POST /issues/bulk-new` が 1 回か 2 回か、またテンプレート自体の明細数を確認してください。]
