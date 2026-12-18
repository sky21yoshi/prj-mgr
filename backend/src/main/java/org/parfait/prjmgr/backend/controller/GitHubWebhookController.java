package org.parfait.prjmgr.backend.controller;

import org.parfait.prjmgr.backend.dto.GitHubWebhookResponse;
import org.parfait.prjmgr.backend.service.GitHubWebhookService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GitHub Webhook（{@code push} / {@code ping}）受信エンドポイント。 */
@RestController
@RequestMapping("/webhooks/github")
public class GitHubWebhookController {

  private final GitHubWebhookService gitHubWebhookService;

  public GitHubWebhookController(GitHubWebhookService gitHubWebhookService) {
    this.gitHubWebhookService = gitHubWebhookService;
  }

  /**
   * GitHub からの Webhook POST を署名検証付きで受信します。
   *
   * @param webhookToken 連携リポジトリ固有トークン
   * @param eventType {@code X-GitHub-Event} ヘッダ
   * @param signature {@code X-Hub-Signature-256} ヘッダ
   * @param rawPayload 生リクエストボディ
   * @return Webhook 処理結果
   */
  @PostMapping("/{webhookToken}")
  public ResponseEntity<GitHubWebhookResponse> receive(
      @PathVariable String webhookToken,
      @RequestHeader(value = "X-GitHub-Event", required = false) String eventType,
      @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
      @RequestBody(required = false) byte[] rawPayload) {
    byte[] payload = rawPayload != null ? rawPayload : new byte[0];
    return ResponseEntity.ok(
        gitHubWebhookService.handleWebhook(webhookToken, eventType, signature, payload));
  }
}
