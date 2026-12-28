package org.parfait.prjmgr.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.WikiDiffLine;
import org.parfait.prjmgr.backend.dto.WikiDiffResponse;
import org.parfait.prjmgr.backend.dto.WikiPageListItemResponse;
import org.parfait.prjmgr.backend.dto.WikiPageRequest;
import org.parfait.prjmgr.backend.dto.WikiPageResponse;
import org.parfait.prjmgr.backend.dto.WikiPageResponse.WikiBreadcrumb;
import org.parfait.prjmgr.backend.dto.WikiPermissionsResponse;
import org.parfait.prjmgr.backend.dto.WikiRevisionResponse;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.WikiPage;
import org.parfait.prjmgr.backend.entity.WikiPageRevision;
import org.parfait.prjmgr.backend.exception.ConflictException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.repository.WikiPageRepository;
import org.parfait.prjmgr.backend.repository.WikiPageRevisionRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** プロジェクト Wiki ページの CRUD・階層管理・版履歴・差分・復元・エクスポートを提供するサービス。 */
@Service
public class WikiService {

  private static final Logger log = LoggerFactory.getLogger(WikiService.class);

  private static final int MAX_TITLE_LENGTH = 200;
  private static final int MAX_COMMENT_LENGTH = 255;

  private final ProjectRepository projectRepository;
  private final UserRepository userRepository;
  private final WikiPageRepository wikiPageRepository;
  private final WikiPageRevisionRepository wikiPageRevisionRepository;
  private final AuthorizationService authorizationService;
  private final WikiDiffService wikiDiffService;

  public WikiService(
      ProjectRepository projectRepository,
      UserRepository userRepository,
      WikiPageRepository wikiPageRepository,
      WikiPageRevisionRepository wikiPageRevisionRepository,
      AuthorizationService authorizationService,
      WikiDiffService wikiDiffService) {
    this.projectRepository = projectRepository;
    this.userRepository = userRepository;
    this.wikiPageRepository = wikiPageRepository;
    this.wikiPageRevisionRepository = wikiPageRevisionRepository;
    this.authorizationService = authorizationService;
    this.wikiDiffService = wikiDiffService;
  }

  /**
   * 指定プロジェクトにおける実行ユーザーの Wiki 操作権限（作成・編集可否、削除可否）を返却します。
   *
   * @param projectId プロジェクト ID
   * @param userId 実行ユーザー ID
   * @return Wiki 操作権限レスポンス
   */
  @Transactional(readOnly = true)
  public WikiPermissionsResponse getPermissions(Long projectId, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    boolean canEdit = authorizationService.hasProjectPermission(projectId, userId, "ISSUE_EDIT");
    boolean canDelete = canDeleteWiki(projectId, userId);
    return new WikiPermissionsResponse(canEdit, canDelete);
  }

  /**
   * プロジェクト内の Wiki ページ一覧を階層ツリー順で取得します。
   *
   * @param projectId プロジェクト ID
   * @param query タイトル・本文検索キーワード（任意）
   * @param userId 実行ユーザー ID
   * @return 階層深さ付き Wiki ページ一覧
   */
  @Transactional(readOnly = true)
  public List<WikiPageListItemResponse> listPages(Long projectId, String query, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);

    if (query == null || query.isBlank()) {
      List<WikiPageListItemResponse> lightItems =
          wikiPageRepository.findListItemsByProjectId(projectId);
      if (lightItems.isEmpty()) {
        return List.of();
      }
      return buildHierarchyListFromItems(lightItems);
    }

    // PERF-M3: キーワード検索時も本文列を返却しない軽量 DTO プロジェクションを DB 側で絞り込む
    String pattern = LikePatternUtils.toContainsPattern(query);
    return wikiPageRepository.searchListItemsByProjectId(projectId, pattern);
  }

  /**
   * 指定 Wiki ページの詳細情報を取得します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param userId 実行ユーザー ID
   * @return Wiki ページ詳細レスポンス
   */
  @Transactional(readOnly = true)
  public WikiPageResponse getPage(Long projectId, Long pageId, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    WikiPage page = getPageEntity(projectId, pageId);
    return toDetailResponse(page, userId, false);
  }

  /**
   * 新しい Wiki ページを作成し、第 1 版リビジョンを記録します。
   *
   * @param projectId プロジェクト ID
   * @param request 作成リクエスト
   * @param userId 実行ユーザー ID
   * @return 作成された Wiki ページ詳細レスポンス
   */
  @Transactional
  public WikiPageResponse createPage(Long projectId, WikiPageRequest request, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, userId, "ISSUE_EDIT");

    String title = normalizeTitle(request.title());
    String content = normalizeContent(request.content());
    String comment = normalizeComment(request.changeComment());

    if (wikiPageRepository.existsByProjectIdAndTitle(projectId, title)) {
      throw new ConflictException(MessageResolver.msg("wiki.error.titleExists", title));
    }

    WikiPage parent = null;
    if (request.parentId() != null) {
      parent = getPageEntity(projectId, request.parentId());
    }

    User author = getUserEntity(userId);
    WikiPage page = new WikiPage();
    page.setProject(project);
    page.setParent(parent);
    page.setTitle(title);
    page.setContent(content);
    page.setVersion(1);
    page.setAuthor(author);
    page.setUpdatedBy(author);
    WikiPage saved = wikiPageRepository.save(page);

    saveRevision(saved, comment, author);
    log.info(
        "Wiki ページを作成しました: projectId={}, pageId={}, userId={}", projectId, saved.getId(), userId);
    return toDetailResponse(saved, userId, false);
  }

  /**
   * 既存の Wiki ページを更新します（楽観ロック・循環参照検証・変更なし判定付き）。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param request 更新リクエスト
   * @param userId 実行ユーザー ID
   * @return 更新後の Wiki ページ詳細レスポンス
   */
  @Transactional
  public WikiPageResponse updatePage(
      Long projectId, Long pageId, WikiPageRequest request, Long userId) {
    getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, userId, "ISSUE_EDIT");
    WikiPage page = getPageEntity(projectId, pageId);

    if (request.expectedVersion() == null) {
      throw new IllegalArgumentException(MessageResolver.msg("wiki.error.expectedVersionRequired"));
    }
    if (!Integer.valueOf(page.getVersion()).equals(request.expectedVersion())) {
      throw new ConflictException(MessageResolver.msg("wiki.error.conflict", page.getVersion()));
    }

    String title = normalizeTitle(request.title());
    String content = normalizeContent(request.content());
    String comment = normalizeComment(request.changeComment());

    Long currentParentId = page.getParent() != null ? page.getParent().getId() : null;
    boolean sameTitle = Objects.equals(page.getTitle(), title);
    boolean sameContent = Objects.equals(page.getContent(), content);
    boolean sameParent = Objects.equals(currentParentId, request.parentId());

    if (sameTitle && sameContent && sameParent) {
      return toDetailResponse(page, userId, true);
    }

    if (!sameTitle
        && wikiPageRepository.existsByProjectIdAndTitleAndIdNot(projectId, title, pageId)) {
      throw new ConflictException(MessageResolver.msg("wiki.error.titleExists", title));
    }

    WikiPage newParent = null;
    if (request.parentId() != null) {
      newParent = getPageEntity(projectId, request.parentId());
      validateNoCycle(pageId, newParent);
    }

    User editor = getUserEntity(userId);
    page.setTitle(title);
    page.setContent(content);
    page.setParent(newParent);
    page.setUpdatedBy(editor);
    // @Version により flush 時に楽観ロック検証および版番号インクリメントが行われる
    WikiPage saved = wikiPageRepository.saveAndFlush(page);

    saveRevision(saved, comment, editor);
    log.info(
        "Wiki ページを更新しました: projectId={}, pageId={}, version={}, userId={}",
        projectId,
        pageId,
        saved.getVersion(),
        userId);
    return toDetailResponse(saved, userId, false);
  }

  /**
   * Wiki ページを削除します。子ページが存在する場合は親参照を解除してルート階層へ移行します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param userId 実行ユーザー ID
   */
  @Transactional
  public void deletePage(Long projectId, Long pageId, Long userId) {
    getProjectEntity(projectId);
    if (!canDeleteWiki(projectId, userId)) {
      throw new AccessDeniedException(MessageResolver.msg("wiki.error.deleteDenied"));
    }
    WikiPage page = getPageEntity(projectId, pageId);
    wikiPageRepository.clearParentReference(pageId);
    wikiPageRevisionRepository.deleteByWikiPageId(pageId);
    wikiPageRepository.delete(page);
    log.info("Wiki ページを削除しました: projectId={}, pageId={}, userId={}", projectId, pageId, userId);
  }

  /**
   * 指定 Wiki ページの版履歴一覧を版番号降順で取得します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param userId 実行ユーザー ID
   * @return 版履歴一覧
   */
  @Transactional(readOnly = true)
  public List<WikiRevisionResponse> listRevisions(Long projectId, Long pageId, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    getPageEntity(projectId, pageId);
    return wikiPageRevisionRepository.findByWikiPageIdOrderByVersionDesc(pageId).stream()
        .map(WikiRevisionResponse::from)
        .toList();
  }

  /**
   * 指定過去版のリビジョン詳細を取得します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param version 版番号
   * @param userId 実行ユーザー ID
   * @return 版履歴詳細
   */
  @Transactional(readOnly = true)
  public WikiRevisionResponse getRevision(Long projectId, Long pageId, int version, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    getPageEntity(projectId, pageId);
    WikiPageRevision rev = getRevisionEntity(pageId, version);
    return WikiRevisionResponse.from(rev);
  }

  /**
   * 指定 2 版間の行単位差分を取得します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param fromVersion 比較元版番号
   * @param toVersion 比較先版番号
   * @param userId 実行ユーザー ID
   * @return 差分レスポンス
   */
  @Transactional(readOnly = true)
  public WikiDiffResponse diffRevisions(
      Long projectId, Long pageId, int fromVersion, int toVersion, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    getPageEntity(projectId, pageId);
    if (fromVersion < 1 || toVersion < 1) {
      throw new IllegalArgumentException(MessageResolver.msg("wiki.error.diffMinVersion"));
    }
    WikiPageRevision fromRev = getRevisionEntity(pageId, fromVersion);
    WikiPageRevision toRev = getRevisionEntity(pageId, toVersion);
    List<WikiDiffLine> lines =
        wikiDiffService.computeLineDiff(fromRev.getContent(), toRev.getContent());
    return new WikiDiffResponse(
        pageId, fromVersion, toVersion, fromRev.getTitle(), toRev.getTitle(), lines);
  }

  /**
   * 指定過去版の内容で新しい版を作成して復元します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param version 復元元の版番号
   * @param userId 実行ユーザー ID
   * @return 復元後の Wiki ページ詳細レスポンス
   */
  @Transactional
  public WikiPageResponse restoreRevision(Long projectId, Long pageId, int version, Long userId) {
    return restoreRevision(projectId, pageId, version, null, userId);
  }

  /**
   * 指定過去版の内容で新しい版を作成して復元します（楽観ロック検証および同一内容復元時の無変更返却対応）。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param version 復元元の版番号
   * @param expectedVersion 呼び出し側が認識している現在版番号（任意）
   * @param userId 実行ユーザー ID
   * @return 復元後の Wiki ページ詳細レスポンス
   */
  @Transactional
  public WikiPageResponse restoreRevision(
      Long projectId, Long pageId, int version, Integer expectedVersion, Long userId) {
    getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, userId, "ISSUE_EDIT");
    WikiPage page = getPageEntity(projectId, pageId);
    if (expectedVersion != null && !expectedVersion.equals(page.getVersion())) {
      throw new ConflictException(
          MessageResolver.msg("wiki.error.restoreConflict", page.getVersion()));
    }
    WikiPageRevision target = getRevisionEntity(pageId, version);

    String restoredTitle = target.getTitle();
    if (!Objects.equals(page.getTitle(), restoredTitle)
        && wikiPageRepository.existsByProjectIdAndTitleAndIdNot(projectId, restoredTitle, pageId)) {
      throw new ConflictException(
          MessageResolver.msg("wiki.error.restoreTitleExists", restoredTitle));
    }

    // BUG-H1: 復元先の内容が現在版と完全一致する場合は UPDATE が発行されず @Version 非加算で
    // 一意制約違反になるため、無変更（unchanged=true）として安全に返却する
    if (Objects.equals(page.getTitle(), restoredTitle)
        && Objects.equals(page.getContent(), target.getContent())) {
      return toDetailResponse(page, userId, true);
    }

    User operator = getUserEntity(userId);
    page.setTitle(restoredTitle);
    page.setContent(target.getContent());
    page.setUpdatedBy(operator);
    // @Version により flush 時に楽観ロック検証および版番号インクリメントが行われる
    WikiPage saved = wikiPageRepository.saveAndFlush(page);

    saveRevision(saved, MessageResolver.msg("wiki.label.restoredComment", version), operator);
    log.info(
        "Wiki ページを過去版へ復元しました: projectId={}, pageId={}, restoredFrom=v{}, newVersion=v{}, userId={}",
        projectId,
        pageId,
        version,
        saved.getVersion(),
        userId);
    return toDetailResponse(saved, userId, false);
  }

  /**
   * 単一 Wiki ページのエクスポート用データ（ファイル名・マークダウンバイト列）を生成します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param userId 実行ユーザー ID
   * @return エクスポート結果
   */
  @Transactional(readOnly = true)
  public WikiExportData exportPage(Long projectId, Long pageId, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    WikiPage page = getPageEntity(projectId, pageId);
    String markdown = "# " + page.getTitle() + "\n\n" + page.getContent();
    String safeFileName = sanitizeFileName(page.getTitle()) + ".md";
    return new WikiExportData(safeFileName, markdown.getBytes(StandardCharsets.UTF_8));
  }

  /** Wiki ページエクスポート用のバイナリおよびファイル名保持レコード。 */
  public record WikiExportData(String fileName, byte[] bytes) {}

  private List<WikiPageListItemResponse> buildHierarchyList(List<WikiPage> allPages) {
    Map<Long, List<WikiPage>> childrenByParent = new HashMap<>();
    Set<Long> idSet = new HashSet<>();
    for (WikiPage page : allPages) {
      idSet.add(page.getId());
    }
    List<WikiPage> roots = new ArrayList<>();
    for (WikiPage page : allPages) {
      Long parentId = page.getParent() != null ? page.getParent().getId() : null;
      if (parentId == null || !idSet.contains(parentId)) {
        roots.add(page);
      } else {
        childrenByParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(page);
      }
    }

    List<WikiPageListItemResponse> ordered = new ArrayList<>(allPages.size());
    Set<Long> visited = new HashSet<>();
    for (WikiPage root : roots) {
      appendTree(root, 0, childrenByParent, visited, ordered);
    }
    for (WikiPage page : allPages) {
      if (!visited.contains(page.getId())) {
        appendTree(page, 0, childrenByParent, visited, ordered);
      }
    }
    return ordered;
  }

  private void appendTree(
      WikiPage current,
      int depth,
      Map<Long, List<WikiPage>> childrenByParent,
      Set<Long> visited,
      List<WikiPageListItemResponse> out) {
    if (!visited.add(current.getId())) {
      return;
    }
    out.add(WikiPageListItemResponse.from(current, depth));
    for (WikiPage child : childrenByParent.getOrDefault(current.getId(), List.of())) {
      appendTree(child, depth + 1, childrenByParent, visited, out);
    }
  }

  private List<WikiPageListItemResponse> buildHierarchyListFromItems(
      List<WikiPageListItemResponse> allItems) {
    Map<Long, WikiPageListItemResponse> byId = new HashMap<>();
    for (WikiPageListItemResponse item : allItems) {
      byId.put(item.id(), item);
    }
    List<WikiPageListItemResponse> roots = new ArrayList<>();
    Map<Long, List<WikiPageListItemResponse>> childrenByParent = new HashMap<>();
    for (WikiPageListItemResponse item : allItems) {
      Long parentId = item.parentId();
      if (parentId == null || !byId.containsKey(parentId)) {
        roots.add(item);
      } else {
        childrenByParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(item);
      }
    }

    List<WikiPageListItemResponse> ordered = new ArrayList<>(allItems.size());
    Set<Long> visited = new HashSet<>();
    for (WikiPageListItemResponse root : roots) {
      appendTreeItem(root, 0, childrenByParent, visited, ordered);
    }
    for (WikiPageListItemResponse item : allItems) {
      if (!visited.contains(item.id())) {
        appendTreeItem(item, 0, childrenByParent, visited, ordered);
      }
    }
    return ordered;
  }

  private void appendTreeItem(
      WikiPageListItemResponse current,
      int depth,
      Map<Long, List<WikiPageListItemResponse>> childrenByParent,
      Set<Long> visited,
      List<WikiPageListItemResponse> out) {
    if (!visited.add(current.id())) {
      return;
    }
    out.add(
        new WikiPageListItemResponse(
            current.id(),
            current.projectId(),
            current.parentId(),
            current.title(),
            current.version(),
            current.updatedById(),
            current.updatedByName(),
            current.updatedAt(),
            depth));
    for (WikiPageListItemResponse child : childrenByParent.getOrDefault(current.id(), List.of())) {
      appendTreeItem(child, depth + 1, childrenByParent, visited, out);
    }
  }

  private WikiPageResponse toDetailResponse(WikiPage page, Long userId, boolean unchanged) {
    List<WikiBreadcrumb> breadcrumbs = buildBreadcrumbs(page);
    List<WikiBreadcrumb> children =
        wikiPageRepository.findByParentIdOrderByTitleAsc(page.getId()).stream()
            .map(c -> new WikiBreadcrumb(c.getId(), c.getTitle()))
            .toList();
    Long projectId = page.getProject().getId();
    boolean canEdit = authorizationService.hasProjectPermission(projectId, userId, "ISSUE_EDIT");
    boolean canDelete = canDeleteWiki(projectId, userId);
    return WikiPageResponse.from(page, breadcrumbs, children, canEdit, canDelete, unchanged);
  }

  private List<WikiBreadcrumb> buildBreadcrumbs(WikiPage page) {
    List<WikiBreadcrumb> chain = new ArrayList<>();
    Set<Long> visited = new HashSet<>();
    WikiPage cursor = page.getParent();
    while (cursor != null && visited.add(cursor.getId())) {
      chain.add(new WikiBreadcrumb(cursor.getId(), cursor.getTitle()));
      cursor = cursor.getParent();
    }
    Collections.reverse(chain);
    return chain;
  }

  private void validateNoCycle(Long pageId, WikiPage candidateParent) {
    if (pageId.equals(candidateParent.getId())) {
      throw new IllegalArgumentException(MessageResolver.msg("wiki.error.selfParent"));
    }
    Set<Long> visited = new HashSet<>();
    WikiPage cursor = candidateParent;
    while (cursor != null && visited.add(cursor.getId())) {
      if (pageId.equals(cursor.getId())) {
        throw new IllegalArgumentException(MessageResolver.msg("wiki.error.parentCycle"));
      }
      cursor = cursor.getParent();
    }
  }

  private boolean canDeleteWiki(Long projectId, Long userId) {
    return authorizationService.hasProjectPermission(projectId, userId, "ISSUE_DELETE")
        || authorizationService.hasProjectPermission(projectId, userId, "PROJECT_MANAGE");
  }

  private void saveRevision(WikiPage page, String changeComment, User author) {
    WikiPageRevision rev = new WikiPageRevision();
    rev.setWikiPage(page);
    rev.setVersion(page.getVersion());
    rev.setTitle(page.getTitle());
    rev.setContent(page.getContent());
    rev.setChangeComment(changeComment);
    rev.setAuthor(author);
    wikiPageRevisionRepository.save(rev);
  }

  private Project getProjectEntity(Long projectId) {
    return projectRepository
        .findById(projectId)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(
                    MessageResolver.msg("project.error.notFound", projectId)));
  }

  private WikiPage getPageEntity(Long projectId, Long pageId) {
    return wikiPageRepository
        .findByIdAndProjectId(pageId, projectId)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(MessageResolver.msg("wiki.error.notFound", pageId)));
  }

  private WikiPageRevision getRevisionEntity(Long pageId, int version) {
    return wikiPageRevisionRepository
        .findByWikiPageIdAndVersion(pageId, version)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(
                    MessageResolver.msg("wiki.error.revisionNotFound", version)));
  }

  private User getUserEntity(Long userId) {
    return userRepository
        .findById(userId)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(
                    MessageResolver.msg("user.error.notFoundById", userId)));
  }

  private String normalizeTitle(String rawTitle) {
    if (rawTitle == null || rawTitle.isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("wiki.error.titleRequired"));
    }
    String trimmed = rawTitle.trim();
    if (trimmed.length() > MAX_TITLE_LENGTH) {
      throw new IllegalArgumentException(
          MessageResolver.msg("wiki.error.titleMax", MAX_TITLE_LENGTH));
    }
    return trimmed;
  }

  private String normalizeContent(String rawContent) {
    return rawContent != null ? rawContent : "";
  }

  private String normalizeComment(String rawComment) {
    if (rawComment == null || rawComment.isBlank()) {
      return null;
    }
    String trimmed = rawComment.trim();
    if (trimmed.length() > MAX_COMMENT_LENGTH) {
      throw new IllegalArgumentException(
          MessageResolver.msg("wiki.error.commentMax", MAX_COMMENT_LENGTH));
    }
    return trimmed;
  }

  private String sanitizeFileName(String title) {
    String cleaned = title.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_").trim();
    return cleaned.isEmpty() ? "wiki-page" : cleaned;
  }
}
