package org.parfait.prjmgr.backend.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** HMAC-SHA256 署名付き JWT トークンの生成および検証を行うコンポーネント。 */
@Component
public class JwtTokenProvider {

  /** 開発環境向け既定 JWT シークレット（本番・strict モードでは使用禁止）。 */
  public static final String DEFAULT_DEV_SECRET =
      "prj-mgr-default-dev-secret-key-please-change-in-prod";

  private static final int MIN_SECRET_BYTES = 32;
  private static final String HMAC_ALGORITHM = "HmacSHA256";
  private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

  private final ObjectMapper objectMapper;
  private final byte[] secretBytes;
  private final long expirationSeconds;

  /**
   * JWT の生成・検証に必要な設定を受け取ってプロバイダを初期化します。
   *
   * @param objectMapper JSON シリアライズ・デシリアライズ用マッパー
   * @param environment 実行プロファイル判定用の Spring 環境情報
   * @param strictSecrets シークレット厳格検証フラグ
   * @param secret HMAC-SHA256 署名用の秘密鍵文字列
   * @param expirationSeconds トークンの有効期間（秒）
   */
  @Autowired
  public JwtTokenProvider(
      ObjectMapper objectMapper,
      Environment environment,
      @Value("${app.security.strict-secrets:false}") boolean strictSecrets,
      @Value("${app.jwt.secret:" + DEFAULT_DEV_SECRET + "}") String secret,
      @Value("${app.jwt.expiration-seconds:86400}") long expirationSeconds) {
    this(objectMapper, secret, expirationSeconds, isStrictMode(environment, strictSecrets));
  }

  /**
   * テスト・プログラム生成向けのコンストラクタ。
   *
   * @param objectMapper JSON シリアライズ・デシリアライズ用マッパー
   * @param secret HMAC-SHA256 署名用の秘密鍵文字列
   * @param expirationSeconds トークンの有効期間（秒）
   * @param strictMode 本番相当の厳格鍵検証を有効にする場合は {@code true}
   */
  public JwtTokenProvider(
      ObjectMapper objectMapper, String secret, long expirationSeconds, boolean strictMode) {
    validateSecret(secret, strictMode);
    this.objectMapper = objectMapper;
    this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
    this.expirationSeconds = expirationSeconds;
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

  private static void validateSecret(String secret, boolean strictMode) {
    if (secret == null || secret.isBlank()) {
      throw new IllegalStateException("JWT シークレット (app.jwt.secret) が未設定です");
    }
    if (strictMode) {
      if (DEFAULT_DEV_SECRET.equals(secret)) {
        throw new IllegalStateException("本番／厳格モードでは既定の開発用 JWT シークレットを使用できません。JWT_SECRET を設定してください");
      }
      if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
        throw new IllegalStateException("本番／厳格モードでは JWT シークレットは 32 バイト以上で設定してください");
      }
    }
  }

  /**
   * 指定ユーザーの JWT トークンを生成します。
   *
   * <p>外部 JWT ライブラリに依存せず、標準の {@link Mac}（HS256）と Base64URL（パディングなし）で組み立てます。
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
   * @return 有効な場合はユーザー名、形式不正・署名不一致・期限切れの場合は {@code null}
   */
  public String validateAndGetUsername(String token) {
    try {
      // JWT は「header.payload.signature」の3部構成であることを確認する
      String[] parts = token.split("\\.");
      if (parts.length != 3) {
        return null;
      }
      String signingInput = parts[0] + "." + parts[1];
      String expectedSignature = sign(signingInput);
      // タイミング攻撃を防ぐため、署名の照合には定数時間比較（MessageDigest.isEqual）を用いる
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
      // 現在時刻（UNIX エポック秒）が有効期限を過ぎていれば無効とみなす
      if (Instant.now().getEpochSecond() > expNum.longValue()) {
        return null;
      }
      Object sub = claims.get("sub");
      return sub != null ? sub.toString() : null;
    } catch (GeneralSecurityException | IOException | IllegalArgumentException ex) {
      // デコード失敗や JSON パースエラー時も詳細は返さず無効トークンとして扱う
      return null;
    }
  }

  /**
   * 署名対象文字列（{@code header.payload}）に対して HMAC-SHA256 署名を生成します。
   *
   * @param input 署名対象文字列
   * @return Base64URL エンコードされた署名文字列
   * @throws NoSuchAlgorithmException アルゴリズム未対応時
   * @throws InvalidKeyException 秘密鍵が不正な場合
   */
  private String sign(String input) throws NoSuchAlgorithmException, InvalidKeyException {
    Mac mac = Mac.getInstance(HMAC_ALGORITHM);
    mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
    byte[] raw = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
    return URL_ENCODER.encodeToString(raw);
  }
}
