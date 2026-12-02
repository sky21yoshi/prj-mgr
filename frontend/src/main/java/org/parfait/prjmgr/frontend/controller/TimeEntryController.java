package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryRequest;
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

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  public TimeEntryController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  @GetMapping
  public String list(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "0") int page,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute(
        "entryPage", apiClient.searchTimeEntries(token, projectId, from, to, page, 20));
    model.addAttribute("summary", apiClient.summarizeTimeEntries(token, projectId, from, to));
    model.addAttribute("projectId", projectId);
    model.addAttribute("from", from);
    model.addAttribute("to", to);
    model.addAttribute("today", LocalDate.now());
    return "time-entries/list";
  }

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
      redirectAttributes.addFlashAttribute("successMessage", "作業時間を記録しました。");
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/time-entries";
  }

  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.deleteTimeEntry(token, id);
    redirectAttributes.addFlashAttribute("successMessage", "作業時間記録を削除しました。");
    return "redirect:/time-entries";
  }
}
