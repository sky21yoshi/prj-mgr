package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.security.JwtTokenProvider;
import org.parfait.prjmgr.backend.service.CommitMessageParser;
import org.parfait.prjmgr.backend.service.CommitMessageParser.ParseResult;
import org.parfait.prjmgr.backend.service.SecretCryptoService;
import org.springframework.mock.env.MockEnvironment;

/** {@link SecretCryptoService} および {@link CommitMessageParser} の単体テスト。 */
class SecretCryptoAndCommitParserTest {

  private final SecretCryptoService cryptoService =
      new SecretCryptoService("unit-test-crypto-secret-key-123456", "fallback-jwt-secret");
  private final CommitMessageParser parser = new CommitMessageParser();

  @Test
  void encryptDecryptRoundTripProducesDifferentCiphertextsPerIv() {
    String pat = "ghp_ExampleSecretToken1234567890";
    String enc1 = cryptoService.encrypt(pat);
    String enc2 = cryptoService.encrypt(pat);

    assertThat(enc1).isNotBlank().isNotEqualTo(pat).isNotEqualTo(enc2);
    assertThat(cryptoService.decrypt(enc1)).isEqualTo(pat);
    assertThat(cryptoService.decrypt(enc2)).isEqualTo(pat);
    assertThat(cryptoService.encrypt(null)).isNull();
    assertThat(cryptoService.decrypt(null)).isNull();
  }

  @Test
  void verifyGitHubSignatureValidatesHmacSha256() {
    String secret = "my-webhook-secret-999";
    byte[] payload = "{\"ref\":\"refs/heads/main\"}".getBytes(StandardCharsets.UTF_8);

    String validSig = cryptoService.computeGitHubSignature(secret, payload);
    assertThat(validSig).startsWith("sha256=");
    assertThat(cryptoService.verifyGitHubSignature(secret, payload, validSig)).isTrue();
    assertThat(cryptoService.verifyGitHubSignature("wrong-secret", payload, validSig)).isFalse();
    assertThat(cryptoService.verifyGitHubSignature(secret, payload, "sha256=deadbeef")).isFalse();
    assertThat(cryptoService.verifyGitHubSignature(secret, payload, null)).isFalse();
  }

  @Test
  void parseExtractsIssueReferencesAndClosingKeywords() {
    ParseResult result =
        parser.parse("refs #10, Fixes #11, closes: #12, RESOLVED #13, ignore foo#99 and #0");

    assertThat(result.referencedIssueIds()).containsExactly(10L, 11L, 12L, 13L);
    assertThat(result.closingIssueIds()).containsExactly(11L, 12L, 13L);
  }

  @Test
  void parseHandlesNullBlankAndMultipleLineMessages() {
    assertThat(parser.parse(null).referencedIssueIds()).isEmpty();
    assertThat(parser.parse("   ").closingIssueIds()).isEmpty();

    ParseResult multiline = parser.parse("feat: 機能追加 (#20)\n\nfix #21\nclose #20");
    assertThat(multiline.referencedIssueIds()).containsExactly(20L, 21L);
    assertThat(multiline.closingIssueIds()).containsExactly(21L, 20L);
  }

  @Test
  void strictModeRejectsMissingDefaultShortOrSharedSecrets() {
    ObjectMapper mapper = new ObjectMapper();
    String strongJwt = "prod-jwt-signing-secret-key-at-least-32-bytes";
    String strongCrypto = "prod-aes-crypto-secret-key-at-least-32-bytes";

    // JwtTokenProvider: 未設定・既定値・32バイト未満を fail-fast で拒否
    assertThatThrownBy(() -> new JwtTokenProvider(mapper, "", 3600L, true))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(
            () -> new JwtTokenProvider(mapper, JwtTokenProvider.DEFAULT_DEV_SECRET, 3600L, true))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new JwtTokenProvider(mapper, "too-short-secret", 3600L, true))
        .isInstanceOf(IllegalStateException.class);
    JwtTokenProvider validJwtProvider = new JwtTokenProvider(mapper, strongJwt, 3600L, true);
    assertThat(validJwtProvider).isNotNull();

    // SecretCryptoService: 未設定・既定値・32バイト未満・JWT 鍵と同一を fail-fast で拒否
    assertThatThrownBy(() -> new SecretCryptoService("", strongJwt, true))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(
            () -> new SecretCryptoService(JwtTokenProvider.DEFAULT_DEV_SECRET, strongJwt, true))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new SecretCryptoService("short-key", strongJwt, true))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new SecretCryptoService(strongJwt, strongJwt, true))
        .isInstanceOf(IllegalStateException.class);

    // 独立した強鍵では正常起動・暗号化復号できること
    SecretCryptoService strictCrypto = new SecretCryptoService(strongCrypto, strongJwt, true);
    String encrypted = strictCrypto.encrypt("ghp_ProdSecret123456");
    assertThat(strictCrypto.decrypt(encrypted)).isEqualTo("ghp_ProdSecret123456");

    // SEC-M8: プロファイル未指定（デフォルト）はフェイルクローズで既定鍵・空暗号鍵を拒否し、dev/test のみ緩和すること
    MockEnvironment defaultEnv = new MockEnvironment();
    assertThatThrownBy(
            () ->
                new JwtTokenProvider(
                    mapper, defaultEnv, false, JwtTokenProvider.DEFAULT_DEV_SECRET, 3600L))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(
            () ->
                new SecretCryptoService(defaultEnv, false, "", JwtTokenProvider.DEFAULT_DEV_SECRET))
        .isInstanceOf(IllegalStateException.class);

    MockEnvironment devEnv = new MockEnvironment().withProperty("dummy", "1");
    devEnv.setActiveProfiles("dev");
    assertThat(
            new JwtTokenProvider(mapper, devEnv, false, JwtTokenProvider.DEFAULT_DEV_SECRET, 3600L))
        .isNotNull();
    assertThat(new SecretCryptoService(devEnv, false, "", JwtTokenProvider.DEFAULT_DEV_SECRET))
        .isNotNull();
  }
}
