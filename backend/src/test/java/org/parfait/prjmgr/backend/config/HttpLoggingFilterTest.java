package org.parfait.prjmgr.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** {@link HttpLoggingFilter} の機密情報マスキングおよびバイナリ除外動作を検証する単体テスト。 */
class HttpLoggingFilterTest {

  @Test
  void masksSensitiveJsonFieldsWhileKeepingNonSensitiveFields() {
    String passwordChangeJson =
        "{\"currentPassword\":\"OldPass!123\",\"newPassword\":\"NewPass!456\"}";
    String maskedPassword =
        HttpLoggingFilter.extractPayload(
            passwordChangeJson.getBytes(StandardCharsets.UTF_8),
            "/api/users/me/password",
            "application/json");
    assertThat(maskedPassword).doesNotContain("OldPass!123").doesNotContain("NewPass!456");
    assertThat(maskedPassword).contains("\"currentPassword\":\"***\"");
    assertThat(maskedPassword).contains("\"newPassword\":\"***\"");

    String repoJson =
        "{\"owner\":\"octocat\",\"accessToken\":\"ghp_Secret123\","
            + "\"webhookSecret\":\"whsec_999\",\"webhookPath\":\"/webhooks/github/wh-secret-token-123\","
            + "\"note\":\"path=/webhooks/github/raw-token-999\",\"hasAccessToken\":true}";
    String maskedRepo =
        HttpLoggingFilter.extractPayload(
            repoJson.getBytes(StandardCharsets.UTF_8),
            "/api/projects/1/repository",
            "application/json");
    assertThat(maskedRepo)
        .doesNotContain("ghp_Secret123")
        .doesNotContain("whsec_999")
        .doesNotContain("wh-secret-token-123")
        .doesNotContain("raw-token-999");
    assertThat(maskedRepo).contains("\"owner\":\"octocat\"");
    assertThat(maskedRepo).contains("\"hasAccessToken\":true");
    assertThat(maskedRepo).contains("\"accessToken\":\"***\"");
    assertThat(maskedRepo).contains("\"webhookSecret\":\"***\"");
    assertThat(maskedRepo).contains("\"webhookPath\":\"***\"");
    assertThat(maskedRepo).contains("/webhooks/github/***");
  }

  @Test
  void omitsBinaryPathsAndNonTextContentTypes() {
    byte[] binary = new byte[] {1, 2, 3, 4};
    assertThat(
            HttpLoggingFilter.extractPayload(
                binary, "/api/issues/1/attachments/2/download", "application/pdf"))
        .isEqualTo("<binary omitted>");
    assertThat(
            HttpLoggingFilter.extractPayload(
                binary, "/api/issues/export", "text/csv;charset=UTF-8"))
        .isEqualTo("<binary omitted>");
    assertThat(
            HttpLoggingFilter.extractPayload(
                binary, "/api/issues/1/attachments", "multipart/form-data; boundary=abc"))
        .isEqualTo("<binary omitted>");
    assertThat(
            HttpLoggingFilter.extractPayload(binary, "/api/projects", "application/octet-stream"))
        .isEqualTo("<binary omitted>");
  }
}
