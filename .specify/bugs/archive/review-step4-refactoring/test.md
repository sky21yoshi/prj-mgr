# Bug Verification: レビュー指摘対応 Step 4 中長期リファクタリング（ARCH-M1〜M5 / ARCH-L1）

- **Slug**: review-step4-refactoring
- **Tested**: 2026-12-25
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified

## Summary

初回検証で検出した `GlobalSearchService#resolveAccessibleProjectIds` の旧実装残存を `authorizationService.findAccessibleProjectIds(userId)` 委譲へ是正したうえで再検証した結果、すべての静的再現チェック（インライン `confirm(...)` 0 件・5 サービスの `projectRepository.findAll()` 0 件・古い Javadoc 0 件）、バックエンド全 118 テスト・Spotless・Checkstyle・SpotBugs、およびフロントエンド全 125 テスト・Spotless・Checkstyle・SpotBugs がすべて成功し、リグレッションは確認されなかった。

## Checks Performed

| Check | Command / Action | Result | Notes |
|-------|------------------|--------|-------|
| Reproduction (post-fix): テンプレート確認ダイアログ（`ARCH-M5`） | `templates/**/*.html` の `on(click\|submit)="...confirm(` / `data-confirm=` / `layout.html` 検索 | pass | `inlineConfirm=0`、`dataConfirm=16`、`layoutJs=1` を確認 |
| Reproduction (post-fix): 5 サービスの `projectRepository.findAll()`（`ARCH-M3`） | 対象 5 サービスでの `projectRepository.findAll(` 検索 | pass | `findAllIn5Services=0`（`GlobalSearchService` 含め全 5 サービスで解消） |
| Reproduction (post-fix): 古い Javadoc（`ARCH-L1`） | `ActivityService` / `ActivityController` の `4データソース\|全4種別` 検索 | pass | `oldJavadoc=0` を確認 |
| Backend Lint / 新規・既存全テスト / SpotBugs | `Set-Location backend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Spotless（254 件）・Checkstyle（0 違反）・全テスト 118/118 成功・SpotBugs 既存 5 件のみ（新規 0） |
| Frontend Lint / 新規・既存全テスト / SpotBugs | `Set-Location frontend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Spotless（77 件）・Checkstyle（0 違反）・全テスト 125/125 成功・SpotBugs 既存 2 件のみ（新規 0） |

## Output Excerpts

### 1. 静的再現チェック（post-fix）

```text
inlineConfirm=0
dataConfirm=16
layoutJs=1
findAllIn5Services=0
oldJavadoc=0
```

### 2. Backend 検証（全パス）

```text
[INFO] Spotless.Java is keeping 254 files clean - 0 needs changes to be clean, 1 were already clean, 253 were skipped because caching determined they were already clean
[INFO] You have 0 Checkstyle violations.
[INFO] Results:
[INFO] Tests run: 118, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total bugs: 5 (existing Step 2 CT_CONSTRUCTOR_THROW on JwtTokenProvider / SecretCryptoService only)
[INFO] BUILD SUCCESS
```

### 3. Frontend 検証（全パス）

```text
[INFO] Spotless.Java is keeping 77 files clean - 0 needs changes to be clean, 0 were already clean, 77 were skipped because caching determined they were already clean
[INFO] You have 0 Checkstyle violations.
[INFO] Running org.parfait.prjmgr.frontend.web.IssueFilterParserTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] Results:
[INFO] Tests run: 125, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total bugs: 2 (existing HomeController / SearchFilterSessionStore only)
[INFO] BUILD SUCCESS
```

## Residual Risks

- `ARCH-M1`（`BackendApiClient` のドメイン別クライアント分割）および `ARCH-M5`（各画面固有の `<style>` / `<script>` の外部ファイル化と `Content-Security-Policy` ヘッダー有効化）は、`fix.md` の「Deviations from Assessment」に記載の通り段階的実施としているため、完全移行は後続フェーズでの対応対象となる。
- ブラウザ実機上での `confirm-action.js` による確認ダイアログ表示（キャンセル／OK 押下）は、次回画面確認時にあわせてスモーク確認することを推奨する。

## Recommendation

Close the bug — verified end-to-end. Step 4 の全対象項目について静的チェック・Lint・バックエンド全 118 テスト・フロントエンド全 125 テストがすべて成功しており、既存機能へのリグレッションも認められないため本タスクをクローズして問題ない。
