package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapResponseDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** プロジェクト単位のロードマップ画面（バージョン別進捗・達成状況）を担当するコントローラ。 */
@Controller
@RequestMapping("/projects/{projectId}/roadmap")
public class RoadmapController {

  private static final List<String> FILTER_PARAMS = List.of("includeClosed", "trackerId");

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
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    String screenKey = SearchFilterSessionStore.roadmapScreenKey(projectId);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, screenKey);
      return "redirect:/projects/" + projectId + "/roadmap";
    }
    boolean hasExplicitParams = SearchFilterSessionStore.hasAnyParam(request, FILTER_PARAMS);
    boolean restoredFromSession = false;
    if (!hasExplicitParams) {
      Map<String, List<String>> saved = SearchFilterSessionStore.load(session, screenKey);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        Boolean savedIncludeClosed = SearchFilterSessionStore.getBoolean(saved, "includeClosed");
        if (savedIncludeClosed != null) {
          includeClosed = savedIncludeClosed;
        }
        trackerId = SearchFilterSessionStore.getLong(saved, "trackerId");
      }
    }

    RoadmapResponseDto roadmap;
    try {
      roadmap = apiClient.getProjectRoadmap(token, projectId, includeClosed, trackerId);
      if (hasExplicitParams) {
        Map<String, List<String>> toSave = new LinkedHashMap<>();
        SearchFilterSessionStore.putSingle(toSave, "includeClosed", includeClosed);
        SearchFilterSessionStore.putSingle(toSave, "trackerId", trackerId);
        SearchFilterSessionStore.save(session, screenKey, toSave);
      }
    } catch (BackendApiException ex) {
      if (restoredFromSession) {
        SearchFilterSessionStore.clear(session, screenKey);
      }
      throw ex;
    }
    MasterResponse masters = apiClient.getMasters(token);

    model.addAttribute("roadmap", roadmap);
    model.addAttribute("trackers", masters.trackers());
    model.addAttribute("includeClosed", includeClosed);
    model.addAttribute("trackerId", trackerId);
    return "projects/roadmap";
  }

  /**
   * ロードマップ画面上から指定マイルストーン（バージョン）のステータスを変更します。
   *
   * @param projectId プロジェクト ID
   * @param versionId バージョン ID
   * @param status 変更後ステータス（OPEN / LOCKED / CLOSED）
   * @param includeClosed 元の完了済み表示フィルタ状態
   * @param trackerId 元のトラッカー絞り込み ID（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return ロードマップ画面へのリダイレクト先
   */
  @PostMapping("/versions/{versionId}/status")
  public String updateVersionStatus(
      @PathVariable Long projectId,
      @PathVariable Long versionId,
      @RequestParam String status,
      @RequestParam(defaultValue = "false") boolean includeClosed,
      @RequestParam(required = false) Long trackerId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateVersionStatus(token, projectId, versionId, status);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("project.milestone.msg.statusUpdated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    redirectAttributes.addAttribute("includeClosed", includeClosed);
    if (trackerId != null) {
      redirectAttributes.addAttribute("trackerId", trackerId);
    }
    return "redirect:/projects/" + projectId + "/roadmap";
  }
}
