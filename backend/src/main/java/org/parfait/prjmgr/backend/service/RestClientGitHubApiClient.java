package org.parfait.prjmgr.backend.service;

import java.time.Duration;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Spring {@link RestClient} を用いた {@link GitHubApiClient} 実装。 */
@Component
public class RestClientGitHubApiClient implements GitHubApiClient {

  private static final Logger log = LoggerFactory.getLogger(RestClientGitHubApiClient.class);
  private static final String GITHUB_API_BASE = "https://api.github.com";

  private final RestClient restClient;

  /** タイムアウト設定（接続 5 秒・読取 10 秒）付きで GitHub API クライアントを初期化します。 */
  public RestClientGitHubApiClient() {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofSeconds(5));
    factory.setReadTimeout(Duration.ofSeconds(10));
    this.restClient =
        RestClient.builder()
            .baseUrl(GITHUB_API_BASE)
            .requestFactory(factory)
            .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
            .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
            .defaultHeader(HttpHeaders.USER_AGENT, "prj-mgr-github-integration")
            .build();
  }

  @Override
  public ConnectionResult testConnection(
      String owner, String repoName, String targetBranch, String accessToken) {
    try {
      executeGet("/repos/{owner}/{repo}", accessToken, owner, repoName);
    } catch (HttpClientErrorException.Unauthorized ex) {
      return new ConnectionResult(false, MessageResolver.msg("github.error.authFailed"));
    } catch (HttpClientErrorException.Forbidden ex) {
      if (isRateLimitExceeded(ex)) {
        return new ConnectionResult(false, MessageResolver.msg("github.error.rateLimit"));
      }
      return new ConnectionResult(false, MessageResolver.msg("github.error.forbidden"));
    } catch (HttpClientErrorException.NotFound ex) {
      return new ConnectionResult(
          false, MessageResolver.msg("github.error.notFound", owner, repoName));
    } catch (HttpClientErrorException.TooManyRequests ex) {
      return new ConnectionResult(false, MessageResolver.msg("github.error.rateLimit"));
    } catch (ResourceAccessException ex) {
      log.warn("GitHub API 接続タイムアウト／通信エラー: {}/{}", owner, repoName);
      return new ConnectionResult(false, MessageResolver.msg("github.error.connectFailed"));
    } catch (RestClientException ex) {
      log.warn("GitHub API 呼び出しエラー: {}/{}, message={}", owner, repoName, ex.getMessage());
      return new ConnectionResult(false, MessageResolver.msg("github.error.commFailed"));
    }

    try {
      executeGet(
          "/repos/{owner}/{repo}/branches/{branch}", accessToken, owner, repoName, targetBranch);
      return new ConnectionResult(
          true, MessageResolver.msg("github.msg.connectSuccess", owner, repoName, targetBranch));
    } catch (HttpClientErrorException.NotFound ex) {
      return new ConnectionResult(
          false, MessageResolver.msg("github.error.branchNotFound", owner, repoName, targetBranch));
    } catch (HttpClientErrorException.Forbidden | HttpClientErrorException.TooManyRequests ex) {
      return new ConnectionResult(false, MessageResolver.msg("github.error.branchRateOrAuth"));
    } catch (ResourceAccessException ex) {
      return new ConnectionResult(false, MessageResolver.msg("github.error.branchTimeout"));
    } catch (RestClientException ex) {
      return new ConnectionResult(false, MessageResolver.msg("github.error.branchCommFailed"));
    }
  }

  private void executeGet(String uriTemplate, String accessToken, Object... uriVars) {
    RestClient.RequestHeadersSpec<?> spec = restClient.get().uri(uriTemplate, uriVars);
    if (accessToken != null && !accessToken.isBlank()) {
      spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
    }
    spec.retrieve().toBodilessEntity();
  }

  private boolean isRateLimitExceeded(HttpClientErrorException ex) {
    HttpHeaders headers = ex.getResponseHeaders();
    String remaining = headers != null ? headers.getFirst("X-RateLimit-Remaining") : null;
    return "0".equals(remaining);
  }
}
