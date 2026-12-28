package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeSummaryDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 作業時間（工数）記録・集計画面を担当するコントローラ。 */
@Controller
@RequestMapping("/time-entries")
public class TimeEntryController {

  private static final Logger log = LoggerFactory.getLogger(TimeEntryController.class);
  private static final List<String> FILTER_PARAMS = List.of("projectId", "from", "to", "page");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public TimeEntryController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * 作業時間記録の一覧および集計結果を表示します。
   *
   * @param projectId 絞り込み対象のプロジェクト ID（任意）
   * @param from 集計開始日（任意）
   * @param to 集計終了日（任意）
   * @param page ページ番号（0 始まり）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return 工数一覧画面テンプレート名
   */
  @GetMapping
  public String list(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "0") int page,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_TIME_ENTRIES);
      return "redirect:/time-entries";
    }
    boolean hasExplicitParams = SearchFilterSessionStore.hasAnyParam(request, FILTER_PARAMS);
    boolean restoredFromSession = false;
    if (!hasExplicitParams) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_TIME_ENTRIES);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
        from = SearchFilterSessionStore.getLocalDate(saved, "from");
        to = SearchFilterSessionStore.getLocalDate(saved, "to");
        Integer savedPage = SearchFilterSessionStore.getInteger(saved, "page");
        if (savedPage != null && savedPage >= 0) {
          page = savedPage;
        }
      }
    }

    int effectivePage = Math.max(page, 0);
    PageDto<TimeEntryDto> entryPage;
    TimeSummaryDto summary;
    try {
      entryPage = apiClient.searchTimeEntries(token, projectId, from, to, effectivePage, 20);
      summary = apiClient.summarizeTimeEntries(token, projectId, from, to);
      if (hasExplicitParams) {
        Map<String, List<String>> toSave = new LinkedHashMap<>();
        SearchFilterSessionStore.putSingle(toSave, "projectId", projectId);
        SearchFilterSessionStore.putSingle(toSave, "from", from);
        SearchFilterSessionStore.putSingle(toSave, "to", to);
        SearchFilterSessionStore.putSingle(toSave, "page", effectivePage);
        SearchFilterSessionStore.save(
            session, SearchFilterSessionStore.SCREEN_TIME_ENTRIES, toSave);
      }
    } catch (BackendApiException ex) {
      log.warn("工数一覧の取得に失敗しました: status={}, message={}", ex.getStatusCode(), ex.getMessage());
      if (restoredFromSession) {
        SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_TIME_ENTRIES);
      }
      model.addAttribute("errorMessage", ex.getMessage());
      entryPage = new PageDto<>(List.of(), 0, 20, 0L, 0);
      summary = new TimeSummaryDto(BigDecimal.ZERO, 0L);
    }

    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("entryPage", entryPage);
    model.addAttribute("summary", summary);
    model.addAttribute("projectId", projectId);
    model.addAttribute("from", from);
    model.addAttribute("to", to);
    // 新規工数登録フォームの作業日初期値として本日日付を渡す
    model.addAttribute("today", LocalDate.now());
    return "time-entries/list";
  }

  /**
   * 新しい作業時間記録を登録します。
   *
   * @param projectId プロジェクト ID
   * @param issueId 紐づけるチケット ID（任意）
   * @param activityName 作業分類名
   * @param spentOn 作業日
   * @param hours 作業時間（h）
   * @param comments 作業コメント（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return 工数一覧画面へのリダイレクト先
   */
  @PostMapping
  public String create(
      @RequestParam Long projectId,
      @RequestParam(required = false) Long issueId,
      @RequestParam String activityName,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate spentOn,
      @RequestParam BigDecimal hours,
      @RequestParam(required = false) String comments,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.createTimeEntry(
          token, new TimeEntryRequest(projectId, issueId, activityName, spentOn, hours, comments));
      log.info("工数画面から作業時間を記録しました: projectId={}, hours={}", projectId, hours);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("timeEntry.msg.created"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      // BUG-M4: エラー時も新規登録フォームの入力値をフラッシュ属性で引き継ぎ入力消失を防止する
      redirectAttributes.addFlashAttribute("draftProjectId", projectId);
      redirectAttributes.addFlashAttribute("draftIssueId", issueId);
      redirectAttributes.addFlashAttribute("draftActivityName", activityName);
      redirectAttributes.addFlashAttribute("draftSpentOn", spentOn);
      redirectAttributes.addFlashAttribute("draftHours", hours);
      redirectAttributes.addFlashAttribute("draftComments", comments);
    }
    return "redirect:/time-entries";
  }

  /**
   * 指定された作業時間記録を更新します。
   *
   * @param id 作業時間記録 ID
   * @param projectId プロジェクト ID
   * @param issueId 紐づけるチケット ID（任意）
   * @param activityName 作業分類名
   * @param spentOn 作業日
   * @param hours 作業時間（h）
   * @param comments 作業コメント（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return 工数一覧画面へのリダイレクト先
   */
  @PostMapping("/{id}/edit")
  public String update(
      @PathVariable Long id,
      @RequestParam Long projectId,
      @RequestParam(required = false) Long issueId,
      @RequestParam String activityName,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate spentOn,
      @RequestParam BigDecimal hours,
      @RequestParam(required = false) String comments,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateTimeEntry(
          token,
          id,
          new TimeEntryRequest(projectId, issueId, activityName, spentOn, hours, comments));
      log.info("工数画面から作業時間を更新しました: timeEntryId={}, hours={}", id, hours);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("timeEntry.msg.updated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/time-entries";
  }

  /**
   * 指定された作業時間記録を削除します。
   *
   * @param id 作業時間記録 ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return 工数一覧画面へのリダイレクト先
   */
  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.deleteTimeEntry(token, id);
    redirectAttributes.addFlashAttribute(
        "successMessage", MessageResolver.msg("timeEntry.msg.deleted"));
    return "redirect:/time-entries";
  }
}
