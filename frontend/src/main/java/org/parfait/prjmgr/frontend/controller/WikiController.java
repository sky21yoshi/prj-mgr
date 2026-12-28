package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiDiffDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPageListItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPageRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPermissionsDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiRevisionDto;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.service.WikiLinkPreprocessor;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** プロジェクト Wiki 画面群（一覧・詳細・作成／編集・版履歴・差分比較・復元・出力）を担当するコントローラ。 */
@Controller
@RequestMapping("/projects/{projectId}/wiki")
public class WikiController {

  private static final MediaType MARKDOWN_UTF8 =
      new MediaType("text", "markdown", StandardCharsets.UTF_8);

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;
  private final MarkdownRenderer markdownRenderer;
  private final WikiLinkPreprocessor wikiLinkPreprocessor;

  public WikiController(
      BackendApiClient apiClient,
      SessionAuthHelper sessionAuthHelper,
      MarkdownRenderer markdownRenderer,
      WikiLinkPreprocessor wikiLinkPreprocessor) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
    this.markdownRenderer = markdownRenderer;
    this.wikiLinkPreprocessor = wikiLinkPreprocessor;
  }

  /** Wiki ページ一覧画面（階層ツリー表示・キーワード検索）を表示します。 */
  @GetMapping
  public String list(
      @PathVariable Long projectId,
      @RequestParam(required = false) String q,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    ProjectDto project = apiClient.getProject(token, projectId);
    List<WikiPageListItemDto> pages = apiClient.listWikiPages(token, projectId, q);
    WikiPermissionsDto permissions = apiClient.getWikiPermissions(token, projectId);
    boolean canCreate = permissions != null && permissions.canEdit();
    model.addAttribute("project", project);
    model.addAttribute("pages", pages);
    model.addAttribute("q", q != null ? q : "");
    model.addAttribute("canCreate", canCreate);
    return "wiki/list";
  }

  /** 新規 Wiki ページ作成フォームを表示します。 */
  @GetMapping("/new")
  public String createForm(
      @PathVariable Long projectId,
      @RequestParam(required = false) String title,
      @RequestParam(required = false) Long parentId,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    WikiPermissionsDto permissions = apiClient.getWikiPermissions(token, projectId);
    if (permissions == null || !permissions.canEdit()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("wiki.error.createForbidden"));
      return "redirect:/projects/" + projectId + "/wiki";
    }
    ProjectDto project = apiClient.getProject(token, projectId);
    List<WikiPageListItemDto> allPages = apiClient.listWikiPages(token, projectId, null);
    model.addAttribute("project", project);
    model.addAttribute("isEdit", false);
    model.addAttribute("pageId", null);
    model.addAttribute("title", title != null ? title : "");
    model.addAttribute("content", "");
    model.addAttribute("parentId", parentId);
    model.addAttribute("expectedVersion", null);
    model.addAttribute("parentCandidates", allPages);
    return "wiki/form";
  }

  /** 新規 Wiki ページを作成します。 */
  @PostMapping
  public String create(
      @PathVariable Long projectId,
      @RequestParam(defaultValue = "") String title,
      @RequestParam(defaultValue = "") String content,
      @RequestParam(required = false) Long parentId,
      @RequestParam(required = false) String changeComment,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (title.isBlank()) {
      populateWikiFormOnError(
          token,
          projectId,
          null,
          title,
          content,
          parentId,
          changeComment,
          null,
          MessageResolver.msg("wiki.error.titleRequired"),
          model);
      return "wiki/form";
    }
    try {
      WikiPageDto created =
          apiClient.createWikiPage(
              token, projectId, new WikiPageRequest(title, content, parentId, changeComment, null));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("wiki.msg.created"));
      return "redirect:/projects/" + projectId + "/wiki/" + created.id();
    } catch (BackendApiException ex) {
      populateWikiFormOnError(
          token,
          projectId,
          null,
          title,
          content,
          parentId,
          changeComment,
          null,
          ex.getMessage(),
          model);
      return "wiki/form";
    }
  }

  /** Wiki ページ詳細画面を表示します。 */
  @GetMapping("/{pageId}")
  public String detail(
      @PathVariable Long projectId, @PathVariable Long pageId, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    WikiPageDto page = apiClient.getWikiPage(token, projectId, pageId);
    List<WikiPageListItemDto> allPages = apiClient.listWikiPages(token, projectId, null);
    Map<String, Long> titleToId = buildTitleToIdMap(allPages);
    String preprocessed = wikiLinkPreprocessor.preprocess(page.content(), projectId, titleToId);
    String rendered = markdownRenderer.render(preprocessed);

    model.addAttribute("page", page);
    model.addAttribute("renderedContent", rendered);
    return "wiki/detail";
  }

  /** Wiki ページ編集フォームを表示します。 */
  @GetMapping("/{pageId}/edit")
  public String editForm(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    WikiPageDto page = apiClient.getWikiPage(token, projectId, pageId);
    if (!page.canEdit()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("wiki.error.editForbidden"));
      return "redirect:/projects/" + projectId + "/wiki/" + pageId;
    }
    ProjectDto project = apiClient.getProject(token, projectId);
    List<WikiPageListItemDto> allPages = apiClient.listWikiPages(token, projectId, null);
    List<WikiPageListItemDto> candidates = excludeSelfAndDescendants(allPages, pageId);

    model.addAttribute("project", project);
    model.addAttribute("isEdit", true);
    model.addAttribute("pageId", pageId);
    model.addAttribute("title", page.title());
    model.addAttribute("content", page.content());
    model.addAttribute("parentId", page.parentId());
    model.addAttribute("expectedVersion", page.version());
    model.addAttribute("parentCandidates", candidates);
    return "wiki/form";
  }

  /** Wiki ページを更新します。 */
  @PostMapping("/{pageId}/edit")
  public String update(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @RequestParam(defaultValue = "") String title,
      @RequestParam(defaultValue = "") String content,
      @RequestParam(required = false) Long parentId,
      @RequestParam(required = false) String changeComment,
      @RequestParam(required = false) Integer expectedVersion,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (title.isBlank()) {
      populateWikiFormOnError(
          token,
          projectId,
          pageId,
          title,
          content,
          parentId,
          changeComment,
          expectedVersion,
          MessageResolver.msg("wiki.error.titleRequired"),
          model);
      return "wiki/form";
    }
    try {
      WikiPageDto updated =
          apiClient.updateWikiPage(
              token,
              projectId,
              pageId,
              new WikiPageRequest(title, content, parentId, changeComment, expectedVersion));
      String message =
          updated.unchanged()
              ? MessageResolver.msg("wiki.msg.unchanged")
              : MessageResolver.msg("wiki.msg.updated");
      redirectAttributes.addFlashAttribute("successMessage", message);
      return "redirect:/projects/" + projectId + "/wiki/" + pageId;
    } catch (BackendApiException ex) {
      populateWikiFormOnError(
          token,
          projectId,
          pageId,
          title,
          content,
          parentId,
          changeComment,
          expectedVersion,
          ex.getMessage(),
          model);
      return "wiki/form";
    }
  }

  /** Wiki ページを削除します。 */
  @PostMapping("/{pageId}/delete")
  public String delete(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.deleteWikiPage(token, projectId, pageId);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("wiki.msg.deleted"));
      return "redirect:/projects/" + projectId + "/wiki";
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      return "redirect:/projects/" + projectId + "/wiki/" + pageId;
    }
  }

  /** Wiki ページの版履歴一覧を表示します。 */
  @GetMapping("/{pageId}/revisions")
  public String revisions(
      @PathVariable Long projectId, @PathVariable Long pageId, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    WikiPageDto page = apiClient.getWikiPage(token, projectId, pageId);
    List<WikiRevisionDto> revisions = apiClient.listWikiRevisions(token, projectId, pageId);
    model.addAttribute("page", page);
    model.addAttribute("revisions", revisions);
    model.addAttribute("selectedRevision", null);
    model.addAttribute("renderedRevisionContent", "");
    return "wiki/revisions";
  }

  /** Wiki ページの過去版内容を表示します。 */
  @GetMapping("/{pageId}/revisions/{version}")
  public String revisionDetail(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @PathVariable int version,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    WikiPageDto page = apiClient.getWikiPage(token, projectId, pageId);
    List<WikiRevisionDto> revisions = apiClient.listWikiRevisions(token, projectId, pageId);
    WikiRevisionDto selected = apiClient.getWikiRevision(token, projectId, pageId, version);
    List<WikiPageListItemDto> allPages = apiClient.listWikiPages(token, projectId, null);
    String preprocessed =
        wikiLinkPreprocessor.preprocess(selected.content(), projectId, buildTitleToIdMap(allPages));
    String rendered = markdownRenderer.render(preprocessed);

    model.addAttribute("page", page);
    model.addAttribute("revisions", revisions);
    model.addAttribute("selectedRevision", selected);
    model.addAttribute("renderedRevisionContent", rendered);
    return "wiki/revisions";
  }

  /** Wiki ページの 2 版間差分比較画面を表示します。 */
  @GetMapping("/{pageId}/diff")
  public String diff(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @RequestParam int fromVersion,
      @RequestParam int toVersion,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    WikiPageDto page = apiClient.getWikiPage(token, projectId, pageId);
    WikiDiffDto diff =
        apiClient.diffWikiRevisions(token, projectId, pageId, fromVersion, toVersion);
    model.addAttribute("page", page);
    model.addAttribute("diff", diff);
    return "wiki/diff";
  }

  /** 指定過去版の内容へページを復元します。 */
  @PostMapping("/{pageId}/revisions/{version}/restore")
  public String restore(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @PathVariable int version,
      @RequestParam(required = false) Integer expectedVersion,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      WikiPageDto restored =
          apiClient.restoreWikiRevision(token, projectId, pageId, version, expectedVersion);
      String message =
          (restored != null && restored.unchanged())
              ? MessageResolver.msg("wiki.msg.unchanged")
              : MessageResolver.msg("wiki.msg.restored", version);
      redirectAttributes.addFlashAttribute("successMessage", message);
      return "redirect:/projects/" + projectId + "/wiki/" + pageId;
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      return "redirect:/projects/" + projectId + "/wiki/" + pageId + "/revisions/" + version;
    }
  }

  /** Wiki ページをマークダウンファイル（.md）としてダウンロードします。 */
  @GetMapping("/{pageId}/export")
  public ResponseEntity<byte[]> export(
      @PathVariable Long projectId, @PathVariable Long pageId, HttpSession session) {
    String token = sessionAuthHelper.requireToken(session);
    // バックエンドの Content-Disposition ヘッダーを中継し、getWikiPage の重複呼び出しを解消する
    ResponseEntity<byte[]> upstream = apiClient.exportWikiPageWithHeaders(token, projectId, pageId);
    String disposition = upstream.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
    if (disposition == null || disposition.isBlank()) {
      disposition =
          ContentDisposition.attachment()
              .filename("wiki-page.md", StandardCharsets.UTF_8)
              .build()
              .toString();
    }
    return ResponseEntity.ok()
        .contentType(MARKDOWN_UTF8)
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
        .body(upstream.getBody());
  }

  private void populateWikiFormOnError(
      String token,
      Long projectId,
      Long pageId,
      String title,
      String content,
      Long parentId,
      String changeComment,
      Integer expectedVersion,
      String errorMessage,
      Model model) {
    ProjectDto project = apiClient.getProject(token, projectId);
    List<WikiPageListItemDto> allPages = apiClient.listWikiPages(token, projectId, null);
    List<WikiPageListItemDto> candidates =
        pageId != null ? excludeSelfAndDescendants(allPages, pageId) : allPages;
    model.addAttribute("project", project);
    model.addAttribute("isEdit", pageId != null);
    model.addAttribute("pageId", pageId);
    model.addAttribute("title", title);
    model.addAttribute("content", content);
    model.addAttribute("parentId", parentId);
    model.addAttribute("changeComment", changeComment);
    model.addAttribute("expectedVersion", expectedVersion);
    model.addAttribute("parentCandidates", candidates);
    model.addAttribute("errorMessage", errorMessage);
  }

  private Map<String, Long> buildTitleToIdMap(List<WikiPageListItemDto> pages) {
    Map<String, Long> map = new HashMap<>();
    if (pages == null) {
      return map;
    }
    for (WikiPageListItemDto p : pages) {
      map.put(p.title(), p.id());
    }
    return map;
  }

  private List<WikiPageListItemDto> excludeSelfAndDescendants(
      List<WikiPageListItemDto> allPages, Long selfId) {
    Set<Long> excluded = new HashSet<>();
    excluded.add(selfId);
    boolean added = true;
    while (added) {
      added = false;
      for (WikiPageListItemDto p : allPages) {
        if (p.parentId() != null && excluded.contains(p.parentId()) && excluded.add(p.id())) {
          added = true;
        }
      }
    }
    return allPages.stream().filter(p -> !excluded.contains(p.id())).toList();
  }
}
