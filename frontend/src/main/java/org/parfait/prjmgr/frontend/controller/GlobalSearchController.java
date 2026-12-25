package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GlobalSearchItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GlobalSearchResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.service.SearchHighlightHelper;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 横断検索画面を担当するコントローラ。 */
@Controller
@RequestMapping("/search")
public class GlobalSearchController {

  private static final int PAGE_SIZE = 20;
  private static final List<String> ALL_TYPES =
      List.of("ISSUE", "WIKI", "COMMENT", "COMMIT", "NEWS", "NEWS_COMMENT");
  private static final List<String> FILTER_PARAMS =
      List.of("q", "types", "projectId", "titleOnly", "page");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;
  private final SearchHighlightHelper highlightHelper;

  public GlobalSearchController(
      BackendApiClient apiClient,
      SessionAuthHelper sessionAuthHelper,
      SearchHighlightHelper highlightHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
    this.highlightHelper = highlightHelper;
  }

  /**
   * 横断検索画面を表示します。
   *
   * @param q 検索キーワード
   * @param types 対象種別一覧
   * @param projectId 絞り込みプロジェクト ID
   * @param titleOnly タイトルのみ検索フラグ
   * @param page ページ番号（0 始まり）
   * @param request HTTP リクエスト
   * @param session HTTP セッション
   * @param model 画面モデル
   * @return テンプレート名またはリダイレクト先
   */
  @GetMapping
  public String index(
      @RequestParam(required = false) String q,
      @RequestParam(required = false) List<String> types,
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Boolean titleOnly,
      @RequestParam(required = false) Integer page,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_SEARCH);
      return "redirect:/search";
    }

    boolean hasExplicitParams = SearchFilterSessionStore.hasAnyParam(request, FILTER_PARAMS);
    boolean restoredFromSession = false;
    if (!hasExplicitParams) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_SEARCH);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        q = SearchFilterSessionStore.getString(saved, "q");
        types = SearchFilterSessionStore.getStringList(saved, "types");
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
        titleOnly = SearchFilterSessionStore.getBoolean(saved, "titleOnly");
        page = SearchFilterSessionStore.getInteger(saved, "page");
      }
    }

    String effectiveQ = q != null ? q.trim() : "";
    boolean effectiveTitleOnly = Boolean.TRUE.equals(titleOnly);
    int effectivePage = page != null && page >= 0 ? page : 0;
    List<ProjectDto> projects = apiClient.listProjects(token);

    GlobalSearchResponseDto result;
    try {
      result =
          apiClient.globalSearch(
              token, effectiveQ, types, projectId, effectiveTitleOnly, effectivePage, PAGE_SIZE);
      // API 呼び出し成功後にのみ検索条件をセッションへ保存する（ARCH-M4）
      if (hasExplicitParams) {
        Map<String, List<String>> toSave = new LinkedHashMap<>();
        if (!effectiveQ.isEmpty()) {
          toSave.put("q", List.of(effectiveQ));
        }
        if (types != null && !types.isEmpty()) {
          toSave.put("types", types);
        }
        if (projectId != null) {
          toSave.put("projectId", List.of(String.valueOf(projectId)));
        }
        if (effectiveTitleOnly) {
          toSave.put("titleOnly", List.of("true"));
        }
        if (effectivePage > 0) {
          toSave.put("page", List.of(String.valueOf(effectivePage)));
        }
        SearchFilterSessionStore.save(session, SearchFilterSessionStore.SCREEN_SEARCH, toSave);
      }
    } catch (BackendApiException ex) {
      if (restoredFromSession) {
        SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_SEARCH);
      }
      model.addAttribute("errorMessage", ex.getMessage());
      result = emptyResult(effectiveQ, projectId, effectiveTitleOnly, types);
    }

    Map<String, String> highlightedTitles = new HashMap<>();
    Map<String, String> highlightedSnippets = new HashMap<>();
    if (result != null && result.items() != null) {
      for (GlobalSearchItemDto item : result.items()) {
        String key = item.type() + ":" + item.id();
        highlightedTitles.put(key, highlightHelper.highlight(item.title(), result.terms()));
        if (item.snippet() != null && !item.snippet().isBlank()) {
          highlightedSnippets.put(key, highlightHelper.highlight(item.snippet(), result.terms()));
        }
      }
    }

    model.addAttribute("projects", projects);
    model.addAttribute("result", result);
    model.addAttribute("q", effectiveQ);
    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute("titleOnly", effectiveTitleOnly);
    model.addAttribute(
        "selectedTypes",
        result != null && result.selectedTypes() != null ? result.selectedTypes() : ALL_TYPES);
    model.addAttribute("highlightedTitles", highlightedTitles);
    model.addAttribute("highlightedSnippets", highlightedSnippets);
    return "search/index";
  }

  private GlobalSearchResponseDto emptyResult(
      String q, Long projectId, boolean titleOnly, List<String> types) {
    Map<String, Long> facets = new LinkedHashMap<>();
    for (String t : ALL_TYPES) {
      facets.put(t, 0L);
    }
    return new GlobalSearchResponseDto(
        q,
        List.of(),
        false,
        projectId,
        titleOnly,
        types != null && !types.isEmpty() ? types : ALL_TYPES,
        facets,
        0L,
        0L,
        false,
        0,
        PAGE_SIZE,
        0,
        List.of());
  }
}
