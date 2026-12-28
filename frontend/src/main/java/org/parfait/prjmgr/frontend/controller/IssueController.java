package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueItemOverride;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueCsvImportRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueCsvImportResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueExportRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueJournalDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec.ParsedCsvResult;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.WebUtils;

/** チケット・履歴・関連・ウォッチャー管理画面を担当するコントローラ。 */
@Controller
@RequestMapping("/issues")
public class IssueController {

  private static final Logger log = LoggerFactory.getLogger(IssueController.class);

  /** テンプレート一括起票フォームのワンタイム送信トークン集合を保持するセッション属性キー。 */
  static final String BULK_SUBMISSION_TOKENS_SESSION_KEY = "BULK_CREATE_SUBMISSION_TOKENS";

  /** 複数タブ併用を許容しつつセッション肥大化を防ぐための有効トークン保持上限。 */
  private static final int MAX_BULK_SUBMISSION_TOKENS = 10;

  /** チケット一覧で許容する 1 ページあたり表示件数の選択肢。 */
  private static final List<Integer> ALLOWED_PAGE_SIZES = List.of(20, 50, 100, 200, 500);

  /** チケット一覧の既定 1 ページあたり表示件数。 */
  private static final int DEFAULT_PAGE_SIZE = 20;

  /** チケット一覧の検索条件パラメータ名一覧。 */
  private static final List<String> ISSUE_FILTER_PARAMS =
      List.of(
          "projectId",
          "statusId",
          "trackerId",
          "priorityId",
          "assignee",
          "assigneeGroupId",
          "keyword",
          "page",
          "size");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;
  private final MarkdownRenderer markdownRenderer;
  private final IssueCsvCodec issueCsvCodec;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   * @param markdownRenderer マークダウン変換・サニタイズサービス
   * @param issueCsvCodec CSV エンコード／デコードサービス
   */
  public IssueController(
      BackendApiClient apiClient,
      SessionAuthHelper sessionAuthHelper,
      MarkdownRenderer markdownRenderer,
      IssueCsvCodec issueCsvCodec) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
    this.markdownRenderer = markdownRenderer;
    this.issueCsvCodec = issueCsvCodec;
  }

  /**
   * 検索条件およびページングに応じてチケット一覧画面を表示します。
   *
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス条件（"open" / "all" / ステータス ID、未指定時は既定 "open"）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeGroupId 担当グループ ID または "unassigned"（任意）
   * @param keyword 検索キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return チケット一覧画面テンプレート名
   */
  @GetMapping
  public String list(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) String statusId,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) String assignee,
      @RequestParam(required = false) String assigneeGroupId,
      @RequestParam(required = false) String keyword,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(required = false) Integer size,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);

    // 明示的なリセット操作時は保存済み条件をクリアして初期 URL へリダイレクト
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_ISSUES);
      return "redirect:/issues";
    }

    // 検索パラメータ未指定時はセッションに保存された直前の条件を復元する
    boolean restoredFromSession = false;
    if (!SearchFilterSessionStore.hasAnyParam(request, ISSUE_FILTER_PARAMS)) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ISSUES);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
        statusId = SearchFilterSessionStore.getString(saved, "statusId");
        trackerId = SearchFilterSessionStore.getLong(saved, "trackerId");
        priorityId = SearchFilterSessionStore.getLong(saved, "priorityId");
        assignee = SearchFilterSessionStore.getString(saved, "assignee");
        keyword = SearchFilterSessionStore.getString(saved, "keyword");
        Integer savedPage = SearchFilterSessionStore.getInteger(saved, "page");
        if (savedPage != null && savedPage >= 0) {
          page = savedPage;
        }
        size = SearchFilterSessionStore.getInteger(saved, "size");
      }
    }

    MasterResponse masters = apiClient.getMasters(token);
    Long statusIdFilter = null;
    Boolean openOnly = null;
    boolean invalidStatusFilter = false;
    String effectiveStatusId;
    if (statusId == null || statusId.isBlank()) {
      // 画面初期表示・他画面からの遷移・リセット時はデフォルトで未クローズを表示する
      effectiveStatusId = "open";
      openOnly = Boolean.TRUE;
    } else {
      String trimmedStatus = statusId.trim();
      effectiveStatusId = trimmedStatus;
      if ("open".equals(trimmedStatus)) {
        openOnly = Boolean.TRUE;
      } else if ("all".equals(trimmedStatus)) {
        openOnly = null;
      } else {
        try {
          statusIdFilter = Long.valueOf(trimmedStatus);
          if (statusIdFilter <= 0) {
            invalidStatusFilter = true;
          }
        } catch (NumberFormatException ex) {
          invalidStatusFilter = true;
        }
      }
    }

    // 統合「担当者」フィルタ解析（旧 assigneeGroupId クエリも後方互換フォールバックとして受理）
    Long assigneeIdFilter = null;
    Long groupIdFilter = null;
    boolean unassignedGroup = false;
    Boolean unassignedFilter = null;
    boolean invalidAssigneeFilter = false;
    String effectiveAssignee = "";

    if (assignee != null && !assignee.isBlank()) {
      effectiveAssignee = assignee.trim();
      ParsedAssignee parsed = parseUnifiedAssignee(effectiveAssignee, true, false);
      if (parsed.invalid()) {
        invalidAssigneeFilter = true;
      } else if (parsed.unassigned()) {
        unassignedFilter = Boolean.TRUE;
      } else {
        assigneeIdFilter = parsed.userId();
        groupIdFilter = parsed.groupId();
      }
    } else if (assigneeGroupId != null && !assigneeGroupId.isBlank()) {
      String trimmed = assigneeGroupId.trim();
      if ("unassigned".equals(trimmed)) {
        unassignedGroup = true;
        effectiveAssignee = "unassigned";
      } else {
        try {
          groupIdFilter = Long.valueOf(trimmed);
          if (groupIdFilter <= 0) {
            invalidAssigneeFilter = true;
          } else {
            effectiveAssignee = "group:" + groupIdFilter;
          }
        } catch (NumberFormatException ex) {
          invalidAssigneeFilter = true;
        }
      }
    }

    int effectivePage = Math.max(page, 0);
    int effectiveSize =
        (size != null && ALLOWED_PAGE_SIZES.contains(size)) ? size : DEFAULT_PAGE_SIZE;

    PageDto<IssueDto> issuePage;
    if (invalidStatusFilter || invalidAssigneeFilter) {
      issuePage = new PageDto<>(List.of(), effectivePage, effectiveSize, 0L, 0);
    } else {
      try {
        issuePage =
            apiClient.searchIssues(
                token,
                projectId,
                statusIdFilter,
                openOnly,
                trackerId,
                priorityId,
                assigneeIdFilter,
                groupIdFilter,
                unassignedGroup,
                unassignedFilter,
                keyword,
                Boolean.TRUE,
                effectivePage,
                effectiveSize);
        // 削除・更新により保存ページ番号が総ページ数を超えた場合は最終ページへ自動補正する
        if (effectivePage > 0
            && (issuePage.totalPages() == 0 || effectivePage >= issuePage.totalPages())) {
          effectivePage = Math.max(0, issuePage.totalPages() - 1);
          issuePage =
              apiClient.searchIssues(
                  token,
                  projectId,
                  statusIdFilter,
                  openOnly,
                  trackerId,
                  priorityId,
                  assigneeIdFilter,
                  groupIdFilter,
                  unassignedGroup,
                  unassignedFilter,
                  keyword,
                  Boolean.TRUE,
                  effectivePage,
                  effectiveSize);
        }
        // 正常に取得できた検索条件をセッションへ保存する（明示指定時または補正時）
        if (SearchFilterSessionStore.hasAnyParam(request, ISSUE_FILTER_PARAMS)
            || restoredFromSession) {
          Map<String, List<String>> toSave = new LinkedHashMap<>();
          SearchFilterSessionStore.putSingle(toSave, "projectId", projectId);
          SearchFilterSessionStore.putSingle(toSave, "statusId", effectiveStatusId);
          SearchFilterSessionStore.putSingle(toSave, "trackerId", trackerId);
          SearchFilterSessionStore.putSingle(toSave, "priorityId", priorityId);
          SearchFilterSessionStore.putSingle(toSave, "assignee", effectiveAssignee);
          SearchFilterSessionStore.putSingle(toSave, "keyword", keyword);
          SearchFilterSessionStore.putSingle(toSave, "page", effectivePage);
          SearchFilterSessionStore.putSingle(toSave, "size", effectiveSize);
          SearchFilterSessionStore.save(session, SearchFilterSessionStore.SCREEN_ISSUES, toSave);
        }
      } catch (BackendApiException ex) {
        log.warn("チケット一覧の取得に失敗しました: status={}, message={}", ex.getStatusCode(), ex.getMessage());
        if (restoredFromSession) {
          SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_ISSUES);
        }
        model.addAttribute("errorMessage", ex.getMessage());
        issuePage = new PageDto<>(List.of(), 0, effectiveSize, 0L, 0);
      }
    }
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("users", apiClient.listUsers(token));
    model.addAttribute("groups", apiClient.listGroups(token));
    model.addAttribute("masters", masters);
    model.addAttribute("issuePage", issuePage);
    model.addAttribute("projectId", projectId);
    model.addAttribute("statusId", effectiveStatusId);
    model.addAttribute("trackerId", trackerId);
    model.addAttribute("priorityId", priorityId);
    model.addAttribute("assignee", effectiveAssignee);
    model.addAttribute("assigneeGroupId", assigneeGroupId);
    model.addAttribute("keyword", keyword);
    model.addAttribute("pageSize", effectiveSize);
    model.addAttribute("allowedPageSizes", ALLOWED_PAGE_SIZES);
    return "issues/list";
  }

  /**
   * チケット新規起票フォームを表示します。
   *
   * @param projectId 初期選択するプロジェクト ID（任意）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return チケットフォーム画面テンプレート名
   */
  @GetMapping("/new")
  public String createForm(
      @RequestParam(required = false) Long projectId, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    populateFormModel(token, session, model, projectId);
    @SuppressWarnings("unchecked")
    List<ProjectDto> projects = (List<ProjectDto>) model.getAttribute("projects");
    Long effectiveProjectId =
        projectId != null
            ? projectId
            : (projects != null && !projects.isEmpty() ? projects.get(0).id() : null);
    model.addAttribute("templates", apiClient.listIssueTemplates(token, effectiveProjectId, true));
    model.addAttribute("isEdit", false);
    model.addAttribute("selectedProjectId", projectId);
    return "issues/form";
  }

  /**
   * テンプレートを用いた一括チケット起票画面を表示します。
   *
   * @param projectId 対象プロジェクト ID（任意）
   * @param templateId 初期選択テンプレート ID（任意）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return 一括チケット起票画面テンプレート名
   */
  @GetMapping("/bulk-new")
  public String bulkCreateForm(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long templateId,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    List<ProjectDto> projects = apiClient.listProjects(token);
    Long effectiveProjectId =
        projectId != null ? projectId : (projects.isEmpty() ? null : projects.get(0).id());
    List<IssueTemplateDto> templates =
        apiClient.listIssueTemplates(token, effectiveProjectId, true);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", projects);
    model.addAttribute("templates", templates);
    model.addAttribute(
        "versions",
        effectiveProjectId != null ? apiClient.listVersions(token, effectiveProjectId) : List.of());
    model.addAttribute("users", apiClient.listUsers(token));
    model.addAttribute("groups", apiClient.listGroups(token));
    model.addAttribute("selectedProjectId", effectiveProjectId);
    model.addAttribute("selectedTemplateId", templateId);
    model.addAttribute("submissionToken", issueBulkSubmissionToken(session));
    return "issues/bulk-form";
  }

  /**
   * 選択されたテンプレートと共通条件をもとに複数チケットを一括起票します。
   *
   * <p>二重クリックや並列再送によるチケット二重登録を防ぐため、フォーム表示時に発行したワンタイム送信トークンをセッション単位の排他制御下で原子的に消費してからバックエンドを呼び出します。
   *
   * @param projectId 対象プロジェクト ID
   * @param templateId テンプレート ID
   * @param versionId 対象バージョン ID（任意）
   * @param assigneeId 担当者ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param parentId 親チケット ID（任意）
   * @param createParentChildSet 1件目を親、2件目以降を子として作成するフラグ
   * @param submissionToken 二重送信防止用ワンタイムトークン
   * @param httpRequest 明細オーバーライド・変数入力を含む HTTP リクエスト
   * @param session HTTP セッション
   * @param redirectAttributes フラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/bulk-new")
  public String bulkCreate(
      @RequestParam Long projectId,
      @RequestParam Long templateId,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) String assignee,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) Long assigneeGroupId,
      @RequestParam(required = false) Long parentId,
      @RequestParam(required = false) String startDate,
      @RequestParam(defaultValue = "false") boolean createParentChildSet,
      @RequestParam(required = false) String submissionToken,
      HttpServletRequest httpRequest,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (!consumeBulkSubmissionToken(session, submissionToken)) {
      log.warn(
          "テンプレート一括登録の重複送信または無効トークンを検知して抑止しました: projectId={}, templateId={}",
          projectId,
          templateId);
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("issue.bulkCreate.error.expiredToken"));
      redirectAttributes.addAttribute("projectId", projectId);
      redirectAttributes.addAttribute("templateId", templateId);
      return "redirect:/issues/bulk-new";
    }
    try {
      LocalDate parsedStartDate =
          parseOptionalDate(startDate, MessageResolver.msg("issue.field.startDate"));
      ParsedAssignee commonAssignee = resolveFormAssignee(assignee, assigneeId, assigneeGroupId);
      Map<String, String> variables = extractVariables(httpRequest);
      List<BulkIssueItemOverride> itemOverrides = extractItemOverrides(httpRequest);
      BulkIssueCreateResponseDto result =
          apiClient.bulkCreateIssues(
              token,
              templateId,
              new BulkIssueCreateRequest(
                  projectId,
                  versionId,
                  commonAssignee.userId(),
                  commonAssignee.groupId(),
                  parentId,
                  createParentChildSet,
                  variables,
                  itemOverrides,
                  parsedStartDate));
      redirectAttributes.addFlashAttribute("bulkResult", result);
      redirectAttributes.addFlashAttribute(
          "successMessage",
          MessageResolver.msg("issue.bulkCreate.msg.created", result.createdCount()));
    } catch (IllegalArgumentException | BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    redirectAttributes.addAttribute("projectId", projectId);
    redirectAttributes.addAttribute("templateId", templateId);
    return "redirect:/issues/bulk-new";
  }

  /**
   * テンプレート一括起票用のワンタイム送信トークンを発行してセッションへ登録します。
   *
   * @param session HTTP セッション
   * @return 発行されたワンタイムトークン
   */
  @SuppressWarnings("unchecked")
  private String issueBulkSubmissionToken(HttpSession session) {
    String newToken = UUID.randomUUID().toString();
    synchronized (WebUtils.getSessionMutex(session)) {
      Object attr = session.getAttribute(BULK_SUBMISSION_TOKENS_SESSION_KEY);
      LinkedHashSet<String> tokens =
          attr instanceof LinkedHashSet<?> existing
              ? (LinkedHashSet<String>) existing
              : new LinkedHashSet<>();
      tokens.add(newToken);
      while (tokens.size() > MAX_BULK_SUBMISSION_TOKENS) {
        Iterator<String> it = tokens.iterator();
        if (it.hasNext()) {
          it.next();
          it.remove();
        }
      }
      session.setAttribute(BULK_SUBMISSION_TOKENS_SESSION_KEY, tokens);
    }
    return newToken;
  }

  /**
   * セッション内のワンタイム送信トークンを原子的に検証・消費します。
   *
   * @param session HTTP セッション
   * @param submissionToken 送信されたトークン
   * @return 有効なトークンを消費できた場合は {@code true}、未指定・無効・消費済みの場合は {@code false}
   */
  @SuppressWarnings("unchecked")
  private boolean consumeBulkSubmissionToken(HttpSession session, String submissionToken) {
    if (submissionToken == null || submissionToken.isBlank()) {
      return false;
    }
    String normalized = submissionToken.trim();
    synchronized (WebUtils.getSessionMutex(session)) {
      Object attr = session.getAttribute(BULK_SUBMISSION_TOKENS_SESSION_KEY);
      if (!(attr instanceof Set<?> rawSet)) {
        return false;
      }
      Set<String> tokens = (Set<String>) rawSet;
      return tokens.remove(normalized);
    }
  }

  /** 任意の日付入力文字列を ISO-8601（YYYY-MM-DD）として検証・変換します。 */
  private LocalDate parseOptionalDate(String raw, String fieldLabel) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return LocalDate.parse(raw.trim());
    } catch (DateTimeParseException ex) {
      throw new IllegalArgumentException(
          MessageResolver.msg("issue.error.invalidDateFormat", fieldLabel));
    }
  }

  /** リクエストパラメータからプレースホルダー変数マップを抽出します。 */
  private Map<String, String> extractVariables(HttpServletRequest request) {
    String[] varNames = request.getParameterValues("varName");
    String[] varValues = request.getParameterValues("varValue");
    if (varNames == null || varNames.length == 0) {
      return null;
    }
    Map<String, String> variables = new HashMap<>();
    for (int i = 0; i < varNames.length; i++) {
      String name = varNames[i] != null ? varNames[i].trim() : "";
      if (!name.isEmpty()) {
        String value =
            (varValues != null && i < varValues.length && varValues[i] != null) ? varValues[i] : "";
        variables.put(name, value);
      }
    }
    return variables.isEmpty() ? null : variables;
  }

  /** リクエストパラメータから明細ごとの起票対象・個別上書き設定を抽出します。 */
  private List<BulkIssueItemOverride> extractItemOverrides(HttpServletRequest request) {
    String[] itemIds = request.getParameterValues("itemTemplateItemId");
    if (itemIds == null || itemIds.length == 0) {
      return null;
    }
    Set<Long> includedIds = new HashSet<>();
    String[] includedRaw = request.getParameterValues("itemIncludedId");
    if (includedRaw != null) {
      for (String rawId : includedRaw) {
        if (rawId != null && !rawId.isBlank()) {
          includedIds.add(Long.valueOf(rawId.trim()));
        }
      }
    }
    String[] subjects = request.getParameterValues("itemSubject");
    String[] unifiedAssignees = request.getParameterValues("itemAssignee");
    String[] legacyAssigneeIds = request.getParameterValues("itemAssigneeId");
    String[] estimatedHours = request.getParameterValues("itemEstimatedHours");

    List<BulkIssueItemOverride> overrides = new ArrayList<>(itemIds.length);
    for (int i = 0; i < itemIds.length; i++) {
      Long itemId = Long.valueOf(itemIds[i].trim());
      boolean included = includedIds.contains(itemId);
      String subject = (subjects != null && i < subjects.length) ? subjects[i] : null;
      Long rowAssigneeId = null;
      Long rowAssigneeGroupId = null;
      Boolean rowClearAssignee = null;
      if (unifiedAssignees != null
          && i < unifiedAssignees.length
          && unifiedAssignees[i] != null
          && !unifiedAssignees[i].isBlank()) {
        ParsedAssignee parsed = parseUnifiedAssignee(unifiedAssignees[i], true, false);
        if (parsed.invalid()) {
          throw new IllegalArgumentException(
              MessageResolver.msg("issue.bulkCreate.error.invalidAssignee"));
        }
        if (parsed.unassigned()) {
          rowClearAssignee = Boolean.TRUE;
        } else {
          rowAssigneeId = parsed.userId();
          rowAssigneeGroupId = parsed.groupId();
        }
      } else if (legacyAssigneeIds != null
          && i < legacyAssigneeIds.length
          && legacyAssigneeIds[i] != null
          && !legacyAssigneeIds[i].isBlank()) {
        rowAssigneeId = Long.valueOf(legacyAssigneeIds[i].trim());
      }
      BigDecimal rowEstimatedHours = null;
      if (estimatedHours != null
          && i < estimatedHours.length
          && estimatedHours[i] != null
          && !estimatedHours[i].isBlank()) {
        try {
          rowEstimatedHours = new BigDecimal(estimatedHours[i].trim());
        } catch (NumberFormatException ex) {
          throw new IllegalArgumentException(
              MessageResolver.msg("issue.error.invalidEstimatedHours"));
        }
      }
      overrides.add(
          new BulkIssueItemOverride(
              itemId,
              included,
              subject,
              rowAssigneeId,
              rowAssigneeGroupId,
              rowClearAssignee,
              rowEstimatedHours));
    }
    return overrides;
  }

  /**
   * 新しいチケットを作成し、作成したチケットの詳細画面へリダイレクトします。
   *
   * @param projectId プロジェクト ID
   * @param trackerId トラッカー ID
   * @param statusId ステータス ID
   * @param priorityId 優先度 ID
   * @param parentId 親チケット ID（任意）
   * @param versionId 対象バージョン ID（任意）
   * @param subject 題名
   * @param description 説明（任意）
   * @param assigneeId 担当者ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param startDate 開始予定日（任意）
   * @param dueDate 期日（任意）
   * @param actualStartDate 開始日（実績・任意）
   * @param actualEndDate 完了日（実績・任意）
   * @param estimatedHours 予定工数（任意）
   * @param doneRatio 進捗率（既定値: 0）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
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
      @RequestParam(required = false) String assignee,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) Long assigneeGroupId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate startDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dueDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate actualStartDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate actualEndDate,
      @RequestParam(required = false) BigDecimal estimatedHours,
      @RequestParam(defaultValue = "0") Short doneRatio,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    ParsedAssignee resolved = null;
    try {
      resolved = resolveFormAssignee(assignee, assigneeId, assigneeGroupId);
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
                  resolved.userId(),
                  resolved.groupId(),
                  startDate,
                  dueDate,
                  actualStartDate,
                  actualEndDate,
                  estimatedHours,
                  doneRatio,
                  null,
                  null));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issue.msg.created", created.id()));
      log.info("チケット起票画面から作成しました: issueId={}, projectId={}", created.id(), projectId);
      return "redirect:/issues/" + created.id();
    } catch (IllegalArgumentException | BackendApiException ex) {
      // BUG-M4: エラー時に入力内容を保持したままフォームを再描画する
      populateFormModel(token, session, model, projectId);
      model.addAttribute("templates", apiClient.listIssueTemplates(token, projectId, true));
      model.addAttribute(
          "issue",
          buildDraftIssueDto(
              null,
              projectId,
              trackerId,
              statusId,
              priorityId,
              parentId,
              versionId,
              subject,
              description,
              resolved != null ? resolved.userId() : assigneeId,
              resolved != null ? resolved.groupId() : assigneeGroupId,
              startDate,
              dueDate,
              actualStartDate,
              actualEndDate,
              estimatedHours,
              doneRatio,
              0));
      model.addAttribute("isEdit", false);
      model.addAttribute("selectedProjectId", projectId);
      model.addAttribute("errorMessage", ex.getMessage());
      return "issues/form";
    }
  }

  /**
   * チケット詳細画面（更新履歴・関連チケット・ウォッチャー一覧を含む）を表示します。
   *
   * @param id チケット ID
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return チケット詳細画面テンプレート名
   */
  @GetMapping("/{id}")
  public String detail(@PathVariable Long id, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    IssueDto issue = apiClient.getIssue(token, id);
    List<IssueJournalDto> journals = apiClient.listJournals(token, id);
    String renderedDescription = markdownRenderer.render(issue.description());
    Map<Long, String> renderedJournalNotes = new LinkedHashMap<>();
    if (journals != null) {
      for (IssueJournalDto journal : journals) {
        if (journal.id() != null && journal.notes() != null && !journal.notes().isBlank()) {
          renderedJournalNotes.put(journal.id(), markdownRenderer.render(journal.notes()));
        }
      }
    }
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("issue", issue);
    model.addAttribute("renderedDescription", renderedDescription);
    model.addAttribute("journals", journals);
    model.addAttribute("renderedJournalNotes", renderedJournalNotes);
    model.addAttribute("relations", apiClient.listRelations(token, id));
    model.addAttribute("watchers", apiClient.listWatchers(token, id));
    model.addAttribute("attachments", apiClient.listIssueAttachments(token, id));
    model.addAttribute("relatedCommits", apiClient.listIssueCommits(token, id));
    model.addAttribute("users", apiClient.listUsers(token));
    return "issues/detail";
  }

  /**
   * 親チケット入力補助用に、指定 ID のチケット題名・プロジェクト名を JSON で返却します。
   *
   * @param id 参照対象のチケット ID
   * @param session HTTP セッション
   * @return チケット概要 JSON またはエラーレスポンス
   */
  @GetMapping("/{id}/summary")
  @ResponseBody
  public ResponseEntity<Map<String, Object>> getIssueSummary(
      @PathVariable Long id, HttpSession session) {
    // 非同期フェッチ用の JSON エンドポイントのため、未認証時はリダイレクトではなく 401 JSON を返す
    String token = sessionAuthHelper.getTokenOrNull(session);
    if (token == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("message", MessageResolver.msg("auth.msg.loginRequired")));
    }
    try {
      IssueDto issue = apiClient.getIssue(token, id);
      return ResponseEntity.ok(
          Map.of(
              "id", issue.id(),
              "subject", issue.subject(),
              "projectName", issue.projectName()));
    } catch (org.parfait.prjmgr.frontend.web.UnauthorizedSessionException ex) {
      sessionAuthHelper.clear(session);
      try {
        session.invalidate();
      } catch (IllegalStateException ignored) {
        // すでに無効化済み
      }
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("message", MessageResolver.msg("auth.msg.sessionExpired")));
    } catch (BackendApiException ex) {
      return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", ex.getMessage()));
    }
  }

  /**
   * チケット編集フォームを表示します。
   *
   * @param id チケット ID
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return チケットフォーム画面テンプレート名
   */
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

  /**
   * 指定されたチケットの内容を更新します。
   *
   * @param id チケット ID
   * @param projectId プロジェクト ID
   * @param trackerId トラッカー ID
   * @param statusId ステータス ID
   * @param priorityId 優先度 ID
   * @param parentId 親チケット ID（任意）
   * @param versionId 対象バージョン ID（任意）
   * @param subject 題名
   * @param description 説明（任意）
   * @param assigneeId 担当者ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param startDate 開始予定日（任意）
   * @param dueDate 期日（任意）
   * @param actualStartDate 開始日（実績・任意）
   * @param actualEndDate 完了日（実績・任意）
   * @param estimatedHours 予定工数（任意）
   * @param doneRatio 進捗率（既定値: 0）
   * @param notes 更新時コメント（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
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
      @RequestParam(required = false) String assignee,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) Long assigneeGroupId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate startDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dueDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate actualStartDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate actualEndDate,
      @RequestParam(required = false) BigDecimal estimatedHours,
      @RequestParam(defaultValue = "0") Short doneRatio,
      @RequestParam(required = false) String notes,
      @RequestParam(required = false) Integer lockVersion,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    ParsedAssignee resolved = null;
    try {
      resolved = resolveFormAssignee(assignee, assigneeId, assigneeGroupId);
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
              resolved.userId(),
              resolved.groupId(),
              startDate,
              dueDate,
              actualStartDate,
              actualEndDate,
              estimatedHours,
              doneRatio,
              notes,
              lockVersion));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issue.msg.updated"));
      return "redirect:/issues/" + id;
    } catch (IllegalArgumentException | BackendApiException ex) {
      // BUG-M4: エラー時に入力内容を保持したままフォームを再描画する
      populateFormModel(token, session, model, projectId);
      model.addAttribute(
          "issue",
          buildDraftIssueDto(
              id,
              projectId,
              trackerId,
              statusId,
              priorityId,
              parentId,
              versionId,
              subject,
              description,
              resolved != null ? resolved.userId() : assigneeId,
              resolved != null ? resolved.groupId() : assigneeGroupId,
              startDate,
              dueDate,
              actualStartDate,
              actualEndDate,
              estimatedHours,
              doneRatio,
              lockVersion != null ? lockVersion : 0));
      model.addAttribute("notes", notes);
      model.addAttribute("isEdit", true);
      model.addAttribute("selectedProjectId", projectId);
      model.addAttribute("errorMessage", ex.getMessage());
      return "issues/form";
    }
  }

  /**
   * 指定されたチケットを削除し、チケット一覧画面へリダイレクトします。
   *
   * @param id チケット ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return チケット一覧画面へのリダイレクト先
   */
  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.deleteIssue(token, id);
    redirectAttributes.addFlashAttribute(
        "successMessage", MessageResolver.msg("issue.msg.deleted"));
    return "redirect:/issues";
  }

  /**
   * チケットにコメントを投稿します。
   *
   * @param id チケット ID
   * @param notes コメント本文
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return チケット詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/journals")
  public String addComment(
      @PathVariable Long id,
      @RequestParam String notes,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.addComment(token, id, notes);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issue.comment.msg.created"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  /**
   * チケットの投稿済みコメントを編集します。
   *
   * @param id チケット ID
   * @param journalId 履歴（コメント）ID
   * @param notes 更新後のコメント本文
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return チケット詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/journals/{journalId}/edit")
  public String editComment(
      @PathVariable Long id,
      @PathVariable Long journalId,
      @RequestParam(defaultValue = "") String notes,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (notes.isBlank()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("issue.comment.error.required"));
      return "redirect:/issues/" + id;
    }
    try {
      apiClient.updateJournal(token, id, journalId, notes);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issue.comment.msg.updated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  /**
   * チケットの投稿済みコメントを削除します。
   *
   * @param id チケット ID
   * @param journalId 履歴（コメント）ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return チケット詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/journals/{journalId}/delete")
  public String deleteComment(
      @PathVariable Long id,
      @PathVariable Long journalId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.deleteJournal(token, id, journalId);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issue.comment.msg.deleted"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  /**
   * 指定チケットに関連チケットを追加します。
   *
   * @param id チケット ID
   * @param issueToId 関連先チケット ID
   * @param relationType 関連種別（既定値: {@code relates}）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return チケット詳細画面へのリダイレクト先
   */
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
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issue.relation.msg.added"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  /**
   * 指定チケットから関連チケットの紐づけを削除します。
   *
   * @param id チケット ID
   * @param relationId 関連 ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return チケット詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/relations/{relationId}/delete")
  public String deleteRelation(
      @PathVariable Long id,
      @PathVariable Long relationId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.deleteRelation(token, id, relationId);
    redirectAttributes.addFlashAttribute(
        "successMessage", MessageResolver.msg("issue.relation.msg.deleted"));
    return "redirect:/issues/" + id;
  }

  /**
   * 指定チケットにウォッチャーを追加します。
   *
   * @param id チケット ID
   * @param userId 追加対象ユーザー ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return チケット詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/watchers")
  public String addWatcher(
      @PathVariable Long id,
      @RequestParam Long userId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.addWatcher(token, id, userId);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("issue.watcher.msg.added"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  /**
   * 指定チケットからウォッチャーを削除します。
   *
   * @param id チケット ID
   * @param userId 削除対象ユーザー ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return チケット詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/watchers/{userId}/delete")
  public String removeWatcher(
      @PathVariable Long id,
      @PathVariable Long userId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.removeWatcher(token, id, userId);
    redirectAttributes.addFlashAttribute(
        "successMessage", MessageResolver.msg("issue.watcher.msg.deleted"));
    return "redirect:/issues/" + id;
  }

  /**
   * 選択された複数チケットの一括編集画面を表示します。
   *
   * @param issueIds 対象チケット ID 一覧
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @param redirectAttributes 未選択時のリダイレクト用フラッシュ属性
   * @return 一括編集画面テンプレート名または一覧へのリダイレクト先
   */
  @GetMapping("/bulk-edit")
  public String bulkEditForm(
      @RequestParam(required = false) List<Long> issueIds,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    List<Long> uniqueIds = normalizeIssueIds(issueIds);
    if (uniqueIds.isEmpty()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("issue.bulkEdit.error.emptySelection"));
      return "redirect:/issues";
    }
    try {
      populateBulkEditModel(token, session, model, uniqueIds);
      return "issues/bulk-edit";
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      return "redirect:/issues";
    }
  }

  /**
   * 選択された複数チケットの一括編集を実行します。
   *
   * @param issueIds 対象チケット ID 一覧
   * @param trackerId トラッカー ID（任意）
   * @param statusId ステータス ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeValue 担当者指定（空＝変更しない、"__CLEAR__"＝クリア、数値＝ユーザー ID）
   * @param assigneeGroupValue 担当グループ指定（空＝変更しない、"__CLEAR__"＝クリア、数値＝グループ ID）
   * @param versionValue 対象バージョン指定（空＝変更しない、"__CLEAR__"＝クリア、数値＝バージョン ID）
   * @param startDate 開始予定日（任意）
   * @param clearStartDate 開始予定日クリアフラグ
   * @param dueDate 期日（任意）
   * @param clearDueDate 期日クリアフラグ
   * @param actualStartDate 開始日（実績・任意）
   * @param clearActualStartDate 開始日クリアフラグ
   * @param actualEndDate 完了日（実績・任意）
   * @param clearActualEndDate 完了日クリアフラグ
   * @param estimatedHours 予定工数（任意）
   * @param clearEstimatedHours 予定工数クリアフラグ
   * @param doneRatio 進捗率（任意）
   * @param notes 更新コメント（任意）
   * @param session HTTP セッション
   * @param model エラー再表示用モデル
   * @param redirectAttributes 結果フィードバック用フラッシュ属性
   * @return チケット一覧へのリダイレクト先または一括編集画面テンプレート名
   */
  @PostMapping("/bulk-edit")
  public String bulkEdit(
      @RequestParam(required = false) List<Long> issueIds,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long statusId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) String assignee,
      @RequestParam(required = false) String assigneeValue,
      @RequestParam(required = false) String assigneeGroupValue,
      @RequestParam(required = false) String versionValue,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate startDate,
      @RequestParam(defaultValue = "false") boolean clearStartDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dueDate,
      @RequestParam(defaultValue = "false") boolean clearDueDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate actualStartDate,
      @RequestParam(defaultValue = "false") boolean clearActualStartDate,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate actualEndDate,
      @RequestParam(defaultValue = "false") boolean clearActualEndDate,
      @RequestParam(required = false) BigDecimal estimatedHours,
      @RequestParam(defaultValue = "false") boolean clearEstimatedHours,
      @RequestParam(required = false) Short doneRatio,
      @RequestParam(required = false) String notes,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    List<Long> uniqueIds = normalizeIssueIds(issueIds);
    if (uniqueIds.isEmpty()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("issue.bulkEdit.error.emptySelection"));
      return "redirect:/issues";
    }
    boolean clearAssignee;
    Long assigneeId;
    boolean clearAssigneeGroup;
    Long assigneeGroupId;
    if (assignee != null && !assignee.isBlank()) {
      ParsedAssignee parsed = parseUnifiedAssignee(assignee, false, true);
      if (parsed.invalid()) {
        model.addAttribute("errorMessage", MessageResolver.msg("issue.error.invalidAssignee"));
        populateBulkEditModel(token, session, model, uniqueIds);
        return "issues/bulk-edit";
      }
      if (parsed.clear()) {
        clearAssignee = true;
        clearAssigneeGroup = true;
        assigneeId = null;
        assigneeGroupId = null;
      } else {
        clearAssignee = false;
        clearAssigneeGroup = false;
        assigneeId = parsed.userId();
        assigneeGroupId = parsed.groupId();
      }
    } else {
      clearAssignee = "__CLEAR__".equals(assigneeValue);
      assigneeId = parseOptionalId(assigneeValue);
      clearAssigneeGroup = "__CLEAR__".equals(assigneeGroupValue);
      assigneeGroupId = parseOptionalId(assigneeGroupValue);
    }
    boolean clearVersion = "__CLEAR__".equals(versionValue);
    Long versionId = parseOptionalId(versionValue);

    IssueBulkEditRequest request =
        new IssueBulkEditRequest(
            uniqueIds,
            trackerId,
            statusId,
            priorityId,
            assigneeId,
            clearAssignee,
            assigneeGroupId,
            clearAssigneeGroup,
            versionId,
            clearVersion,
            clearStartDate ? null : startDate,
            clearStartDate,
            clearDueDate ? null : dueDate,
            clearDueDate,
            clearActualStartDate ? null : actualStartDate,
            clearActualStartDate,
            clearActualEndDate ? null : actualEndDate,
            clearActualEndDate,
            clearEstimatedHours ? null : estimatedHours,
            clearEstimatedHours,
            doneRatio,
            notes);
    try {
      IssueBulkEditResponseDto response = apiClient.bulkEditIssues(token, request);
      redirectAttributes.addFlashAttribute(
          "successMessage",
          MessageResolver.msg("issue.bulkEdit.msg.updated", response.updatedCount()));
      return "redirect:/issues";
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      if (!ex.getDetails().isEmpty()) {
        model.addAttribute("errorDetails", ex.getDetails());
      }
      populateBulkEditModel(token, session, model, uniqueIds);
      return "issues/bulk-edit";
    }
  }

  /**
   * 選択された複数チケットを UTF-8 BOM 付き CSV ファイルとしてダウンロードします。
   *
   * @param issueIds 選択チケット ID 一覧
   * @param session HTTP セッション
   * @param redirectAttributes 未選択・エラー時のフラッシュ属性
   * @return CSV ダウンロードレスポンス、または未選択時は一覧へのリダイレクト応答
   */
  @PostMapping("/export")
  public Object exportCsv(
      @RequestParam(required = false) List<Long> issueIds,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    List<Long> uniqueIds = normalizeIssueIds(issueIds);
    if (uniqueIds.isEmpty()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("csv.export.error.emptySelection"));
      return "redirect:/issues";
    }
    try {
      List<IssueExportRowDto> rows = apiClient.exportIssues(token, uniqueIds);
      byte[] csvBytes = issueCsvCodec.encodeExport(rows);
      String filename =
          "issues-"
              + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
              + ".csv";
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
      headers.setContentDisposition(
          ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build());
      return new ResponseEntity<>(csvBytes, headers, HttpStatus.OK);
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      return "redirect:/issues";
    }
  }

  /**
   * チケット CSV 一括インポート画面を表示します。
   *
   * @param projectId 初期選択するデフォルトプロジェクト ID（任意）
   * @param session HTTP セッション
   * @param model 画面モデル
   * @return CSV インポート画面テンプレート名
   */
  @GetMapping("/import")
  public String importForm(
      @RequestParam(required = false) Long projectId, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    populateImportModel(token, session, model, projectId, "CREATE_ONLY");
    return "issues/import";
  }

  /**
   * CSV インポート用のサンプルテンプレート CSV（UTF-8 BOM 付き）をダウンロードします。
   *
   * @param projectId サンプル行へ設定するプロジェクト ID（任意）
   * @param session HTTP セッション
   * @return テンプレート CSV ダウンロードレスポンス
   */
  @GetMapping("/import/template")
  @ResponseBody
  public ResponseEntity<byte[]> downloadImportTemplate(
      @RequestParam(required = false) Long projectId, HttpSession session) {
    String token = sessionAuthHelper.requireToken(session);
    String sampleIdentifier = "demo-project";
    List<ProjectDto> projects = apiClient.listProjects(token);
    if (projects != null && !projects.isEmpty()) {
      sampleIdentifier = projects.get(0).identifier();
      if (projectId != null) {
        for (ProjectDto p : projects) {
          if (projectId.equals(p.id())) {
            sampleIdentifier = p.identifier();
            break;
          }
        }
      }
    }
    byte[] csvBytes = issueCsvCodec.encodeTemplate(sampleIdentifier);
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
    headers.setContentDisposition(
        ContentDisposition.attachment()
            .filename("issues-import-template.csv", StandardCharsets.UTF_8)
            .build());
    return new ResponseEntity<>(csvBytes, headers, HttpStatus.OK);
  }

  /**
   * アップロードされた CSV ファイルからチケットを一括インポートします。
   *
   * @param file アップロードされた CSV ファイル
   * @param mode 取り込みモード（"CREATE_ONLY" または "UPSERT"）
   * @param defaultProjectId プロジェクト列省略時のデフォルトプロジェクト ID（任意）
   * @param session HTTP セッション
   * @param model 画面モデル
   * @return CSV インポート画面テンプレート名
   */
  @PostMapping("/import")
  public String importCsv(
      @RequestParam(name = "file", required = false) MultipartFile file,
      @RequestParam(defaultValue = "CREATE_ONLY") String mode,
      @RequestParam(required = false) Long defaultProjectId,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    String normalizedMode = "UPSERT".equalsIgnoreCase(mode) ? "UPSERT" : "CREATE_ONLY";
    populateImportModel(token, session, model, defaultProjectId, normalizedMode);

    if (file == null || file.isEmpty()) {
      model.addAttribute("errorMessage", MessageResolver.msg("csv.import.error.emptyFile"));
      return "issues/import";
    }
    String originalFilename = file.getOriginalFilename();
    if (originalFilename != null
        && !originalFilename.isBlank()
        && !originalFilename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
      model.addAttribute("errorMessage", MessageResolver.msg("csv.import.error.invalidExtension"));
      return "issues/import";
    }
    if (file.getSize() > IssueCsvCodec.MAX_IMPORT_FILE_SIZE_BYTES) {
      model.addAttribute("errorMessage", MessageResolver.msg("csv.error.maxSize"));
      return "issues/import";
    }

    try {
      byte[] bytes = file.getBytes();
      ParsedCsvResult parsed = issueCsvCodec.parseImport(bytes);
      IssueCsvImportRequest request =
          new IssueCsvImportRequest(
              normalizedMode, defaultProjectId, parsed.presentColumns(), parsed.rows());
      IssueCsvImportResponseDto result = apiClient.importIssuesCsv(token, request);
      model.addAttribute("importResult", result);
      model.addAttribute(
          "successMessage",
          MessageResolver.msg(
              "csv.import.msg.success",
              result.totalCount(),
              result.createdCount(),
              result.updatedCount()));
    } catch (IllegalArgumentException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
    } catch (IOException ex) {
      log.warn("CSVファイル読み込みに失敗しました", ex);
      model.addAttribute("errorMessage", MessageResolver.msg("csv.import.error.readFailed"));
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      if (!ex.getDetails().isEmpty()) {
        model.addAttribute("errorDetails", ex.getDetails());
      }
    }
    return "issues/import";
  }

  private void populateImportModel(
      String token, HttpSession session, Model model, Long defaultProjectId, String mode) {
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("defaultProjectId", defaultProjectId);
    model.addAttribute("mode", mode);
  }

  /**
   * 統合「担当者」パラメータの解析結果。
   *
   * @param userId 個人ユーザー ID（未指定時は null）
   * @param groupId 担当グループ ID（未指定時は null）
   * @param unassigned 未割り当て指定フラグ
   * @param clear クリア指定フラグ
   * @param invalid 形式不正フラグ
   */
  private record ParsedAssignee(
      Long userId, Long groupId, boolean unassigned, boolean clear, boolean invalid) {}

  /**
   * 統合「担当者」パラメータ文字列（{@code "" / user:<id> / group:<id> / unassigned / __CLEAR__}）を解析します。
   *
   * @param raw 入力値
   * @param allowUnassigned {@code "unassigned"} を許容する場合は true
   * @param allowClear {@code "__CLEAR__"} を許容する場合は true
   * @return 解析結果
   */
  private ParsedAssignee parseUnifiedAssignee(
      String raw, boolean allowUnassigned, boolean allowClear) {
    if (raw == null || raw.isBlank()) {
      return new ParsedAssignee(null, null, false, false, false);
    }
    String trimmed = raw.trim();
    if (allowUnassigned && "unassigned".equals(trimmed)) {
      return new ParsedAssignee(null, null, true, false, false);
    }
    if (allowClear && "__CLEAR__".equals(trimmed)) {
      return new ParsedAssignee(null, null, false, true, false);
    }
    if (trimmed.startsWith("user:")) {
      Long id = parsePositiveId(trimmed.substring("user:".length()));
      return id != null
          ? new ParsedAssignee(id, null, false, false, false)
          : new ParsedAssignee(null, null, false, false, true);
    }
    if (trimmed.startsWith("group:")) {
      Long id = parsePositiveId(trimmed.substring("group:".length()));
      return id != null
          ? new ParsedAssignee(null, id, false, false, false)
          : new ParsedAssignee(null, null, false, false, true);
    }
    return new ParsedAssignee(null, null, false, false, true);
  }

  /**
   * フォーム送信の統合 {@code assignee} または旧 {@code assigneeId} / {@code assigneeGroupId} から排他担当者を解決します。
   *
   * @param assignee 統合担当者パラメータ
   * @param legacyAssigneeId 旧担当者ユーザー ID（後方互換）
   * @param legacyAssigneeGroupId 旧担当グループ ID（後方互換）
   * @return 解決結果
   */
  private ParsedAssignee resolveFormAssignee(
      String assignee, Long legacyAssigneeId, Long legacyAssigneeGroupId) {
    if (assignee != null && !assignee.isBlank()) {
      ParsedAssignee parsed = parseUnifiedAssignee(assignee, false, false);
      if (parsed.invalid()) {
        throw new IllegalArgumentException(
            MessageResolver.msg("issue.error.invalidAssigneeFormat"));
      }
      return parsed;
    }
    if (legacyAssigneeId != null && legacyAssigneeGroupId != null) {
      throw new IllegalArgumentException(MessageResolver.msg("issue.error.assigneeExclusive"));
    }
    return new ParsedAssignee(legacyAssigneeId, legacyAssigneeGroupId, false, false, false);
  }

  private Long parsePositiveId(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      long parsed = Long.parseLong(raw.trim());
      return parsed > 0 ? parsed : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  /**
   * 選択されたチケット ID リストを重複排除・正の整数のみに正規化します。
   *
   * @param issueIds 生のチケット ID リスト
   * @return 重複排除済みのチケット ID リスト
   */
  private List<Long> normalizeIssueIds(List<Long> issueIds) {
    if (issueIds == null || issueIds.isEmpty()) {
      return List.of();
    }
    List<Long> result = new ArrayList<>();
    Set<Long> seen = new HashSet<>();
    for (Long id : issueIds) {
      if (id != null && id > 0 && seen.add(id)) {
        result.add(id);
      }
    }
    return result;
  }

  /**
   * 任意選択値文字列から数値 ID を解析します（空または "__CLEAR__" の場合は null）。
   *
   * @param value フォーム送信値
   * @return 解析した ID または null
   */
  private Long parseOptionalId(String value) {
    if (value == null || value.isBlank() || "__CLEAR__".equals(value)) {
      return null;
    }
    try {
      return Long.valueOf(value.trim());
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  /**
   * 一括編集画面の共通モデル（選択チケット一覧・マスタ・単一プロジェクト判定・バージョン候補）を設定します。
   *
   * @param token JWT トークン
   * @param session HTTP セッション
   * @param model モデル
   * @param issueIds 選択チケット ID 一覧
   */
  private void populateBulkEditModel(
      String token, HttpSession session, Model model, List<Long> issueIds) {
    List<IssueDto> selectedIssues = apiClient.getIssuesByIds(token, issueIds);
    Set<Long> projectIds = new HashSet<>();
    for (IssueDto issue : selectedIssues) {
      projectIds.add(issue.projectId());
    }
    boolean singleProject = projectIds.size() == 1;
    Long singleProjectId = singleProject ? projectIds.iterator().next() : null;
    populateFormModel(token, session, model, singleProjectId);
    model.addAttribute("selectedIssues", selectedIssues);
    model.addAttribute("singleProject", singleProject);
    if (!singleProject) {
      model.addAttribute("versions", List.of());
    }
  }

  /** エラー再描画用に入力済みフォーム値を保持した一時 IssueDto を組み立てます。 */
  private IssueDto buildDraftIssueDto(
      Long id,
      Long projectId,
      Long trackerId,
      Long statusId,
      Long priorityId,
      Long parentId,
      Long versionId,
      String subject,
      String description,
      Long assigneeId,
      Long assigneeGroupId,
      LocalDate startDate,
      LocalDate dueDate,
      LocalDate actualStartDate,
      LocalDate actualEndDate,
      BigDecimal estimatedHours,
      Short doneRatio,
      int lockVersion) {
    return new IssueDto(
        id,
        projectId,
        null,
        trackerId,
        null,
        statusId,
        null,
        false,
        priorityId,
        null,
        parentId,
        versionId,
        null,
        subject,
        description,
        null,
        null,
        assigneeId,
        null,
        assigneeGroupId,
        null,
        startDate,
        dueDate,
        actualStartDate,
        actualEndDate,
        estimatedHours,
        doneRatio != null ? doneRatio : (short) 0,
        null,
        null,
        0,
        false,
        lockVersion);
  }

  /**
   * チケット作成／編集フォームで共通利用する選択肢データをモデルへ設定します。
   *
   * @param token JWT アクセストークン
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @param projectId バージョン一覧を取得する対象プロジェクト ID（未指定時は取得しない）
   */
  private void populateFormModel(String token, HttpSession session, Model model, Long projectId) {
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("masters", apiClient.getMasters(token));
    model.addAttribute("users", apiClient.listUsers(token));
    model.addAttribute("groups", apiClient.listGroups(token));
    if (projectId != null) {
      model.addAttribute("versions", apiClient.listVersions(token, projectId));
    }
  }
}
