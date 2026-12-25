package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MyPageResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.parfait.prjmgr.frontend.web.UnauthorizedSessionException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** フロントエンドのトップページ（マイページ／ダッシュボード）表示を担当するコントローラ。 */
@Controller
public class HomeController {

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public HomeController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * トップページを表示し、ログイン中であればプロジェクト・最新チケットの概要を取得します。
   *
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return テンプレート名
   */
  @GetMapping("/")
  public String index(HttpSession session, Model model) {
    // 未ログイン状態でもバックエンド稼働状況および登録済みユーザー有無を取得する
    HealthStatusDto health = apiClient.getHealthStatus();
    String backendStatus = health != null ? health.status() : "DOWN";
    boolean hasUsers = health == null || health.hasUsers();
    UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
    String token = sessionAuthHelper.getTokenOrNull(session);

    model.addAttribute("appName", "prj-mgr");
    model.addAttribute("backendStatus", backendStatus);
    model.addAttribute("hasUsers", hasUsers);
    model.addAttribute("currentUser", currentUser);

    if (token != null && currentUser != null) {
      try {
        List<ProjectDto> projects = apiClient.listProjects(token);
        PageDto<IssueDto> recentIssues =
            apiClient.searchIssues(token, null, null, null, null, null, 0, 5);
        MyPageResponseDto myPage = apiClient.getMyPage(token);
        ActivityResponseDto recentActivities =
            apiClient.getActivities(token, null, null, null, null, 10);
        PageDto<NewsSummaryDto> latestNewsPage = apiClient.listNews(token, null, null, null, 0, 5);
        List<NewsSummaryDto> latestNews =
            latestNewsPage != null && latestNewsPage.content() != null
                ? latestNewsPage.content()
                : List.of();
        model.addAttribute("projects", projects);
        model.addAttribute("recentIssues", recentIssues.content());
        model.addAttribute("myPage", myPage);
        model.addAttribute("recentActivities", recentActivities);
        model.addAttribute("latestNews", latestNews);
      } catch (UnauthorizedSessionException ex) {
        // トークン期限切れ等で 401 が返った場合はセッションを破棄し、トップページを未ログイン表示へフォールバックする
        sessionAuthHelper.clear(session);
        model.addAttribute("currentUser", null);
      } catch (BackendApiException ex) {
        if (ex.getStatusCode() == 401) {
          sessionAuthHelper.clear(session);
          model.addAttribute("currentUser", null);
        } else {
          model.addAttribute("errorMessage", ex.getMessage());
        }
      }
    }
    return "index";
  }
}
