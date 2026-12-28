# Bug Verification: Java コンパイラ警告およびテスト実行時 JVM/Mockito 警告の削減

- **Slug**: `reduce-java-warnings`
- **Tested**: `2026-12-24`
- **Assessment**: `./assessment.md`
- **Fix**: `./fix.md`
- **Result**: `verified`

## Summary

Backend・Frontend 両モジュールでクリーンビルドおよび全テスト・Checkstyle・Spotless を実行し、元の症状（テスト実行時の Mockito 自己アタッチ警告・JVM 動的エージェント警告・OpenJDK CDS 警告および `-Xlint` 未適用）が完全に解消され、コンパイラ警告・テスト実行時対象警告ともに 0 件であることを確認しました。既存テスト（Backend 104 件・Frontend 109 件）および JaCoCo カバレッジ計測にも回帰はありません。

## Checks Performed

| Check | Command / Action | Result | Notes |
| :--- | :--- | :---: | :--- |
| Reproduction (post-fix: Backend) | `cd backend; mvn clean test checkstyle:check spotless:check` + 警告パターン抽出 | **pass** | `BACKEND_EXIT=0`, `WARNING_HITS=0`（`-Xlint`+`-Werror` 通過・Mockito/JVM/CDS 警告 0 件） |
| Reproduction (post-fix: Frontend) | `cd frontend; mvn clean test checkstyle:check spotless:check` + 警告パターン抽出 | **pass** | `FRONTEND_EXIT=0`, `WARNING_HITS=0`（`-Xlint`+`-Werror` 通過・Mockito/JVM/CDS 警告 0 件） |
| Regression suite (Backend) | `cd backend; mvn clean test` | **pass** | 104/104 合格、JaCoCo `194 classes` 解析正常 |
| Regression suite (Frontend) | `cd frontend; mvn clean test` | **pass** | 109/109 合格、JaCoCo `152 classes` 解析正常 |
| Lint / format | `mvn checkstyle:check spotless:check`（両モジュール） | **pass** | Checkstyle 違反 0 件、Spotless 準拠 |

## Output Excerpts

```text
[Backend]
BACKEND_EXIT=0
WARNING_HITS=0
[INFO] Tests run: 104, Failures: 0, Errors: 0, Skipped: 0
[INFO] Analyzed bundle 'prj-mgr-backend' with 194 classes
[INFO] You have 0 Checkstyle violations.
[INFO] BUILD SUCCESS

[Frontend]
FRONTEND_EXIT=0
WARNING_HITS=0
[INFO] Tests run: 109, Failures: 0, Errors: 0, Skipped: 0
[INFO] Analyzed bundle 'prj-mgr-frontend' with 152 classes
[INFO] You have 0 Checkstyle violations.
[INFO] BUILD SUCCESS
```

## Residual Risks

- `-Xlint:-serial` および `-Xlint:-this-escape` は Spring / JPA 環境の過剰ノイズ回避のため除外している。将来的にシリアライズ互換性やコンストラクタ内エスケープ検査を厳格化したい場合は個別見直しが可能。
- Frontend の `@WebMvcTest` 実行時に Spring Security の既定 `UserDetailsServiceAutoConfiguration` による開発用パスワード生成ログ（`Using generated security password`）は Spring Boot テスト起動時の仕様ログであり、Java コンパイラ／JVM 警告とは別系統。

## Recommendation

Close the bug — verified end-to-end across both `backend` and `frontend` modules with zero compiler warnings, zero Mockito/JVM/CDS warnings, and zero regressions.
