package org.parfait.prjmgr.backend.service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.parfait.prjmgr.backend.security.JwtTokenProvider;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

/**
 * GitHub Personal Access Token や Webhook シークレットの AES-256-GCM 暗号化・復号、および GitHub Webhook の
 * HMAC-SHA256 署名検証を提供するサービス。
 */
@Service
public class SecretCryptoService {

  private static final String AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding";
  private static final String HMAC_SHA256_ALGORITHM = "HmacSHA256";
  private static final String KEY_DERIVATION_LABEL = "prj-mgr:secret-crypto:aes256:v1";
  private static final String SIGNATURE_PREFIX = "sha256=";
  private static final int MIN_SECRET_BYTES = 32;
  private static final int GCM_IV_LENGTH_BYTES = 12;
  private static final int GCM_TAG_LENGTH_BITS = 128;

  private final SecretKeySpec aesKey;
  private final SecretKeySpec legacyAesKey;
  private final SecureRandom secureRandom = new SecureRandom();

  /**
   * 設定値から用途分離済みの AES-256 暗号化鍵を導出してインスタンスを生成します。
   *
   * @param environment 実行プロファイル判定用の Spring 環境情報
   * @param strictSecrets シークレット厳格検証フラグ
   * @param cryptoSecret 暗号化専用シークレット（本番・strict モードでは必須かつ JWT 鍵と独立）
   * @param jwtSecret 開発環境フォールバック用 JWT シークレット
   */
  @Autowired
  public SecretCryptoService(
      Environment environment,
      @Value("${app.security.strict-secrets:false}") boolean strictSecrets,
      @Value("${app.crypto.secret:}") String cryptoSecret,
      @Value("${app.jwt.secret:" + JwtTokenProvider.DEFAULT_DEV_SECRET + "}") String jwtSecret) {
    this(cryptoSecret, jwtSecret, isStrictMode(environment, strictSecrets));
  }

  /**
   * 開発・単体テスト向けのコンストラクタ（非 strict モード）。
   *
   * @param cryptoSecret 暗号化専用シークレット
   * @param jwtSecret フォールバック用 JWT シークレット
   */
  public SecretCryptoService(String cryptoSecret, String jwtSecret) {
    this(cryptoSecret, jwtSecret, false);
  }

  /**
   * 厳格モードを明示指定してインスタンスを生成するコンストラクタ。
   *
   * @param cryptoSecret 暗号化専用シークレット
   * @param jwtSecret JWT シークレット（strict モード時は同一値禁止の検証に使用）
   * @param strictMode 本番相当の厳格鍵検証を有効にする場合は {@code true}
   */
  public SecretCryptoService(String cryptoSecret, String jwtSecret, boolean strictMode) {
    String source = resolveAndValidateSecret(cryptoSecret, jwtSecret, strictMode);
    this.aesKey = deriveDomainSeparatedAes256Key(source);
    this.legacyAesKey = deriveLegacySha256Key(source);
  }

  private static boolean isStrictMode(Environment environment, boolean strictSecrets) {
    if (strictSecrets) {
      return true;
    }
    return !isRelaxedProfile(environment);
  }

  private static boolean isRelaxedProfile(Environment environment) {
    if (environment == null) {
      return false;
    }
    for (String profile : environment.getActiveProfiles()) {
      if ("dev".equalsIgnoreCase(profile) || "test".equalsIgnoreCase(profile)) {
        return true;
      }
    }
    return false;
  }

  private static String resolveAndValidateSecret(
      String cryptoSecret, String jwtSecret, boolean strictMode) {
    if (strictMode) {
      if (cryptoSecret == null || cryptoSecret.isBlank()) {
        throw new IllegalStateException(MessageResolver.msg("crypto.error.strictSecretRequired"));
      }
      if (JwtTokenProvider.DEFAULT_DEV_SECRET.equals(cryptoSecret)) {
        throw new IllegalStateException(MessageResolver.msg("crypto.error.strictNoDefault"));
      }
      if (cryptoSecret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
        throw new IllegalStateException(MessageResolver.msg("crypto.error.strictMinLength"));
      }
      if (cryptoSecret.equals(jwtSecret)) {
        throw new IllegalStateException(MessageResolver.msg("crypto.error.strictDistinctKey"));
      }
      return cryptoSecret;
    }
    return (cryptoSecret != null && !cryptoSecret.isBlank()) ? cryptoSecret : jwtSecret;
  }

  /**
   * 平文シークレットを AES-256-GCM で暗号化し、IV 結合済みの Base64 文字列を返します。
   *
   * @param plaintext 平文（{@code null} または空文字の場合は {@code null}）
   * @return Base64 エンコードされた暗号文
   */
  public String encrypt(String plaintext) {
    if (plaintext == null || plaintext.isEmpty()) {
      return null;
    }
    try {
      byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
      secureRandom.nextBytes(iv);
      Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
      cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
      byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
      ByteBuffer buffer = ByteBuffer.allocate(iv.length + ciphertext.length);
      buffer.put(iv);
      buffer.put(ciphertext);
      return Base64.getEncoder().encodeToString(buffer.array());
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException(MessageResolver.msg("crypto.error.encryptFailed"), ex);
    }
  }

  /**
   * {@link #encrypt(String)} で生成された暗号文を復号して平文を返します。
   *
   * @param encrypted Base64 エンコードされた暗号文
   * @return 復号済み平文（入力が {@code null} または空文字の場合は {@code null}）
   */
  public String decrypt(String encrypted) {
    if (encrypted == null || encrypted.isEmpty()) {
      return null;
    }
    try {
      byte[] decoded = Base64.getDecoder().decode(encrypted);
      if (decoded.length <= GCM_IV_LENGTH_BYTES) {
        throw new IllegalArgumentException(MessageResolver.msg("crypto.error.invalidCipherFormat"));
      }
      byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
      byte[] ciphertext = new byte[decoded.length - GCM_IV_LENGTH_BYTES];
      System.arraycopy(decoded, 0, iv, 0, iv.length);
      System.arraycopy(decoded, iv.length, ciphertext, 0, ciphertext.length);

      try {
        return decryptWithKey(aesKey, iv, ciphertext);
      } catch (GeneralSecurityException primaryEx) {
        // 旧 SHA-256 導出方式で暗号化済みの既存データとの後方互換性を維持する
        return decryptWithKey(legacyAesKey, iv, ciphertext);
      }
    } catch (GeneralSecurityException | IllegalArgumentException ex) {
      throw new IllegalStateException(MessageResolver.msg("crypto.error.decryptFailed"), ex);
    }
  }

  private String decryptWithKey(SecretKeySpec key, byte[] iv, byte[] ciphertext)
      throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
    cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
    byte[] plaintext = cipher.doFinal(ciphertext);
    return new String(plaintext, StandardCharsets.UTF_8);
  }

  /**
   * GitHub Webhook の {@code X-Hub-Signature-256} 署名ヘッダを算出します。
   *
   * @param secret Webhook シークレット平文
   * @param payload 生リクエストボディのバイト配列
   * @return {@code sha256=<64桁小文字16進数>} 形式の署名文字列
   */
  public String computeGitHubSignature(String secret, byte[] payload) {
    if (secret == null || secret.isEmpty() || payload == null) {
      throw new IllegalArgumentException(MessageResolver.msg("crypto.error.signatureArgsMissing"));
    }
    try {
      Mac mac = Mac.getInstance(HMAC_SHA256_ALGORITHM);
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256_ALGORITHM));
      byte[] digest = mac.doFinal(payload);
      return SIGNATURE_PREFIX + HexFormat.of().formatHex(digest);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException(MessageResolver.msg("crypto.error.hmacFailed"), ex);
    }
  }

  /**
   * GitHub Webhook の {@code X-Hub-Signature-256} ヘッダを定数時間比較で検証します。
   *
   * @param secret Webhook シークレット平文
   * @param payload 生リクエストボディのバイト配列
   * @param signatureHeader {@code X-Hub-Signature-256} ヘッダ値
   * @return 署名が一致する場合は {@code true}
   */
  public boolean verifyGitHubSignature(String secret, byte[] payload, String signatureHeader) {
    if (secret == null
        || secret.isEmpty()
        || payload == null
        || signatureHeader == null
        || !signatureHeader.startsWith(SIGNATURE_PREFIX)) {
      return false;
    }
    String expected = computeGitHubSignature(secret, payload);
    return MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.UTF_8),
        signatureHeader.trim().getBytes(StandardCharsets.UTF_8));
  }

  private SecretKeySpec deriveDomainSeparatedAes256Key(String source) {
    try {
      Mac mac = Mac.getInstance(HMAC_SHA256_ALGORITHM);
      mac.init(new SecretKeySpec(source.getBytes(StandardCharsets.UTF_8), HMAC_SHA256_ALGORITHM));
      byte[] keyBytes = mac.doFinal(KEY_DERIVATION_LABEL.getBytes(StandardCharsets.UTF_8));
      return new SecretKeySpec(keyBytes, "AES");
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException(MessageResolver.msg("crypto.error.keyDeriveFailed"), ex);
    }
  }

  private SecretKeySpec deriveLegacySha256Key(String source) {
    try {
      MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
      byte[] keyBytes = sha256.digest(source.getBytes(StandardCharsets.UTF_8));
      return new SecretKeySpec(keyBytes, "AES");
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException(MessageResolver.msg("crypto.error.keyDeriveFailed"), ex);
    }
  }
}
