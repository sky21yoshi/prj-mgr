package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsCommentRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsDetailDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsPermissionDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** ニュース（お知らせ）一覧・詳細・作成・編集・削除・コメント操作画面コントローラ。 */
@Controller
public class NewsController {

  private static final int PAGE_SIZE = 20;
  private static final List<String> GLOBAL_LIST_FILTER_PARAMS =
      List.of("scope", "projectId", "q", "page");
  private static final List<String> PROJECT_LIST_FILTER_PARAMS = List.of("q", "page");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;
  private final MarkdownRenderer markdownRenderer;

  public NewsController(
      BackendApiClient apiClient,
      SessionAuthHelper sessionAuthHelper,
      MarkdownRenderer markdownRenderer) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
    this.markdownRenderer = markdownRenderer;
  }

  /**
   * 全プロジェクト横断（＋システム全体のお知らせ）のニュース一覧画面を表示します。
   *
   * @param scope スコープ（{@code ALL} / {@code GLOBAL} / {@code PROJECT}）
   * @param projectId プロジェクト ID（任意）
   * @param q 検索キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param request HTTP リクエスト
   * @param session HTTP セッション
   * @param model 画面モデル
   * @return テンプレート名またはリダイレクト先
   */
  @GetMapping("/news")
  public String listAll(
      @RequestParam(required = false) String scope,
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) Integer page,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_NEWS);
      return "redirect:/news";
    }

    boolean hasExplicitParams =
        SearchFilterSessionStore.hasAnyParam(request, GLOBAL_LIST_FILTER_PARAMS);
    if (!hasExplicitParams) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_NEWS);
      if (!saved.isEmpty()) {
        scope = SearchFilterSessionStore.getString(saved, "scope");
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
        q = SearchFilterSessionStore.getString(saved, "q");
        page = SearchFilterSessionStore.getInteger(saved, "page");
      }
    }

    int effectivePage = page != null && page >= 0 ? page : 0;
    String effectiveScope = scope != null && !scope.isBlank() ? scope : "ALL";
    String trimmedQ = q != null && !q.isBlank() ? q.trim() : null;

    PageDto<NewsSummaryDto> newsPage =
        apiClient.listNews(token, effectiveScope, projectId, trimmedQ, effectivePage, PAGE_SIZE);
    List<ProjectDto> projects = apiClient.listProjects(token);
    NewsPermissionDto permissions = apiClient.getNewsPermissions(token, null);

    // API 呼び出し成功後にのみ検索条件をセッションへ保存する（ARCH-M4）
    if (hasExplicitParams) {
      Map<String, List<String>> toSave = new LinkedHashMap<>();
      if (scope != null && !scope.isBlank()) {
        toSave.put("scope", List.of(scope));
      }
      if (projectId != null) {
        toSave.put("projectId", List.of(String.valueOf(projectId)));
      }
      if (trimmedQ != null) {
        toSave.put("q", List.of(trimmedQ));
      }
      if (effectivePage > 0) {
        toSave.put("page", List.of(String.valueOf(effectivePage)));
      }
      SearchFilterSessionStore.save(session, SearchFilterSessionStore.SCREEN_NEWS, toSave);
    }

    model.addAttribute("project", null);
    model.addAttribute("projects", projects);
    model.addAttribute("newsPage", newsPage);
    model.addAttribute("selectedScope", effectiveScope);
    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute("q", trimmedQ != null ? trimmedQ : "");
    model.addAttribute(
        "canCreate",
        permissions != null && (permissions.canCreateGlobal() || permissions.canCreateInProject()));
    model.addAttribute("canCreateGlobal", permissions != null && permissions.canCreateGlobal());
    return "news/list";
  }

  /**
   * 特定プロジェクトに属するニュース一覧画面を表示します。
   *
   * @param projectId プロジェクト ID
   * @param q 検索キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param request HTTP リクエスト
   * @param session HTTP セッション
   * @param model 画面モデル
   * @return テンプレート名またはリダイレクト先
   */
  @GetMapping("/projects/{projectId}/news")
  public String listByProject(
      @PathVariable Long projectId,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) Integer page,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    String screenKey = SearchFilterSessionStore.projectNewsScreenKey(projectId);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, screenKey);
      return "redirect:/projects/" + projectId + "/news";
    }

    if (SearchFilterSessionStore.hasAnyParam(request, PROJECT_LIST_FILTER_PARAMS)) {
      Map<String, List<String>> toSave = new LinkedHashMap<>();
      if (q != null && !q.isBlank()) {
        toSave.put("q", List.of(q.trim()));
      }
      if (page != null && page > 0) {
        toSave.put("page", List.of(String.valueOf(page)));
      }
      SearchFilterSessionStore.save(session, screenKey, toSave);
    } else {
      Map<String, List<String>> saved = SearchFilterSessionStore.load(session, screenKey);
      if (!saved.isEmpty()) {
        q = SearchFilterSessionStore.getString(saved, "q");
        page = SearchFilterSessionStore.getInteger(saved, "page");
      }
    }

    int effectivePage = page != null && page >= 0 ? page : 0;
    String trimmedQ = q != null && !q.isBlank() ? q.trim() : null;

    ProjectDto project = apiClient.getProject(token, projectId);
    PageDto<NewsSummaryDto> newsPage =
        apiClient.listNews(token, "PROJECT", projectId, trimmedQ, effectivePage, PAGE_SIZE);
    NewsPermissionDto permissions = apiClient.getNewsPermissions(token, projectId);

    model.addAttribute("project", project);
    model.addAttribute("projects", List.of(project));
    model.addAttribute("newsPage", newsPage);
    model.addAttribute("selectedScope", "PROJECT");
    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute("q", trimmedQ != null ? trimmedQ : "");
    model.addAttribute("canCreate", permissions != null && permissions.canCreateInProject());
    model.addAttribute("canCreateGlobal", false);
    return "news/list";
  }

  /**
   * ニュース新規作成フォーム（横断）を表示します。
   *
   * @param session HTTP セッション
   * @param model 画面モデル
   * @param redirectAttributes リダイレクト属性
   * @return テンプレート名またはリダイレクト先
   */
  @GetMapping("/news/new")
  public String newGlobalForm(
      HttpSession session, Model model, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    NewsPermissionDto permissions = apiClient.getNewsPermissions(token, null);
    if (permissions == null
        || (!permissions.canCreateGlobal() && !permissions.canCreateInProject())) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("news.error.createForbidden"));
      return "redirect:/news";
    }

    List<ProjectDto> creatableProjects = filterCreatableProjects(token, permissions);
    model.addAttribute("mode", "create");
    model.addAttribute("lockedProject", null);
    model.addAttribute("creatableProjects", creatableProjects);
    model.addAttribute("canCreateGlobal", permissions.canCreateGlobal());
    model.addAttribute(
        "selectedProjectId",
        permissions.canCreateGlobal()
            ? null
            : (!creatableProjects.isEmpty() ? creatableProjects.get(0).id() : null));
    model.addAttribute("titleValue", "");
    model.addAttribute("summaryValue", "");
    model.addAttribute("contentValue", "");
    model.addAttribute("pinnedValue", false);
    return "news/form";
  }

  /**
   * ニュース新規作成フォーム（プロジェクト固定）を表示します。
   *
   * @param projectId プロジェクト ID
   * @param session HTTP セッション
   * @param model 画面モデル
   * @param redirectAttributes リダイレクト属性
   * @return テンプレート名またはリダイレクト先
   */
  @GetMapping("/projects/{projectId}/news/new")
  public String newProjectForm(
      @PathVariable Long projectId,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    ProjectDto project = apiClient.getProject(token, projectId);
    NewsPermissionDto permissions = apiClient.getNewsPermissions(token, projectId);
    if (permissions == null || !permissions.canCreateInProject()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("news.error.createProjectForbidden"));
      return "redirect:/projects/" + projectId + "/news";
    }

    model.addAttribute("mode", "create");
    model.addAttribute("lockedProject", project);
    model.addAttribute("creatableProjects", List.of(project));
    model.addAttribute("canCreateGlobal", false);
    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute("titleValue", "");
    model.addAttribute("summaryValue", "");
    model.addAttribute("contentValue", "");
    model.addAttribute("pinnedValue", false);
    return "news/form";
  }

  /**
   * 新しいニュースを登録します。
   *
   * @param projectId 対象プロジェクト ID（空の場合はシステム全体のお知らせ）
   * @param title タイトル
   * @param summary 要約
   * @param content 本文
   * @param pinned ピン留めフラグ
   * @param lockedProjectId プロジェクト固定フォームからの送信時のプロジェクト ID（任意）
   * @param session HTTP セッション
   * @param model 画面モデル
   * @param redirectAttributes リダイレクト属性
   * @return リダイレクト先またはフォーム再表示
   */
  @PostMapping("/news")
  public String create(
      @RequestParam(required = false) Long projectId,
      @RequestParam String title,
      @RequestParam(required = false) String summary,
      @RequestParam(required = false) String content,
      @RequestParam(required = false, defaultValue = "false") boolean pinned,
      @RequestParam(required = false) Long lockedProjectId,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    Long targetProjectId = lockedProjectId != null ? lockedProjectId : projectId;
    try {
      NewsDetailDto created =
          apiClient.createNews(
              token, new NewsRequest(targetProjectId, title, summary, content, pinned));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("news.msg.created"));
      return "redirect:/news/" + created.id();
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      model.addAttribute("mode", "create");
      if (lockedProjectId != null) {
        ProjectDto project = apiClient.getProject(token, lockedProjectId);
        model.addAttribute("lockedProject", project);
        model.addAttribute("creatableProjects", List.of(project));
        model.addAttribute("canCreateGlobal", false);
      } else {
        NewsPermissionDto permissions = apiClient.getNewsPermissions(token, null);
        model.addAttribute("lockedProject", null);
        model.addAttribute("creatableProjects", filterCreatableProjects(token, permissions));
        model.addAttribute("canCreateGlobal", permissions != null && permissions.canCreateGlobal());
      }
      model.addAttribute("selectedProjectId", targetProjectId);
      model.addAttribute("titleValue", title);
      model.addAttribute("summaryValue", summary != null ? summary : "");
      model.addAttribute("contentValue", content != null ? content : "");
      model.addAttribute("pinnedValue", pinned);
      return "news/form";
    }
  }

  /**
   * ニュース詳細（コメント一覧含む）を表示します。
   *
   * @param id ニュース ID
   * @param session HTTP セッション
   * @param model 画面モデル
   * @return テンプレート名
   */
  @GetMapping("/news/{id}")
  public String detail(@PathVariable Long id, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    NewsDetailDto news = apiClient.getNews(token, id);
    String renderedContent = markdownRenderer.render(news.content());
    Map<Long, String> commentHtmlMap = new HashMap<>();
    if (news.comments() != null) {
      for (var c : news.comments()) {
        commentHtmlMap.put(c.id(), markdownRenderer.render(c.content()));
      }
    }
    model.addAttribute("news", news);
    model.addAttribute("renderedContent", renderedContent);
    model.addAttribute("commentHtmlMap", commentHtmlMap);
    return "news/detail";
  }

  /**
   * ニュース編集フォームを表示します。
   *
   * @param id ニュース ID
   * @param session HTTP セッション
   * @param model 画面モデル
   * @param redirectAttributes リダイレクト属性
   * @return テンプレート名またはリダイレクト先
   */
  @GetMapping("/news/{id}/edit")
  public String editForm(
      @PathVariable Long id,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    NewsDetailDto news = apiClient.getNews(token, id);
    if (!news.canEdit()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("news.error.editForbidden"));
      return "redirect:/news/" + id;
    }

    model.addAttribute("mode", "edit");
    model.addAttribute("news", news);
    model.addAttribute("titleValue", news.title());
    model.addAttribute("summaryValue", news.summary() != null ? news.summary() : "");
    model.addAttribute("contentValue", news.content() != null ? news.content() : "");
    model.addAttribute("pinnedValue", news.pinned());
    return "news/form";
  }

  /**
   * 既存ニュースを更新します。
   *
   * @param id ニュース ID
   * @param title タイトル
   * @param summary 要約
   * @param content 本文
   * @param pinned ピン留めフラグ
   * @param session HTTP セッション
   * @param model 画面モデル
   * @param redirectAttributes リダイレクト属性
   * @return リダイレクト先またはフォーム再表示
   */
  @PostMapping("/news/{id}")
  public String update(
      @PathVariable Long id,
      @RequestParam String title,
      @RequestParam(required = false) String summary,
      @RequestParam(required = false) String content,
      @RequestParam(required = false, defaultValue = "false") boolean pinned,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateNews(token, id, new NewsRequest(null, title, summary, content, pinned));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("news.msg.updated"));
      return "redirect:/news/" + id;
    } catch (BackendApiException ex) {
      NewsDetailDto news = apiClient.getNews(token, id);
      model.addAttribute("errorMessage", ex.getMessage());
      model.addAttribute("mode", "edit");
      model.addAttribute("news", news);
      model.addAttribute("titleValue", title);
      model.addAttribute("summaryValue", summary != null ? summary : "");
      model.addAttribute("contentValue", content != null ? content : "");
      model.addAttribute("pinnedValue", pinned);
      return "news/form";
    }
  }

  /**
   * ニュースを削除します。
   *
   * @param id ニュース ID
   * @param projectId 削除元のプロジェクト ID（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト属性
   * @return リダイレクト先
   */
  @PostMapping("/news/{id}/delete")
  public String delete(
      @PathVariable Long id,
      @RequestParam(required = false) Long projectId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.deleteNews(token, id);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("news.msg.deleted"));
      if (projectId != null) {
        return "redirect:/projects/" + projectId + "/news";
      }
      return "redirect:/news";
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      return "redirect:/news/" + id;
    }
  }

  /**
   * ニュースへ新しいコメントを投稿します。
   *
   * @param id ニュース ID
   * @param content コメント本文
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト属性
   * @return 詳細画面へのリダイレクト
   */
  @PostMapping("/news/{id}/comments")
  public String addComment(
      @PathVariable Long id,
      @RequestParam String content,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.addNewsComment(token, id, new NewsCommentRequest(content));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("news.msg.commentCreated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/news/" + id + "#comments";
  }

  /**
   * ニュースコメントを編集します。
   *
   * @param id ニュース ID
   * @param commentId コメント ID
   * @param content 更新後コメント本文
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト属性
   * @return 詳細画面へのリダイレクト
   */
  @PostMapping("/news/{id}/comments/{commentId}/edit")
  public String editComment(
      @PathVariable Long id,
      @PathVariable Long commentId,
      @RequestParam String content,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateNewsComment(token, id, commentId, new NewsCommentRequest(content));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("news.msg.commentUpdated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/news/" + id + "#comment-" + commentId;
  }

  /**
   * ニュースコメントを削除します。
   *
   * @param id ニュース ID
   * @param commentId コメント ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト属性
   * @return 詳細画面へのリダイレクト
   */
  @PostMapping("/news/{id}/comments/{commentId}/delete")
  public String deleteComment(
      @PathVariable Long id,
      @PathVariable Long commentId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.deleteNewsComment(token, id, commentId);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("news.msg.commentDeleted"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/news/" + id + "#comments";
  }

  private List<ProjectDto> filterCreatableProjects(String token, NewsPermissionDto permissions) {
    if (permissions == null
        || permissions.creatableProjectIds() == null
        || permissions.creatableProjectIds().isEmpty()) {
      return List.of();
    }
    Set<Long> allowedIds = Set.copyOf(permissions.creatableProjectIds());
    return apiClient.listProjects(token).stream().filter(p -> allowedIds.contains(p.id())).toList();
  }
}
