# Bug Fix: チケットテンプレート一括登録時のチケット二重登録

- **Slug**: bulk-template-duplicate-issues
- **Fixed**: 2026-12-15
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

チケットテンプレート一括起票画面（`/issues/bulk-new`）における二重送信起因のチケット二重登録（`logs/frontend/frontend.log`・`logs/backend/backend.log` で 0ms 差の並列 POST による 8 件重複作成を確認）を防ぐため、クライアント側の送信中ボタン無効化ガードと、フロントエンドサーバー側のワンタイム送信トークン（セッション単位の排他制御付き原子的消費）の 2 層防御を実装しました。

## Changes

| File | Change | Notes |
| :--- | :--- | :--- |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` | modified | `GET /issues/bulk-new` で上限 10 件の `LinkedHashSet` にワンタイムトークンを発行・保持し、`POST /issues/bulk-new` で `WebUtils.getSessionMutex(session)` 排他ロック下にトークンを原子的に消費。消費失敗時はバックエンドを呼ばずエラーメッセージ付きでリダイレクト |
| `frontend/src/main/resources/templates/issues/bulk-form.html` | modified | hidden input `submissionToken` を追加し、`submit` イベントでの二重送信抑止・送信ボタン無効化（「登録中...」表示）および bfcache 復元時（`pageshow`）のリロード処理を追加 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java` | modified | hidden input・送信ガード描画検証および二重送信・トークン欠損/不正・複数タブ併用テストを追加、既存 POST テストをトークン対応へ追従 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java` | modified | 既存 `/issues/bulk-new` POST テストへ `GET` で発行された `submissionToken` を引き渡すよう追従 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueUnifiedAssigneeControllerTest.java` | modified | 既存 `/issues/bulk-new` POST テストへセッション・パラメータの `submissionToken` を設定するよう追従 |

## Diff Highlights

- `IssueController.bulkCreate`:
  - `if (!consumeBulkSubmissionToken(session, submissionToken))` で未指定・無効・消費済みトークンを検知した場合、`apiClient.bulkCreateIssues(...)` を呼び出さず警告ログ＋フラッシュエラーメッセージ付きで `/issues/bulk-new` へリダイレクト。
  - `consumeBulkSubmissionToken` は `synchronized (WebUtils.getSessionMutex(session))` 内で `tokens.remove(normalized)` を実行するため、0ms 差で並列到達した 2 リクエスト目も確実に遮断される。
- `bulk-form.html`:
  - `initBulkSubmitGuard()` で送信中フラグ `isBulkSubmitting` を立てて 2 回目以降の `submit` を `event.preventDefault()` で抑止し、`#bulk-create-submit-btn` を `disabled = true`・文言「登録中...」へ変更。

## Tests Added or Updated

- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java::bulkCreateBlocksDuplicateSubmissionAndInvalidTokenWhileAllowingMultipleTabs` — 同一トークンの 2 回目送信・トークン未指定・不正トークンでバックエンドが呼ばれないこと、および 2 タブ同時オープン時の各トークンが 1 回ずつ正常消費できることを検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java::bulkNewFormSupportsMultilineDescriptionVariablesAndPreservesNewlinesOnSubmit` — `name="submissionToken"`、`initBulkSubmitGuard`、`id="bulk-create-submit-btn"` の描画および正規トークン送信を検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java::templateBulkCreateFlow` — `GET` で発行された `submissionToken` を使った一括起票フローへ追従
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueUnifiedAssigneeControllerTest.java::bulkCreateParsesUnifiedCommonAndItemAssignees` — セッション管理トークン付きでの担当者解析テストへ追従

## Local Verification

- Commands run: `mvn -f frontend/pom.xml clean spotless:apply test checkstyle:check spotless:check` → **BUILD SUCCESS**（Tests run: 61, Failures: 0, Errors: 0, Skipped: 0 / Checkstyle: 0 violations / Spotless: clean）
- Manual checks: 実運用ログ（`logs/frontend/frontend.log:L127-L140`, `logs/backend/backend.log:L375-L398`）で発生していた 0ms 差並列送信パターンに対し、サーバー側セッションロック下での原子的トークン消費により 2 本目が確実にブロックされる設計であることを確認。

## Deviations from Assessment

- `FrontendControllersTest.java` も既存テスト内で `POST /issues/bulk-new` を呼び出していたため、`assessment.md` の変更候補リストに加えて追従更新を実施した。

## Follow-ups

- `/speckit-bug-test slug=bulk-template-duplicate-issues` による最終検証レポートの作成。
- 必要に応じて、単一チケット起票（`/issues/new`）や一括編集（`/issues/bulk-edit`）等の他フォームにも同様の送信中ボタン無効化ガードを展開する。
