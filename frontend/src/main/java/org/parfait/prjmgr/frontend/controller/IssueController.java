package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** チケット・履歴・関連・ウォッチャー管理画面を担当するコントローラ。 */
@Controller
@RequestMapping("/issues")
public class IssueController {

  private static final Logger log = LoggerFactory.getLogger(IssueController.class);

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  public IssueController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  @GetMapping
  public String list(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long statusId,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) String keyword,
      @RequestParam(defaultValue = "0") int page,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    MasterResponse masters = apiClient.getMasters(token);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("masters", masters);
    model.addAttribute(
        "issuePage",
        apiClient.searchIssues(
            token, projectId, statusId, trackerId, priorityId, keyword, page, 20));
    model.addAttribute("projectId", projectId);
    model.addAttribute("statusId", statusId);
    model.addAttribute("trackerId", trackerId);
    model.addAttribute("priorityId", priorityId);
    model.addAttribute("keyword", keyword);
    return "issues/list";
  }

  @GetMapping("/new")
  public String createForm(
      @RequestParam(required = false) Long projectId, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    populateFormModel(token, session, model, projectId);
    model.addAttribute("isEdit", false);
    model.addAttribute("selectedProjectId", projectId);
    return "issues/form";
  }

  @PostMapping
  public String create(
      @RequestParam Long projectId,
      @RequestParam Long trackerId,
      @RequestParam Long statusId,
      @RequestParam Long priorityId,
      @RequestParam(required = false) Long parentId,
      @RequestParam(required = false) Long versionId,
      @RequestParam String subject,
      @RequestParam(required = false) String description,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate startDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dueDate,
      @RequestParam(required = false) BigDecimal estimatedHours,
      @RequestParam(defaultValue = "0") Short doneRatio,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      IssueDto created =
          apiClient.createIssue(
              token,
              new IssueRequest(
                  projectId,
                  trackerId,
                  statusId,
                  priorityId,
                  parentId,
                  versionId,
                  subject,
                  description,
                  assigneeId,
                  startDate,
                  dueDate,
                  estimatedHours,
                  doneRatio,
                  null));
      redirectAttributes.addFlashAttribute("successMessage", "チケット #" + created.id() + " を作成しました。");
      log.info("チケット起票画面から作成しました: issueId={}, projectId={}", created.id(), projectId);
      return "redirect:/issues/" + created.id();
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      return "redirect:/issues/new?projectId=" + projectId;
    }
  }

  @GetMapping("/{id}")
  public String detail(@PathVariable Long id, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    IssueDto issue = apiClient.getIssue(token, id);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("issue", issue);
    model.addAttribute("journals", apiClient.listJournals(token, id));
    model.addAttribute("relations", apiClient.listRelations(token, id));
    model.addAttribute("watchers", apiClient.listWatchers(token, id));
    model.addAttribute("users", apiClient.listUsers(token));
    return "issues/detail";
  }

  /** 親チケット入力補助用に、指定 ID のチケット題名・プロジェクト名を JSON で返却します。 */
  @GetMapping("/{id}/summary")
  @ResponseBody
  public ResponseEntity<Map<String, Object>> getIssueSummary(
      @PathVariable Long id, HttpSession session) {
    String token = sessionAuthHelper.getTokenOrNull(session);
    if (token == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "ログインが必要です"));
    }
    try {
      IssueDto issue = apiClient.getIssue(token, id);
      return ResponseEntity.ok(
          Map.of(
              "id", issue.id(),
              "subject", issue.subject(),
              "projectName", issue.projectName()));
    } catch (BackendApiException ex) {
      return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", ex.getMessage()));
    }
  }

  @GetMapping("/{id}/edit")
  public String editForm(@PathVariable Long id, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    IssueDto issue = apiClient.getIssue(token, id);
    populateFormModel(token, session, model, issue.projectId());
    model.addAttribute("issue", issue);
    model.addAttribute("isEdit", true);
    model.addAttribute("selectedProjectId", issue.projectId());
    return "issues/form";
  }

  @PostMapping("/{id}")
  public String update(
      @PathVariable Long id,
      @RequestParam Long projectId,
      @RequestParam Long trackerId,
      @RequestParam Long statusId,
      @RequestParam Long priorityId,
      @RequestParam(required = false) Long parentId,
      @RequestParam(required = false) Long versionId,
      @RequestParam String subject,
      @RequestParam(required = false) String description,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate startDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dueDate,
      @RequestParam(required = false) BigDecimal estimatedHours,
      @RequestParam(defaultValue = "0") Short doneRatio,
      @RequestParam(required = false) String notes,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateIssue(
          token,
          id,
          new IssueRequest(
              projectId,
              trackerId,
              statusId,
              priorityId,
              parentId,
              versionId,
              subject,
              description,
              assigneeId,
              startDate,
              dueDate,
              estimatedHours,
              doneRatio,
              notes));
      redirectAttributes.addFlashAttribute("successMessage", "チケットを更新しました。");
      return "redirect:/issues/" + id;
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      return "redirect:/issues/" + id + "/edit";
    }
  }

  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.deleteIssue(token, id);
    redirectAttributes.addFlashAttribute("successMessage", "チケットを削除しました。");
    return "redirect:/issues";
  }

  @PostMapping("/{id}/journals")
  public String addComment(
      @PathVariable Long id,
      @RequestParam String notes,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.addComment(token, id, notes);
      redirectAttributes.addFlashAttribute("successMessage", "コメントを投稿しました。");
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  @PostMapping("/{id}/relations")
  public String addRelation(
      @PathVariable Long id,
      @RequestParam Long issueToId,
      @RequestParam(defaultValue = "relates") String relationType,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.addRelation(token, id, issueToId, relationType);
      redirectAttributes.addFlashAttribute("successMessage", "関連チケットを追加しました。");
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  @PostMapping("/{id}/relations/{relationId}/delete")
  public String deleteRelation(
      @PathVariable Long id,
      @PathVariable Long relationId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.deleteRelation(token, id, relationId);
    redirectAttributes.addFlashAttribute("successMessage", "関連チケットを削除しました。");
    return "redirect:/issues/" + id;
  }

  @PostMapping("/{id}/watchers")
  public String addWatcher(
      @PathVariable Long id,
      @RequestParam Long userId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.addWatcher(token, id, userId);
      redirectAttributes.addFlashAttribute("successMessage", "ウォッチャーを追加しました。");
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  @PostMapping("/{id}/watchers/{userId}/delete")
  public String removeWatcher(
      @PathVariable Long id,
      @PathVariable Long userId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.removeWatcher(token, id, userId);
    redirectAttributes.addFlashAttribute("successMessage", "ウォッチャーを削除しました。");
    return "redirect:/issues/" + id;
  }

  private void populateFormModel(String token, HttpSession session, Model model, Long projectId) {
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("masters", apiClient.getMasters(token));
    model.addAttribute("users", apiClient.listUsers(token));
    if (projectId != null) {
      model.addAttribute("versions", apiClient.listVersions(token, projectId));
    }
  }
}
