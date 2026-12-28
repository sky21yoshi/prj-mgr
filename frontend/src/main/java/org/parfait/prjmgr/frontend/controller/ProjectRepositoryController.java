package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRepositoryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRepositoryRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RepositoryCommitDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RepositoryConnectionTestDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** プロジェクト単位の GitHub リポジトリ連携設定およびコミット一覧画面コントローラ。 */
@Controller
@RequestMapping("/projects/{projectId}/repository")
public class ProjectRepositoryController {

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;
  private final String webhookPublicBaseUrl;

  public ProjectRepositoryController(
      BackendApiClient apiClient,
      SessionAuthHelper sessionAuthHelper,
      @Value("${app.webhook.public-base-url:}") String webhookPublicBaseUrl,
      @Value("${backend.api.base-url:http://localhost:8080}") String backendApiBaseUrl) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
    String rawBase =
        (webhookPublicBaseUrl != null && !webhookPublicBaseUrl.isBlank())
            ? webhookPublicBaseUrl.trim()
            : backendApiBaseUrl.trim();
    this.webhookPublicBaseUrl =
        rawBase.endsWith("/") ? rawBase.substring(0, rawBase.length() - 1) : rawBase;
  }

  /**
   * GitHub リポジトリ連携設定およびコミット一覧画面を表示します。
   *
   * @param projectId プロジェクト ID
   * @param page コミット一覧ページ番号（0 始まり）
   * @param session HTTP セッション
   * @param model 画面モデル
   * @return テンプレート名
   */
  @GetMapping
  public String view(
      @PathVariable Long projectId,
      @RequestParam(defaultValue = "0") int page,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    ProjectDto project = apiClient.getProject(token, projectId);
    ProjectRepositoryDto repository = apiClient.getProjectRepository(token, projectId);
    PageDto<RepositoryCommitDto> commitPage =
        repository != null
            ? apiClient.listProjectCommits(token, projectId, Math.max(page, 0), 20)
            : new PageDto<>(List.of(), 0, 20, 0L, 0);

    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("project", project);
    model.addAttribute("repository", repository);
    model.addAttribute(
        "webhookFullUrl",
        repository != null && repository.webhookPath() != null
            ? webhookPublicBaseUrl + repository.webhookPath()
            : null);
    model.addAttribute("commitPage", commitPage);
    return "projects/repository";
  }

  /**
   * GitHub リポジトリ連携設定を登録または更新します。
   *
   * @param projectId プロジェクト ID
   * @param owner GitHub オーナー名
   * @param repoName GitHub リポジトリ名
   * @param targetBranch 対象ブランチ名
   * @param accessToken プライベートリポジトリ用 PAT（任意）
   * @param clearAccessToken PAT クリアフラグ
   * @param webhookSecret Webhook 署名検証シークレット
   * @param session HTTP セッション
   * @param redirectAttributes フラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping
  public String save(
      @PathVariable Long projectId,
      @RequestParam String owner,
      @RequestParam String repoName,
      @RequestParam(defaultValue = "main") String targetBranch,
      @RequestParam(required = false) String accessToken,
      @RequestParam(defaultValue = "false") boolean clearAccessToken,
      @RequestParam(required = false) String webhookSecret,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.upsertProjectRepository(
          token,
          projectId,
          new ProjectRepositoryRequest(
              owner, repoName, targetBranch, accessToken, clearAccessToken, webhookSecret));
      redirectAttributes.addFlashAttribute("successMessage", MessageResolver.msg("repo.msg.saved"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + projectId + "/repository";
  }

  /**
   * 登録済み GitHub リポジトリへの接続テストを実行します。
   *
   * @param projectId プロジェクト ID
   * @param session HTTP セッション
   * @param redirectAttributes フラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/test")
  public String testConnection(
      @PathVariable Long projectId, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      RepositoryConnectionTestDto result = apiClient.testProjectRepository(token, projectId);
      if (result != null && result.success()) {
        redirectAttributes.addFlashAttribute("successMessage", result.message());
      } else {
        redirectAttributes.addFlashAttribute(
            "errorMessage",
            result != null ? result.message() : MessageResolver.msg("repo.error.testFailed"));
      }
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + projectId + "/repository";
  }

  /**
   * 登録済み GitHub リポジトリ連携設定を解除します。
   *
   * @param projectId プロジェクト ID
   * @param session HTTP セッション
   * @param redirectAttributes フラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/delete")
  public String delete(
      @PathVariable Long projectId, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.deleteProjectRepository(token, projectId);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("repo.msg.disconnected"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + projectId + "/repository";
  }
}
