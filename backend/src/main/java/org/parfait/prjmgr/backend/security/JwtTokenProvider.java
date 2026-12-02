package org.parfait.prjmgr.backend.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** HMAC-SHA256 署名付き JWT トークンの生成および検証を行うコンポーネント。 */
@Component
public class JwtTokenProvider {

  private static final String HMAC_ALGORITHM = "HmacSHA256";
  private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

  private final ObjectMapper objectMapper;
  private final byte[] secretBytes;
  private final long expirationSeconds;

  public JwtTokenProvider(
      ObjectMapper objectMapper,
      @Value("${app.jwt.secret:prj-mgr-default-dev-secret-key-please-change-in-prod}")
          String secret,
      @Value("${app.jwt.expiration-seconds:86400}") long expirationSeconds) {
    this.objectMapper = objectMapper;
    this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
    this.expirationSeconds = expirationSeconds;
  }

  /**
   * 指定ユーザーの JWT トークンを生成します。
   *
   * @param principal 認証済みユーザー情報
   * @return JWT 文字列
   */
  public String generateToken(UserPrincipal principal) {
    try {
      long now = Instant.now().getEpochSecond();
      long exp = now + expirationSeconds;
      String headerJson = objectMapper.writeValueAsString(Map.of("alg", "HS256", "typ", "JWT"));
      String payloadJson =
          objectMapper.writeValueAsString(
              Map.of(
                  "sub",
                  principal.getUsername(),
                  "uid",
                  principal.getId(),
                  "iat",
                  now,
                  "exp",
                  exp));

      String header = URL_ENCODER.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8));
      String payload = URL_ENCODER.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
      String signingInput = header + "." + payload;
      String signature = sign(signingInput);
      return signingInput + "." + signature;
    } catch (Exception ex) {
      throw new IllegalStateException("JWT トークンの生成に失敗しました", ex);
    }
  }

  /**
   * トークンの署名および有効期限を検証し、サブジェクト（ユーザー名）を返します。
   *
   * @param token JWT 文字列
   * @return 有効な場合はユーザー名、無効な場合は {@code null}
   */
  public String validateAndGetUsername(String token) {
    try {
      String[] parts = token.split("\\.");
      if (parts.length != 3) {
        return null;
      }
      String signingInput = parts[0] + "." + parts[1];
      String expectedSignature = sign(signingInput);
      if (!MessageDigest.isEqual(
          expectedSignature.getBytes(StandardCharsets.UTF_8),
          parts[2].getBytes(StandardCharsets.UTF_8))) {
        return null;
      }
      byte[] payloadBytes = URL_DECODER.decode(parts[1]);
      Map<String, Object> claims =
          objectMapper.readValue(payloadBytes, new TypeReference<Map<String, Object>>() {});
      Object expObj = claims.get("exp");
      if (!(expObj instanceof Number expNum)) {
        return null;
      }
      if (Instant.now().getEpochSecond() > expNum.longValue()) {
        return null;
      }
      Object sub = claims.get("sub");
      return sub != null ? sub.toString() : null;
    } catch (Exception ex) {
      return null;
    }
  }

  private String sign(String input) throws NoSuchAlgorithmException, InvalidKeyException {
    Mac mac = Mac.getInstance(HMAC_ALGORITHM);
    mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
    byte[] raw = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
    return URL_ENCODER.encodeToString(raw);
  }
}
