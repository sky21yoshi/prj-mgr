package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

/** Backend の日英メッセージカタログ整合性および未定義キーフォールバックを検証するテスト。 */
class MessageCatalogConsistencyTest {

  private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\d+(?:,[^}]+)?}");

  @Test
  void jaAndEnCatalogsHaveMatchingKeysNonEmptyValuesAndPlaceholders() throws IOException {
    Properties ja = loadProperties("messages.properties");
    Properties en = loadProperties("messages_en.properties");

    assertThat(ja.stringPropertyNames()).isNotEmpty();
    assertThat(en.stringPropertyNames()).isEqualTo(ja.stringPropertyNames());

    for (String key : ja.stringPropertyNames()) {
      String jaVal = ja.getProperty(key);
      String enVal = en.getProperty(key);
      assertThat(jaVal).as("ja value for key=%s", key).isNotBlank();
      assertThat(enVal).as("en value for key=%s", key).isNotBlank();

      Set<String> jaPlaceholders = extractPlaceholders(jaVal);
      Set<String> enPlaceholders = extractPlaceholders(enVal);
      assertThat(enPlaceholders).as("placeholders for key=%s", key).isEqualTo(jaPlaceholders);
    }
  }

  @Test
  void undefinedKeyFallsBackToKeyNameAndUnsupportedLocaleDefaultsToJapanese() {
    MessageResolver resolver = MessageResolver.defaultInstance();

    assertThat(resolver.get("no.such.message.key", Locale.JAPANESE))
        .isEqualTo("no.such.message.key");
    assertThat(resolver.get("no.such.message.key", Locale.ENGLISH))
        .isEqualTo("no.such.message.key");

    String jaBadCreds = resolver.get("error.auth.badCredentials", Locale.JAPANESE);
    String enBadCreds = resolver.get("error.auth.badCredentials", Locale.ENGLISH);
    String frBadCreds = resolver.get("error.auth.badCredentials", Locale.FRENCH);

    assertThat(jaBadCreds).isNotEqualTo(enBadCreds);
    assertThat(frBadCreds).isEqualTo(jaBadCreds);
  }

  @Test
  void dynamicParametersHandleNullSpecialCharsLargeIdsAndMissingEnFallback(@TempDir Path tempDir)
      throws IOException {
    MessageResolver resolver = MessageResolver.defaultInstance();

    // 1,000 以上の数値 ID でもカンマ区切りにならずそのまま埋め込まれること
    assertThat(resolver.get("issue.error.notFound", Locale.JAPANESE, 12345L))
        .isEqualTo("チケットが見つかりません: 12345");
    assertThat(resolver.get("issue.error.notFound", Locale.ENGLISH, 12345L))
        .isEqualTo("Issue not found: 12345");

    // null や特殊文字（{, }, ', <script>）を含んでもフォーマット例外にならず安全に埋め込まれること
    assertThat(resolver.get("error.request.invalidSort", Locale.JAPANESE, (Object) null))
        .contains("null");
    assertThat(resolver.get("error.request.invalidSort", Locale.ENGLISH, "{0}'<script>alert(1)"))
        .contains("{0}'<script>alert(1)");

    // 英語カタログにキーが欠落している場合は既定（日本語 messages.properties）へフォールバックすること
    Files.writeString(
        tempDir.resolve("fallback_messages.properties"),
        "only.in.ja=日本語フォールバック\n",
        StandardCharsets.UTF_8);
    Files.writeString(
        tempDir.resolve("fallback_messages_en.properties"),
        "other.key=English Only\n",
        StandardCharsets.UTF_8);
    ReloadableResourceBundleMessageSource bundle = new ReloadableResourceBundleMessageSource();
    bundle.setBasename(tempDir.resolve("fallback_messages").toUri().toString());
    bundle.setDefaultEncoding("UTF-8");
    bundle.setFallbackToSystemLocale(false);
    bundle.setUseCodeAsDefaultMessage(true);
    MessageResolver fallbackResolver = MessageResolver.of(bundle);
    assertThat(fallbackResolver.get("only.in.ja", Locale.ENGLISH)).isEqualTo("日本語フォールバック");
  }

  private Properties loadProperties(String resourceName) throws IOException {
    Properties props = new Properties();
    try (InputStream is = getClass().getClassLoader().getResourceAsStream(resourceName)) {
      assertThat(is).as("resource %s must exist", resourceName).isNotNull();
      try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
        props.load(reader);
      }
    }
    return props;
  }

  private Set<String> extractPlaceholders(String value) {
    Set<String> result = new TreeSet<>();
    Matcher matcher = PLACEHOLDER_PATTERN.matcher(value);
    while (matcher.find()) {
      result.add(matcher.group());
    }
    return result;
  }
}
