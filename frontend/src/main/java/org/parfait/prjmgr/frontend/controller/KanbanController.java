package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanMoveRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanMoveResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/** カンバンボード画面およびカード移動 Ajax 中継を担当するフロントエンドコントローラ。 */
@Controller
@RequestMapping("/kanban")
public class KanbanController {

  private static final Logger log = LoggerFactory.getLogger(KanbanController.class);
  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");
  private static final List<String> FILTER_PARAMS =
      List.of(
          "projectId",
          "trackerId",
          "priorityId",
          "assignee",
          "versionId",
          "keyword",
          "includeClosed");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public KanbanController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * 指定された絞り込み条件でカンバンボード画面を表示します。
   *
   * @param projectId プロジェクト ID（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assignee 統合担当者条件（"" / "unassigned" / "user:{id}" / "group:{id}"）
   * @param versionId 対象バージョン ID（プロジェクト選択時のみ有効）
   * @param keyword 検索キーワード（任意）
   * @param includeClosed クローズ済みステータス列を表示する場合は true（既定 true）
   * @param session HTTP セッション
   * @param model 画面モデル
   * @return カンバンボードテンプレート名
   */
  @GetMapping
  public String index(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) String assignee,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) Boolean includeClosed,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_KANBAN);
      return "redirect:/kanban";
    }
    boolean hasExplicitParams = SearchFilterSessionStore.hasAnyParam(request, FILTER_PARAMS);
    boolean restoredFromSession = false;
    if (!hasExplicitParams) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_KANBAN);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
        trackerId = SearchFilterSessionStore.getLong(saved, "trackerId");
        priorityId = SearchFilterSessionStore.getLong(saved, "priorityId");
        assignee = SearchFilterSessionStore.getString(saved, "assignee");
        versionId = SearchFilterSessionStore.getLong(saved, "versionId");
        keyword = SearchFilterSessionStore.getString(saved, "keyword");
        includeClosed = SearchFilterSessionStore.getBoolean(saved, "includeClosed");
      }
    }
    MasterResponse masters = apiClient.getMasters(token);
    List<ProjectDto> projects = apiClient.listProjects(token);

    boolean effectiveIncludeClosed = includeClosed == null || includeClosed;
    boolean invalidFilter = false;
    Long assigneeIdFilter = null;
    Long groupIdFilter = null;
    Boolean unassignedFilter = null;
    String effectiveAssignee = "";

    if (assignee != null && !assignee.isBlank()) {
      effectiveAssignee = assignee.trim();
      if ("unassigned".equals(effectiveAssignee)) {
        unassignedFilter = Boolean.TRUE;
      } else if (effectiveAssignee.startsWith("user:")) {
        Long parsedId = parsePositiveLong(effectiveAssignee.substring("user:".length()));
        if (parsedId == null) {
          invalidFilter = true;
        } else {
          assigneeIdFilter = parsedId;
        }
      } else if (effectiveAssignee.startsWith("group:")) {
        Long parsedId = parsePositiveLong(effectiveAssignee.substring("group:".length()));
        if (parsedId == null) {
          invalidFilter = true;
        } else {
          groupIdFilter = parsedId;
        }
      } else {
        invalidFilter = true;
      }
    }

    Long effectiveVersionId = (projectId != null) ? versionId : null;
    List<VersionDto> versions = List.of();
    KanbanResponseDto kanbanData = emptyKanbanResponse(effectiveIncludeClosed);

    if (invalidFilter) {
      model.addAttribute("errorMessage", MessageResolver.msg("common.error.invalidFilter"));
    } else {
      try {
        kanbanData =
            apiClient.getKanban(
                token,
                projectId,
                trackerId,
                priorityId,
                assigneeIdFilter,
                groupIdFilter,
                unassignedFilter,
                effectiveVersionId,
                keyword,
                effectiveIncludeClosed,
                null);
        if (projectId != null) {
          versions = apiClient.listVersions(token, projectId);
        }
        if (hasExplicitParams) {
          Map<String, List<String>> toSave = new LinkedHashMap<>();
          SearchFilterSessionStore.putSingle(toSave, "projectId", projectId);
          SearchFilterSessionStore.putSingle(toSave, "trackerId", trackerId);
          SearchFilterSessionStore.putSingle(toSave, "priorityId", priorityId);
          SearchFilterSessionStore.putSingle(toSave, "assignee", effectiveAssignee);
          SearchFilterSessionStore.putSingle(toSave, "versionId", effectiveVersionId);
          SearchFilterSessionStore.putSingle(toSave, "keyword", keyword);
          SearchFilterSessionStore.putSingle(toSave, "includeClosed", effectiveIncludeClosed);
          SearchFilterSessionStore.save(session, SearchFilterSessionStore.SCREEN_KANBAN, toSave);
        }
      } catch (BackendApiException ex) {
        log.warn(
            "カンバンボードデータの取得に失敗しました: status={}, message={}", ex.getStatusCode(), ex.getMessage());
        if (restoredFromSession) {
          SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_KANBAN);
        }
        model.addAttribute("errorMessage", ex.getMessage());
      }
    }

    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("kanbanData", kanbanData);
    model.addAttribute("masters", masters);
    model.addAttribute("projects", projects);
    model.addAttribute("users", apiClient.listUsers(token));
    model.addAttribute("groups", apiClient.listGroups(token));
    model.addAttribute("versions", versions);
    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute("selectedTrackerId", trackerId);
    model.addAttribute("selectedPriorityId", priorityId);
    model.addAttribute("selectedAssignee", effectiveAssignee);
    model.addAttribute("selectedVersionId", effectiveVersionId);
    model.addAttribute("keyword", keyword);
    model.addAttribute("includeClosed", effectiveIncludeClosed);
    return "kanban/index";
  }

  /**
   * カンバンボード上のカード移動リクエストをバックエンド API へ中継します。
   *
   * @param issueId 対象チケット ID
   * @param request 移動先ステータス ID リクエスト
   * @param session HTTP セッション
   * @return 移動結果 JSON またはエラー JSON
   */
  @PostMapping("/issues/{issueId}/status")
  @ResponseBody
  public ResponseEntity<?> moveIssueStatus(
      @PathVariable Long issueId, @RequestBody KanbanMoveRequest request, HttpSession session) {
    Object rawToken = session.getAttribute(SessionAuthHelper.SESSION_TOKEN_KEY);
    String token = (rawToken instanceof String s) ? s : null;
    if (token == null || token.isBlank()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("message", MessageResolver.msg("auth.msg.sessionExpired")));
    }
    if (request == null || request.statusId() == null || request.statusId() <= 0) {
      return ResponseEntity.badRequest()
          .body(Map.of("message", MessageResolver.msg("kanban.error.invalidStatusId")));
    }
    try {
      KanbanMoveResponseDto response =
          apiClient.moveKanbanIssueStatus(token, issueId, request.statusId());
      return ResponseEntity.ok(response);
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
      log.warn(
          "カンバンステータス移動に失敗しました: issueId={}, status={}, message={}",
          issueId,
          ex.getStatusCode(),
          ex.getMessage());
      return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", ex.getMessage()));
    }
  }

  private KanbanResponseDto emptyKanbanResponse(boolean includeClosed) {
    return new KanbanResponseDto(LocalDate.now(JST_ZONE), includeClosed, 0, 500, false, List.of());
  }

  private Long parsePositiveLong(String raw) {
    try {
      long value = Long.parseLong(raw);
      return value > 0 ? value : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
