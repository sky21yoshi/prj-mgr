package org.parfait.prjmgr.frontend;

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
import org.parfait.prjmgr.frontend.web.ActivityLabelHelper;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

/** Frontend の日英メッセージカタログ整合性・フォールバック・作業分類変換を検証するテスト。 */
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

    assertThat(resolver.get("no.such.frontend.key", Locale.JAPANESE))
        .isEqualTo("no.such.frontend.key");
    assertThat(resolver.get("no.such.frontend.key", Locale.ENGLISH))
        .isEqualTo("no.such.frontend.key");

    String jaTitle = resolver.get("auth.login.title", Locale.JAPANESE);
    String enTitle = resolver.get("auth.login.title", Locale.ENGLISH);
    String frTitle = resolver.get("auth.login.title", Locale.FRENCH);

    assertThat(jaTitle).isEqualTo("ログイン");
    assertThat(enTitle).isEqualTo("Log in");
    assertThat(frTitle).isEqualTo(jaTitle);
  }

  @Test
  void activityLabelHelperTranslatesFiveStandardValuesAndKeepsUnknownValues() {
    ActivityLabelHelper helper = ActivityLabelHelper.defaultInstance();

    assertThat(helper.label("開発", Locale.JAPANESE)).isEqualTo("開発");
    assertThat(helper.label("開発", Locale.ENGLISH)).isEqualTo("Development");
    assertThat(helper.label("設計", Locale.ENGLISH)).isEqualTo("Design");
    assertThat(helper.label("調査", Locale.ENGLISH)).isEqualTo("Research");
    assertThat(helper.label("レビュー", Locale.ENGLISH)).isEqualTo("Review");
    assertThat(helper.label("テスト", Locale.ENGLISH)).isEqualTo("Testing");
    assertThat(helper.label("カスタム作業", Locale.ENGLISH)).isEqualTo("カスタム作業");
    assertThat(helper.label(null, Locale.ENGLISH)).isEmpty();
  }

  @Test
  void dynamicParametersHandleNullSpecialCharsAndMissingEnFallback(@TempDir Path tempDir)
      throws IOException {
    MessageResolver resolver = MessageResolver.defaultInstance();

    // null や特殊文字（{, }, ', <script>）を含んでもフォーマット例外にならないこと
    assertThat(resolver.get("common.yearLabel", Locale.JAPANESE, 2026)).isEqualTo("2026年");
    assertThat(resolver.get("gantt.js.fmtYearMonth", Locale.ENGLISH, (Object) null, "12"))
        .contains("null");
    assertThat(resolver.get("gantt.js.fmtYearMonth", Locale.ENGLISH, "{0}'<b>test</b>", "12"))
        .contains("{0}'<b>test</b>");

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
