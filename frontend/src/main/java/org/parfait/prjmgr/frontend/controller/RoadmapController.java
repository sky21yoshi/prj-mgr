package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapResponseDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** プロジェクト単位のロードマップ画面（バージョン別進捗・達成状況）を担当するコントローラ。 */
@Controller
@RequestMapping("/projects/{projectId}/roadmap")
public class RoadmapController {

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public RoadmapController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * 指定プロジェクトのロードマップ画面を表示します。
   *
   * @param projectId プロジェクト ID
   * @param includeClosed 完了済みバージョンも表示するか（既定 {@code false}）
   * @param trackerId トラッカー絞り込み ID（任意）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return ロードマップ画面テンプレート名
   */
  @GetMapping
  public String showRoadmap(
      @PathVariable Long projectId,
      @RequestParam(defaultValue = "false") boolean includeClosed,
      @RequestParam(required = false) Long trackerId,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    RoadmapResponseDto roadmap =
        apiClient.getProjectRoadmap(token, projectId, includeClosed, trackerId);
    MasterResponse masters = apiClient.getMasters(token);

    model.addAttribute("roadmap", roadmap);
    model.addAttribute("trackers", masters.trackers());
    model.addAttribute("includeClosed", includeClosed);
    model.addAttribute("trackerId", trackerId);
    return "projects/roadmap";
  }
}
