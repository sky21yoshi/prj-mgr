package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateItemRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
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

/** チケットテンプレート管理画面（一覧・登録・編集・削除）を担当するコントローラ。 */
@Controller
@RequestMapping("/issue-templates")
public class IssueTemplateController {

  private static final List<String> FILTER_PARAMS = List.of("projectId");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public IssueTemplateController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * チケットテンプレート一覧画面を表示します。
   *
   * @param projectId プロジェクト絞り込み ID（任意）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return 一覧画面テンプレート名
   */
  @GetMapping
  public String list(
      @RequestParam(required = false) Long projectId,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_ISSUE_TEMPLATES);
      return "redirect:/issue-templates";
    }
    boolean hasExplicitParams = SearchFilterSessionStore.hasAnyParam(request, FILTER_PARAMS);
    boolean restoredFromSession = false;
    if (!hasExplicitParams) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ISSUE_TEMPLATES);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
      }
    }

    List<IssueTemplateDto> templates = List.of();
    try {
      templates = apiClient.listIssueTemplates(token, projectId, false);
      if (hasExplicitParams) {
        Map<String, List<String>> toSave = new LinkedHashMap<>();
        SearchFilterSessionStore.putSingle(toSave, "projectId", projectId);
        SearchFilterSessionStore.save(
            session, SearchFilterSessionStore.SCREEN_ISSUE_TEMPLATES, toSave);
      }
    } catch (BackendApiException ex) {
      if (restoredFromSession) {
        SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_ISSUE_TEMPLATES);
      }
      model.addAttribute("errorMessage", ex.getMessage());
    }

    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("projectId", projectId);
    model.addAttribute("templates", templates);
    return "issue-templates/list";
  }

  /**
   * 新規テンプレート登録フォームを表示します。複製元 ID 指定時は元テンプレートの内容を初期値に展開します。
   *
   * @param projectId 初期選択プロジェクト ID（任意）
   * @param copyFrom 複製元テンプレート ID（任意）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return フォーム画面テンプレート名
   */
  @GetMapping("/new")
  public String newForm(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long copyFrom,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (copyFrom != null) {
      IssueTemplateDto source = apiClient.getIssueTemplate(token, copyFrom);
      UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
      List<ProjectDto> projects = apiClient.listProjects(token);
      Long effectiveProjectId = source.projectId();
      if (effectiveProjectId == null && (currentUser == null || !currentUser.admin())) {
        effectiveProjectId =
            projectId != null ? projectId : (projects.isEmpty() ? null : projects.get(0).id());
      }
      IssueTemplateDto copied =
          new IssueTemplateDto(
              null,
              effectiveProjectId,
              source.projectName(),
              source.name() + MessageResolver.msg("issueTemplate.label.copySuffix"),
              source.description(),
              source.active(),
              null,
              null,
              source.items(),
              null,
              null);
      populateFormModel(token, session, model, copied, effectiveProjectId);
      return "issue-templates/form";
    }
    populateFormModel(token, session, model, null, projectId);
    return "issue-templates/form";
  }

  /**
   * 既存テンプレート編集フォームを表示します。
   *
   * @param id テンプレート ID
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return フォーム画面テンプレート名
   */
  @GetMapping("/{id}/edit")
  public String editForm(@PathVariable Long id, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    IssueTemplateDto template = apiClient.getIssueTemplate(token, id);
    populateFormModel(token, session, model, template, template.projectId());
    return "issue-templates/form";
  }

  /**
   * 新しいチケットテンプレートを登録します。
   *
   * @param projectId 対象プロジェクト ID（未指定時はグローバル）
   * @param name テンプレート名
   * @param description 説明
   * @param active 有効フラグ
   * @param itemTrackerId 明細トラッカー ID 配列
   * @param itemStatusId 明細ステータス ID 配列
   * @param itemPriorityId 明細優先度 ID 配列
   * @param itemSubject 明細題名配列
   * @param itemDescription 明細説明配列
   * @param itemEstimatedHours 明細予定工数配列
   * @param session HTTP セッション
   * @param model 画面モデル
   * @param redirectAttributes フラッシュ属性
   * @return 遷移先
   */
  @PostMapping
  public String create(
      @RequestParam(required = false) Long projectId,
      @RequestParam String name,
      @RequestParam(required = false) String description,
      @RequestParam(defaultValue = "false") boolean active,
      @RequestParam(required = false) List<Long> itemTrackerId,
      @RequestParam(required = false) List<Long> itemStatusId,
      @RequestParam(required = false) List<Long> itemPriorityId,
      @RequestParam(required = false) List<String> itemSubject,
      @RequestParam(required = false) List<String> itemDescription,
      @RequestParam(required = false) List<BigDecimal> itemEstimatedHours,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      IssueTemplateRequest request =
          buildTemplateRequest(
              projectId,
              name,
              description,
              active,
              itemTrackerId,
              itemStatusId,
              itemPriorityId,
              itemSubject,
              itemDescription,
              itemEstimatedHours);
      apiClient.createIssueTemplate(token, request);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issueTemplate.msg.created"));
      return "redirect:/issue-templates";
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      IssueTemplateDto draft =
          buildDraftTemplateDto(
              null,
              projectId,
              name,
              description,
              active,
              itemTrackerId,
              itemStatusId,
              itemPriorityId,
              itemSubject,
              itemDescription,
              itemEstimatedHours);
      populateFormModel(token, session, model, draft, projectId);
      return "issue-templates/form";
    }
  }

  /**
   * 既存のチケットテンプレートを更新します。
   *
   * @param id テンプレート ID
   * @param projectId 対象プロジェクト ID（未指定時はグローバル）
   * @param name テンプレート名
   * @param description 説明
   * @param active 有効フラグ
   * @param itemTrackerId 明細トラッカー ID 配列
   * @param itemStatusId 明細ステータス ID 配列
   * @param itemPriorityId 明細優先度 ID 配列
   * @param itemSubject 明細題名配列
   * @param itemDescription 明細説明配列
   * @param itemEstimatedHours 明細予定工数配列
   * @param session HTTP セッション
   * @param model 画面モデル
   * @param redirectAttributes フラッシュ属性
   * @return 遷移先
   */
  @PostMapping("/{id}")
  public String update(
      @PathVariable Long id,
      @RequestParam(required = false) Long projectId,
      @RequestParam String name,
      @RequestParam(required = false) String description,
      @RequestParam(defaultValue = "false") boolean active,
      @RequestParam(required = false) List<Long> itemTrackerId,
      @RequestParam(required = false) List<Long> itemStatusId,
      @RequestParam(required = false) List<Long> itemPriorityId,
      @RequestParam(required = false) List<String> itemSubject,
      @RequestParam(required = false) List<String> itemDescription,
      @RequestParam(required = false) List<BigDecimal> itemEstimatedHours,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      IssueTemplateRequest request =
          buildTemplateRequest(
              projectId,
              name,
              description,
              active,
              itemTrackerId,
              itemStatusId,
              itemPriorityId,
              itemSubject,
              itemDescription,
              itemEstimatedHours);
      apiClient.updateIssueTemplate(token, id, request);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issueTemplate.msg.updated"));
      return "redirect:/issue-templates";
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      IssueTemplateDto draft =
          buildDraftTemplateDto(
              id,
              projectId,
              name,
              description,
              active,
              itemTrackerId,
              itemStatusId,
              itemPriorityId,
              itemSubject,
              itemDescription,
              itemEstimatedHours);
      populateFormModel(token, session, model, draft, projectId);
      return "issue-templates/form";
    }
  }

  /**
   * チケットテンプレートを削除します。
   *
   * @param id テンプレート ID
   * @param session HTTP セッション
   * @param redirectAttributes フラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.deleteIssueTemplate(token, id);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issueTemplate.msg.deleted"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issue-templates";
  }

  private void populateFormModel(
      String token,
      HttpSession session,
      Model model,
      IssueTemplateDto template,
      Long selectedProjectId) {
    MasterResponse masters = apiClient.getMasters(token);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("masters", masters);
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("template", template);
    model.addAttribute("selectedProjectId", selectedProjectId);
  }

  private IssueTemplateDto buildDraftTemplateDto(
      Long id,
      Long projectId,
      String name,
      String description,
      boolean active,
      List<Long> trackerIds,
      List<Long> statusIds,
      List<Long> priorityIds,
      List<String> subjects,
      List<String> descriptions,
      List<BigDecimal> estimatedHoursList) {
    List<IssueTemplateItemDto> items = new ArrayList<>();
    int count = subjects != null ? subjects.size() : 0;
    for (int i = 0; i < count; i++) {
      String subject = subjects.get(i);
      Long trackerId = trackerIds != null && i < trackerIds.size() ? trackerIds.get(i) : null;
      Long statusId = statusIds != null && i < statusIds.size() ? statusIds.get(i) : null;
      Long priorityId = priorityIds != null && i < priorityIds.size() ? priorityIds.get(i) : null;
      String itemDesc =
          descriptions != null && i < descriptions.size() ? descriptions.get(i) : null;
      BigDecimal est =
          estimatedHoursList != null && i < estimatedHoursList.size()
              ? estimatedHoursList.get(i)
              : null;
      items.add(
          new IssueTemplateItemDto(
              null,
              i + 1,
              trackerId,
              null,
              statusId,
              null,
              priorityId,
              null,
              subject,
              itemDesc,
              est));
    }
    return new IssueTemplateDto(
        id, projectId, null, name, description, active, null, null, items, null, null);
  }

  private IssueTemplateRequest buildTemplateRequest(
      Long projectId,
      String name,
      String description,
      boolean active,
      List<Long> trackerIds,
      List<Long> statusIds,
      List<Long> priorityIds,
      List<String> subjects,
      List<String> descriptions,
      List<BigDecimal> estimatedHoursList) {
    List<IssueTemplateItemRequest> items = new ArrayList<>();
    int count = subjects != null ? subjects.size() : 0;
    for (int i = 0; i < count; i++) {
      String subject = subjects.get(i);
      if (subject == null || subject.isBlank()) {
        continue;
      }
      Long trackerId = trackerIds != null && i < trackerIds.size() ? trackerIds.get(i) : null;
      Long statusId = statusIds != null && i < statusIds.size() ? statusIds.get(i) : null;
      Long priorityId = priorityIds != null && i < priorityIds.size() ? priorityIds.get(i) : null;
      String itemDesc =
          descriptions != null && i < descriptions.size() ? descriptions.get(i) : null;
      BigDecimal est =
          estimatedHoursList != null && i < estimatedHoursList.size()
              ? estimatedHoursList.get(i)
              : null;
      items.add(
          new IssueTemplateItemRequest(
              items.size() + 1, trackerId, statusId, priorityId, subject, itemDesc, est));
    }
    return new IssueTemplateRequest(projectId, name, description, active, items);
  }
}
