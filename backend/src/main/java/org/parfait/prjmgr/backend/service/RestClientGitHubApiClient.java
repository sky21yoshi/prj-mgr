package org.parfait.prjmgr.backend.service;

import java.time.Duration;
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
      return new ConnectionResult(false, "GitHub 認証に失敗しました。Personal Access Token を確認してください。");
    } catch (HttpClientErrorException.Forbidden ex) {
      if (isRateLimitExceeded(ex)) {
        return new ConnectionResult(false, "GitHub API のレート制限を超過しました。時間をおいて再試行してください。");
      }
      return new ConnectionResult(false, "GitHub リポジトリへのアクセス権限がありません。トークン権限を確認してください。");
    } catch (HttpClientErrorException.NotFound ex) {
      return new ConnectionResult(
          false,
          "GitHub リポジトリ ("
              + owner
              + "/"
              + repoName
              + ") が見つかりません。プライベートリポジトリの場合は Personal Access Token を設定してください。");
    } catch (HttpClientErrorException.TooManyRequests ex) {
      return new ConnectionResult(false, "GitHub API のレート制限を超過しました。時間をおいて再試行してください。");
    } catch (ResourceAccessException ex) {
      log.warn("GitHub API 接続タイムアウト／通信エラー: {}/{}", owner, repoName);
      return new ConnectionResult(false, "GitHub への接続に失敗しました（ネットワークエラーまたはタイムアウト）。");
    } catch (RestClientException ex) {
      log.warn("GitHub API 呼び出しエラー: {}/{}, message={}", owner, repoName, ex.getMessage());
      return new ConnectionResult(false, "GitHub との通信中にエラーが発生しました。");
    }

    try {
      executeGet(
          "/repos/{owner}/{repo}/branches/{branch}", accessToken, owner, repoName, targetBranch);
      return new ConnectionResult(
          true,
          "GitHub リポジトリ (" + owner + "/" + repoName + ", ブランチ: " + targetBranch + ") への接続に成功しました。");
    } catch (HttpClientErrorException.NotFound ex) {
      return new ConnectionResult(
          false, "リポジトリ (" + owner + "/" + repoName + ") に対象ブランチ (" + targetBranch + ") が見つかりません。");
    } catch (HttpClientErrorException.Forbidden | HttpClientErrorException.TooManyRequests ex) {
      return new ConnectionResult(false, "GitHub API のレート制限または権限エラーによりブランチ確認に失敗しました。");
    } catch (ResourceAccessException ex) {
      return new ConnectionResult(false, "ブランチ確認中に GitHub への接続がタイムアウトしました。");
    } catch (RestClientException ex) {
      return new ConnectionResult(false, "ブランチ確認中に GitHub との通信エラーが発生しました。");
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
    String remaining =
        ex.getResponseHeaders() != null
            ? ex.getResponseHeaders().getFirst("X-RateLimit-Remaining")
            : null;
    return "0".equals(remaining);
  }
}
