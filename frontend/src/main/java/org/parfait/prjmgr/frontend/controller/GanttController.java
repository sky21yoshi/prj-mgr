package org.parfait.prjmgr.frontend.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GanttResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** ガントチャート画面を担当するコントローラ。 */
@Controller
@RequestMapping("/gantt")
public class GanttController {

  private static final Logger log = LoggerFactory.getLogger(GanttController.class);
  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");
  private static final int DEFAULT_LIMIT = 100;
  private static final List<Integer> ALLOWED_LIMITS = List.of(20, 50, 100, 200, 500);
  private static final List<String> FILTER_PARAMS =
      List.of(
          "projectId",
          "statusId",
          "trackerId",
          "priorityId",
          "assignee",
          "versionId",
          "keyword",
          "limit");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;
  private final ObjectMapper objectMapper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   * @param objectMapper JSON シリアライズ用マッパー
   */
  public GanttController(
      BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper, ObjectMapper objectMapper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
    this.objectMapper = objectMapper;
  }

  /**
   * 検索条件に応じたガントチャート画面を表示します。
   *
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス条件（"open" / "all" / ステータス ID、未指定時は既定 "open"）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assignee 統合担当者条件（"" / "unassigned" / "user:{id}" / "group:{id}"、任意）
   * @param versionId 対象バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return ガントチャート画面テンプレート名
   */
  @GetMapping
  public String index(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) String statusId,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) String assignee,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) Integer limit,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_GANTT);
      return "redirect:/gantt";
    }
    boolean hasExplicitParams = SearchFilterSessionStore.hasAnyParam(request, FILTER_PARAMS);
    boolean restoredFromSession = false;
    if (!hasExplicitParams) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_GANTT);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
        statusId = SearchFilterSessionStore.getString(saved, "statusId");
        trackerId = SearchFilterSessionStore.getLong(saved, "trackerId");
        priorityId = SearchFilterSessionStore.getLong(saved, "priorityId");
        assignee = SearchFilterSessionStore.getString(saved, "assignee");
        versionId = SearchFilterSessionStore.getLong(saved, "versionId");
        keyword = SearchFilterSessionStore.getString(saved, "keyword");
        limit = SearchFilterSessionStore.getInteger(saved, "limit");
      }
    }
    MasterResponse masters = apiClient.getMasters(token);
    List<ProjectDto> projects = apiClient.listProjects(token);

    // ステータス条件解析（初期表示・リセット時はチケット一覧と統一して未クローズを既定とする）
    Long statusIdFilter = null;
    Boolean openOnly = null;
    boolean invalidFilter = false;
    String effectiveStatusId;
    if (statusId == null || statusId.isBlank()) {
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
            invalidFilter = true;
          }
        } catch (NumberFormatException ex) {
          invalidFilter = true;
        }
      }
    }

    // 統合「担当者」条件解析（"" / "unassigned" / "user:{id}" / "group:{id}"）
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

    // バージョン絞り込みはプロジェクト選択時のみ有効とする
    Long effectiveVersionId = (projectId != null) ? versionId : null;
    int effectiveLimit = (limit != null && ALLOWED_LIMITS.contains(limit)) ? limit : DEFAULT_LIMIT;
    List<VersionDto> versions = List.of();
    GanttResponseDto ganttData = emptyGanttResponse(effectiveLimit);

    if (invalidFilter) {
      model.addAttribute("errorMessage", MessageResolver.msg("common.error.invalidFilter"));
    } else {
      try {
        ganttData =
            apiClient.getGantt(
                token,
                projectId,
                statusIdFilter,
                openOnly,
                trackerId,
                priorityId,
                assigneeIdFilter,
                groupIdFilter,
                null,
                unassignedFilter,
                effectiveVersionId,
                keyword,
                effectiveLimit);
        if (projectId != null) {
          versions = apiClient.listVersions(token, projectId);
        }
        if (hasExplicitParams) {
          Map<String, List<String>> toSave = new LinkedHashMap<>();
          SearchFilterSessionStore.putSingle(toSave, "projectId", projectId);
          SearchFilterSessionStore.putSingle(toSave, "statusId", effectiveStatusId);
          SearchFilterSessionStore.putSingle(toSave, "trackerId", trackerId);
          SearchFilterSessionStore.putSingle(toSave, "priorityId", priorityId);
          SearchFilterSessionStore.putSingle(toSave, "assignee", effectiveAssignee);
          SearchFilterSessionStore.putSingle(toSave, "versionId", effectiveVersionId);
          SearchFilterSessionStore.putSingle(toSave, "keyword", keyword);
          SearchFilterSessionStore.putSingle(toSave, "limit", effectiveLimit);
          SearchFilterSessionStore.save(session, SearchFilterSessionStore.SCREEN_GANTT, toSave);
        }
      } catch (BackendApiException ex) {
        log.warn(
            "ガントチャートデータの取得に失敗しました: status={}, message={}", ex.getStatusCode(), ex.getMessage());
        if (restoredFromSession) {
          SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_GANTT);
        }
        model.addAttribute("errorMessage", ex.getMessage());
      }
    }

    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("ganttData", ganttData);
    model.addAttribute("ganttDataJson", toSafeJson(ganttData));
    model.addAttribute("masters", masters);
    model.addAttribute("projects", projects);
    model.addAttribute("users", apiClient.listUsers(token));
    model.addAttribute("groups", apiClient.listGroups(token));
    model.addAttribute("versions", versions);
    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute("selectedStatusId", effectiveStatusId);
    model.addAttribute("selectedTrackerId", trackerId);
    model.addAttribute("selectedPriorityId", priorityId);
    model.addAttribute("selectedAssignee", effectiveAssignee);
    model.addAttribute("selectedVersionId", effectiveVersionId);
    model.addAttribute("keyword", keyword);
    model.addAttribute("selectedLimit", effectiveLimit);
    model.addAttribute("allowedLimits", ALLOWED_LIMITS);
    return "gantt/index";
  }

  private Long parsePositiveLong(String raw) {
    try {
      long value = Long.parseLong(raw);
      return value > 0 ? value : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private GanttResponseDto emptyGanttResponse(int limit) {
    LocalDate today = LocalDate.now(JST_ZONE);
    return new GanttResponseDto(
        today,
        today.minusMonths(1),
        today.plusMonths(1),
        0,
        limit,
        false,
        List.of(),
        List.of(),
        List.of());
  }

  private String toSafeJson(GanttResponseDto data) {
    try {
      // HTML 内の <script type="application/json"> 埋め込み時の終了タグ誤解釈を防ぐため </ をエスケープする
      return objectMapper.writeValueAsString(data).replace("</", "<\\/");
    } catch (JsonProcessingException ex) {
      log.error("ガントチャートデータの JSON シリアライズに失敗しました", ex);
      return "{\"items\":[],\"milestones\":[]}";
    }
  }
}
