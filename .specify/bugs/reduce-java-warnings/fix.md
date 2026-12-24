# Bug Fix: Java コンパイラ警告およびテスト実行時 JVM/Mockito 警告の削減

- **Slug**: `reduce-java-warnings`
- **Fixed**: `2026-12-24`
- **Assessment**: `./assessment.md`
- **Status**: `applied`

## Summary

`backend/pom.xml` および `frontend/pom.xml` に `maven-compiler-plugin` の厳格な `-Xlint`＋`-Werror` 設定と、`maven-dependency-plugin`＋`maven-surefire-plugin` による Mockito エージェント事前ロード（`-javaagent:${net.bytebuddy:byte-buddy-agent:jar} -Xshare:off`）を追加しました。両モジュールでコンパイラ警告 0 件およびテスト実行時の Mockito / JVM / OpenJDK CDS 警告の完全消滅を確認しました。

## Changes

| File | Change | Notes |
| :--- | :--- | :--- |
| `backend/pom.xml` | modified | `maven-compiler-plugin`（`-Xlint:all,-processing,-serial,-this-escape,-Werror`）、`maven-dependency-plugin`（`properties`）、`maven-surefire-plugin`（`@{argLine} -javaagent:${net.bytebuddy:byte-buddy-agent:jar} -Xshare:off`）を追加 |
| `frontend/pom.xml` | modified | 同上のコンパイラ警告ゲートおよび Mockito エージェント・CDS 警告抑止設定を追加 |

## Diff Highlights

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <configuration>
    <showWarnings>true</showWarnings>
    <showDeprecation>true</showDeprecation>
    <compilerArgs>
      <arg>-Xlint:all</arg>
      <arg>-Xlint:-processing</arg>
      <arg>-Xlint:-serial</arg>
      <arg>-Xlint:-this-escape</arg>
      <arg>-Werror</arg>
    </compilerArgs>
  </configuration>
</plugin>
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-dependency-plugin</artifactId>
  <executions>
    <execution>
      <id>expose-dependency-properties</id>
      <goals>
        <goal>properties</goal>
      </goals>
    </execution>
  </executions>
</plugin>
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-surefire-plugin</artifactId>
  <configuration>
    <argLine>@{argLine} -javaagent:${net.bytebuddy:byte-buddy-agent:jar} -Xshare:off</argLine>
  </configuration>
</plugin>
```

## Tests Added or Updated

- 既存 Backend 全 104 テスト・Frontend 全 109 テストを実行し、新ビルド設定（`-Xlint` + `-Werror` + `-javaagent` + `@{argLine}` JaCoCo 併用）下での全合格と警告消滅を検証。

## Local Verification

- Commands run:
  - `cd backend; mvn clean test-compile` → 193 本体 / 38 テストファイル、`-Xlint` 警告 0 件、`BUILD SUCCESS`
  - `cd backend; mvn test checkstyle:check spotless:check` → 104/104 合格、JaCoCo 194 classes、Checkstyle 0 違反、Spotless 231 ファイル準拠、Mockito/JVM/CDS 警告 0 件、`BUILD SUCCESS`
  - `cd frontend; mvn clean test checkstyle:check spotless:check` → 34 本体 / 32 テストファイル `-Xlint` 警告 0 件、109/109 合格、JaCoCo 152 classes、Checkstyle 0 違反、Spotless 66 ファイル準拠、Mockito/JVM/CDS 警告 0 件、`BUILD SUCCESS`

## Deviations from Assessment

- `-Xlint:all,-processing,-serial,-this-escape` 有効化後の実測で Backend・Frontend ともに既存ソースのコンパイラ警告が 0 件であったため、Java ソースファイルの変更は不要となり、`assessment.md` の検討事項として記載していた `-Werror` を併せて有効化して再発防止を強化しました。

## Follow-ups

- `/speckit-bug-test slug=reduce-java-warnings` で独立検証を実施し、検証レポート（`verification.md`）を記録する。
