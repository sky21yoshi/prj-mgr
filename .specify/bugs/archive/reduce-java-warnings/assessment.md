# Bug Assessment: Java コンパイラ警告およびテスト実行時 JVM/Mockito 警告の削減

- **Slug**: `reduce-java-warnings`
- **Created**: `2026-12-24`
- **Source**: pasted text
- **Verdict**: `valid`
- **Severity**: `low`

## Report (verbatim or summarized)

> Javaの警告を減らす

## Symptom

1. `backend` / `frontend` の `mvn test` 実行時、Java 21 の動的エージェントロード制限および CDS（Class Data Sharing）に起因して、毎回 Mockito の自己アタッチ警告・JVM 動的エージェント警告・OpenJDK CDS 警告が出力される。
2. `backend/pom.xml` および `frontend/pom.xml` に `maven-compiler-plugin` の `-Xlint` 設定が未定義のため、`unchecked`・`deprecation`・`rawtypes`・`try`（リソースリーク）等のコンパイラ警告がビルド時に検出・抑止されない状態になっている。

## Reproduction

1. リポジトリルートで `cd frontend; mvn test`（または `cd backend; mvn test`）を実行する。
2. テスト起動ログに以下の警告が出力されることを確認する：
   - `Mockito is currently self-attaching to enable the inline-mock-maker. This will no longer work in future releases of the JDK.`
   - `WARNING: A Java agent has been loaded dynamically (.../byte-buddy-agent-1.17.5.jar)`
   - `OpenJDK 64-Bit Server VM warning: Sharing is only supported for boot loader classes because bootstrap classpath has been appended`
3. `backend/pom.xml` および `frontend/pom.xml` の `<build><plugins>` を確認し、`maven-compiler-plugin`（`-Xlint`）および `maven-surefire-plugin`（Mockito エージェント／`-Xshare:off`）が未設定であることを確認する。

## Suspected Code Paths

- `backend/pom.xml:75-125` — `<build><plugins>` に `maven-compiler-plugin`（`-Xlint`）および `maven-surefire-plugin`（JVM / Mockito エージェント引数）の明示設定が存在しない。
- `frontend/pom.xml:95-142` — 同様に `maven-compiler-plugin` および `maven-surefire-plugin` の明示設定が存在しない。
- `backend/src/main/java/**`, `backend/src/test/java/**`, `frontend/src/main/java/**`, `frontend/src/test/java/**` — `-Xlint` 有効化時に検出される潜在的なコンパイラ警告（`unchecked`, `deprecation`, `rawtypes`, `try`, `fallthrough`, `cast`, `static`, `overrides` 等）。

## Root Cause Hypothesis

Java 21 から動的エージェントロードに対する警告が既定で出力されるようになったにもかかわらず、両モジュールの `pom.xml` が Spring Boot 親 POM のデフォルト `maven-surefire-plugin` 設定をそのまま使用しているため、Mockito がテスト起動時に `byte-buddy-agent` を自己アタッチして複数の警告を発生させている。また `maven-compiler-plugin` に `-Xlint` オプションが設定されていないため、ビルドゲートとしてコンパイラ警告の早期検知・ゼロ維持が機能していない。（Confidence: **high**）

## Proposed Remediation

**Preferred**:

1. `backend/pom.xml` および `frontend/pom.xml` に以下を追加する：
   - `maven-compiler-plugin` へ `<showWarnings>true</showWarnings>` と `<compilerArgs>`（`-Xlint:all`, `-Xlint:-processing`, `-Xlint:-serial`, `-Xlint:-this-escape` 等、Spring/JPA エンティティ由来の不可避ノイズを除いた厳格な `-Xlint`）を設定する。
   - `maven-dependency-plugin`（`properties` ゴール）＋ `maven-surefire-plugin` へ `<argLine>@{argLine} -javaagent:${net.bytebuddy:byte-buddy-agent:jar} -Xshare:off</argLine>` を設定し、JaCoCo カバレッジ計測（`@{argLine}`）を維持しつつ Mockito self-attach 警告・JVM 動的エージェント警告・OpenJDK CDS 警告をすべて根本解消する。
2. `-Xlint` 有効化状態で `mvn clean test` を実行し、検出されたすべてのコンパイラ警告をソースコード側で修正する（型安全性改善・非推奨 API 置換・未使用コード除去等、やむを得ない場合のみ最小範囲で理由コメント付き `@SuppressWarnings`）。
3. 警告 0 件達成後、必要に応じ `-Werror` の追加を検討する（または CI ゲートとして警告 0 件を維持する）。

**Alternatives**:

- `-XX:+EnableDynamicAgentLoading` のみを `maven-surefire-plugin` に付与する簡易案：JVM 側の `WARNING: A Java agent has been loaded dynamically` は隠せるが、Mockito 自身の `self-attaching` 警告が残り、将来の JDK リリースで動作しなくなるリスクが残るため非推奨。

**Files likely to change**:

- `backend/pom.xml`
- `frontend/pom.xml`
- `-Xlint` 有効化により警告が検出された `backend/src/**`・`frontend/src/**` の該当 Java ファイル

**Tests to add or update**:

- 既存の Backend 全テスト（104 件）・Frontend 全テスト（109 件）が JaCoCo・Checkstyle・Spotless を含めてすべて成功することを確認する。
- `mvn clean test` の出力ログからコンパイラ警告・Mockito self-attach 警告・JVM 動的エージェント警告・OpenJDK CDS 警告が 0 件になったことを検証する。

## Risks & Considerations

- **JaCoCo との競合**: `maven-surefire-plugin` の `<argLine>` に `@{argLine}` を含め忘れると JaCoCo の `prepare-agent` が上書きされカバレッジ計測が動作しなくなるため、必ず `@{argLine}` を先頭に含める。
- **Spring / JPA 固有の `-Xlint` ノイズ**: Java 21 の `-Xlint:this-escape` や `-Xlint:serial` は例外クラスや継承構造で過剰反応しやすいため、実害のある警告を確実に拾いつつノイズを避ける組み合わせを選定する。
- **既存 API・動作への非破壊性**: 警告修正に伴うリファクタリングでは公開 API 契約・ビジネスロジックの挙動を変更しない。

## Open Questions

- コンパイラ警告をビルドエラーとして強制する（`-Werror` を有効化する）か、警告表示のみにとどめるかは `/speckit-bug-fix` 適用時に必要に応じて決定する。
