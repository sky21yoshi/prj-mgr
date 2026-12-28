package org.parfait.prjmgr.backend.service;

import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.NewsCommentRequest;
import org.parfait.prjmgr.backend.dto.NewsCommentResponse;
import org.parfait.prjmgr.backend.dto.NewsDetailResponse;
import org.parfait.prjmgr.backend.dto.NewsPermissionResponse;
import org.parfait.prjmgr.backend.dto.NewsRequest;
import org.parfait.prjmgr.backend.dto.NewsSummaryResponse;
import org.parfait.prjmgr.backend.entity.News;
import org.parfait.prjmgr.backend.entity.NewsComment;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.NewsCommentRepository;
import org.parfait.prjmgr.backend.repository.NewsRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ニュース（お知らせ）およびニュースコメントのビジネスロジック・権限制御サービス。 */
@Service
public class NewsService {

  /** ニュース作成・編集に必要なプロジェクト権限。 */
  public static final String PERMISSION_NEWS_EDIT = "ISSUE_EDIT";

  /** ニュース削除・他者コメント削除に必要なプロジェクト権限（削除）。 */
  public static final String PERMISSION_NEWS_DELETE = "ISSUE_DELETE";

  /** ニュース削除・他者コメント削除に必要なプロジェクト権限（管理）。 */
  public static final String PERMISSION_PROJECT_MANAGE = "PROJECT_MANAGE";

  private static final int MAX_PAGE_SIZE = 100;
  private static final int DEFAULT_PAGE_SIZE = 20;

  private static final Sort DEFAULT_SORT =
      Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

  private final NewsRepository newsRepository;
  private final NewsCommentRepository newsCommentRepository;
  private final ProjectRepository projectRepository;
  private final UserRepository userRepository;
  private final AuthorizationService authorizationService;

  public NewsService(
      NewsRepository newsRepository,
      NewsCommentRepository newsCommentRepository,
      ProjectRepository projectRepository,
      UserRepository userRepository,
      AuthorizationService authorizationService) {
    this.newsRepository = newsRepository;
    this.newsCommentRepository = newsCommentRepository;
    this.projectRepository = projectRepository;
    this.userRepository = userRepository;
    this.authorizationService = authorizationService;
  }

  /**
   * 閲覧権限を持つニュースをピン留め優先・作成日時降順でページング検索します。
   *
   * @param scope スコープ（{@code ALL} / {@code GLOBAL} / {@code PROJECT}、任意）
   * @param projectId 特定プロジェクト ID（任意）
   * @param keyword キーワード検索文字列（任意）
   * @param page ページ番号（0 始まり）
   * @param size ページサイズ（既定 20・最大 100）
   * @param userId 実行ユーザー ID
   * @return ニュース概要ページ
   */
  @Transactional(readOnly = true)
  public Page<NewsSummaryResponse> listNews(
      String scope, Long projectId, String keyword, int page, int size, Long userId) {
    int safePage = Math.max(page, 0);
    int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
    Pageable pageable = PageRequest.of(safePage, safeSize, DEFAULT_SORT);

    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    if (projectId != null) {
      Project project =
          projectRepository
              .findById(projectId)
              .orElseThrow(
                  () ->
                      new ResourceNotFoundException(
                          MessageResolver.msg("project.error.notFound", projectId)));
      authorizationService.requireProjectView(project, userId);
    }

    String normalizedScope = normalizeScope(scope);
    List<Long> memberProjectIds =
        isAdmin ? List.of() : authorizationService.findMemberProjectIds(userId);
    String normalizedKeyword = keyword != null && !keyword.isBlank() ? keyword.trim() : null;

    Specification<News> spec =
        (root, query, cb) -> {
          List<Predicate> predicates = new ArrayList<>();
          var projectJoin = fetchOrJoinProject(root, query);

          if (projectId != null) {
            predicates.add(cb.equal(projectJoin.get("id"), projectId));
          } else if ("GLOBAL".equals(normalizedScope)) {
            predicates.add(cb.isNull(root.get("project")));
          } else if ("PROJECT".equals(normalizedScope)) {
            predicates.add(cb.isNotNull(root.get("project")));
            if (!isAdmin) {
              Predicate publicPred = cb.isTrue(projectJoin.get("publicProject"));
              if (memberProjectIds.isEmpty()) {
                predicates.add(publicPred);
              } else {
                predicates.add(cb.or(publicPred, projectJoin.get("id").in(memberProjectIds)));
              }
            }
          } else {
            // ALL: システム全体のお知らせ + 閲覧可能プロジェクトのニュース
            if (!isAdmin) {
              Predicate globalPred = cb.isNull(root.get("project"));
              Predicate publicPred = cb.isTrue(projectJoin.get("publicProject"));
              if (memberProjectIds.isEmpty()) {
                predicates.add(cb.or(globalPred, publicPred));
              } else {
                predicates.add(
                    cb.or(globalPred, publicPred, projectJoin.get("id").in(memberProjectIds)));
              }
            }
          }

          if (normalizedKeyword != null) {
            String pattern = LikePatternUtils.toContainsPattern(normalizedKeyword);
            predicates.add(
                cb.or(
                    cb.like(cb.lower(root.get("title")), pattern, LikePatternUtils.ESCAPE_CHAR),
                    cb.like(
                        cb.lower(cb.coalesce(root.get("summary"), "")),
                        pattern,
                        LikePatternUtils.ESCAPE_CHAR),
                    cb.like(
                        cb.lower(cb.coalesce(root.get("content"), "")),
                        pattern,
                        LikePatternUtils.ESCAPE_CHAR)));
          }

          return cb.and(predicates.toArray(new Predicate[0]));
        };

    Page<News> newsPage = newsRepository.findAll(spec, pageable);
    List<News> items = newsPage.getContent();
    Map<Long, Long> commentCountMap = loadCommentCounts(items);
    // 1 クエリで編集・削除可能プロジェクト ID を事前解決して行ごとの権限 N+1 を解消する
    Set<Long> editableProjectIds =
        isAdmin
            ? Set.of()
            : authorizationService.findProjectIdsWithAnyPermission(
                userId, List.of(PERMISSION_NEWS_EDIT));
    Set<Long> deletableProjectIds =
        isAdmin
            ? Set.of()
            : authorizationService.findProjectIdsWithAnyPermission(
                userId, List.of(PERMISSION_NEWS_DELETE, PERMISSION_PROJECT_MANAGE));
    List<NewsSummaryResponse> responses =
        items.stream()
            .map(
                n -> {
                  Long pid = n.getProject() != null ? n.getProject().getId() : null;
                  boolean canEdit = isAdmin || (pid != null && editableProjectIds.contains(pid));
                  boolean canDelete = isAdmin || (pid != null && deletableProjectIds.contains(pid));
                  return toSummaryResponse(
                      n, commentCountMap.getOrDefault(n.getId(), 0L), canEdit, canDelete);
                })
            .toList();
    return new PageImpl<>(responses, pageable, newsPage.getTotalElements());
  }

  /**
   * 実行ユーザーのニュース作成権限（システム全体およびプロジェクト単位）を返します。
   *
   * @param projectId 特定プロジェクト ID（任意）
   * @param userId 実行ユーザー ID
   * @return ニュース作成権限レスポンス
   */
  @Transactional(readOnly = true)
  public NewsPermissionResponse getPermissions(Long projectId, Long userId) {
    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    if (projectId != null) {
      Project project =
          projectRepository
              .findById(projectId)
              .orElseThrow(
                  () ->
                      new ResourceNotFoundException(
                          MessageResolver.msg("project.error.notFound", projectId)));
      authorizationService.requireProjectView(project, userId);
      boolean canCreate = isAdmin || canEditProjectNews(projectId, userId);
      List<Long> creatable = canCreate ? List.of(projectId) : List.of();
      return new NewsPermissionResponse(isAdmin, canCreate, creatable);
    }

    List<Long> creatableProjectIds;
    if (isAdmin) {
      creatableProjectIds = projectRepository.findAllIds();
    } else {
      creatableProjectIds =
          new ArrayList<>(
              authorizationService.findProjectIdsWithAnyPermission(
                  userId, List.of(PERMISSION_NEWS_EDIT)));
    }
    return new NewsPermissionResponse(isAdmin, !creatableProjectIds.isEmpty(), creatableProjectIds);
  }

  /**
   * ニュース詳細（コメント一覧含む）を取得します。
   *
   * @param newsId ニュース ID
   * @param userId 実行ユーザー ID
   * @return ニュース詳細レスポンス
   */
  @Transactional(readOnly = true)
  public NewsDetailResponse getNews(Long newsId, Long userId) {
    News news = findNewsOrThrow(newsId);
    requireNewsView(news, userId);
    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    return toDetailResponse(news, userId, isAdmin);
  }

  /**
   * 新しいニュース（プロジェクトニュースまたはシステム全体のお知らせ）を作成します。
   *
   * @param request 作成リクエスト
   * @param userId 実行ユーザー ID
   * @return 作成されたニュース詳細
   */
  @Transactional
  public NewsDetailResponse createNews(NewsRequest request, Long userId) {
    String title = validateTitle(request.title());
    String summary = validateAndNormalizeSummary(request.summary());
    String content = request.content() != null ? request.content() : "";
    boolean pinned = Boolean.TRUE.equals(request.pinned());

    Project project = null;
    if (request.projectId() == null) {
      authorizationService.requireSystemAdmin(userId);
    } else {
      project =
          projectRepository
              .findById(request.projectId())
              .orElseThrow(
                  () ->
                      new ResourceNotFoundException(
                          MessageResolver.msg("project.error.notFound", request.projectId())));
      authorizationService.requireProjectPermission(project.getId(), userId, PERMISSION_NEWS_EDIT);
    }

    User author =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));

    News news = new News();
    news.setProject(project);
    news.setTitle(title);
    news.setSummary(summary);
    news.setContent(content);
    news.setPinned(pinned);
    news.setAuthor(author);

    News saved = newsRepository.save(news);
    boolean isAdmin = author.isAdmin();
    return toDetailResponse(saved, userId, isAdmin);
  }

  /**
   * 既存ニュースを更新します（所属プロジェクトは変更せず既存値を維持します）。
   *
   * @param newsId ニュース ID
   * @param request 更新リクエスト
   * @param userId 実行ユーザー ID
   * @return 更新後のニュース詳細
   */
  @Transactional
  public NewsDetailResponse updateNews(Long newsId, NewsRequest request, Long userId) {
    News news = findNewsOrThrow(newsId);
    requireNewsEdit(news, userId);

    news.setTitle(validateTitle(request.title()));
    news.setSummary(validateAndNormalizeSummary(request.summary()));
    news.setContent(request.content() != null ? request.content() : "");
    news.setPinned(Boolean.TRUE.equals(request.pinned()));

    News saved = newsRepository.save(news);
    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    return toDetailResponse(saved, userId, isAdmin);
  }

  /**
   * ニュースおよび紐づくコメントを削除します。
   *
   * @param newsId ニュース ID
   * @param userId 実行ユーザー ID
   */
  @Transactional
  public void deleteNews(Long newsId, Long userId) {
    News news = findNewsOrThrow(newsId);
    requireNewsDelete(news, userId);
    newsCommentRepository.deleteByNewsId(news.getId());
    newsRepository.delete(news);
  }

  /**
   * ニュースへ新しいコメントを投稿します。
   *
   * @param newsId ニュース ID
   * @param request コメント作成リクエスト
   * @param userId 実行ユーザー ID
   * @return 作成されたコメントレスポンス
   */
  @Transactional
  public NewsCommentResponse addComment(Long newsId, NewsCommentRequest request, Long userId) {
    News news = findNewsOrThrow(newsId);
    requireNewsView(news, userId);

    String content = validateCommentContent(request.content());
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));

    NewsComment comment = new NewsComment();
    comment.setNews(news);
    comment.setUser(user);
    comment.setContent(content);
    NewsComment saved = newsCommentRepository.save(comment);

    boolean isAdmin = user.isAdmin();
    boolean canDeleteAny = canDeleteNews(news, userId, isAdmin);
    return toCommentResponse(saved, userId, isAdmin, canDeleteAny);
  }

  /**
   * ニュースコメントを編集します（投稿者本人またはシステム管理者のみ許可）。
   *
   * @param newsId ニュース ID
   * @param commentId コメント ID
   * @param request コメント更新リクエスト
   * @param userId 実行ユーザー ID
   * @return 更新後のコメントレスポンス
   */
  @Transactional
  public NewsCommentResponse updateComment(
      Long newsId, Long commentId, NewsCommentRequest request, Long userId) {
    News news = findNewsOrThrow(newsId);
    requireNewsView(news, userId);
    NewsComment comment = findCommentOrThrow(newsId, commentId);

    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    if (!isAdmin && !comment.getUser().getId().equals(userId)) {
      throw new AccessDeniedException(MessageResolver.msg("news.error.commentEditDenied"));
    }

    comment.setContent(validateCommentContent(request.content()));
    comment.setUpdatedAt(OffsetDateTime.now());
    NewsComment saved = newsCommentRepository.save(comment);

    boolean canDeleteAny = canDeleteNews(news, userId, isAdmin);
    return toCommentResponse(saved, userId, isAdmin, canDeleteAny);
  }

  /**
   * ニュースコメントを削除します（投稿者本人・システム管理者・プロジェクト削除／管理権限者のみ許可）。
   *
   * @param newsId ニュース ID
   * @param commentId コメント ID
   * @param userId 実行ユーザー ID
   */
  @Transactional
  public void deleteComment(Long newsId, Long commentId, Long userId) {
    News news = findNewsOrThrow(newsId);
    requireNewsView(news, userId);
    NewsComment comment = findCommentOrThrow(newsId, commentId);

    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    boolean canDeleteAny = canDeleteNews(news, userId, isAdmin);
    if (!canDeleteAny && !comment.getUser().getId().equals(userId)) {
      throw new AccessDeniedException(MessageResolver.msg("news.error.commentDeleteDenied"));
    }

    newsCommentRepository.delete(comment);
  }

  private News findNewsOrThrow(Long newsId) {
    return newsRepository
        .findById(newsId)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(MessageResolver.msg("news.error.notFound", newsId)));
  }

  private NewsComment findCommentOrThrow(Long newsId, Long commentId) {
    NewsComment comment =
        newsCommentRepository
            .findById(commentId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("news.error.commentNotFound", commentId)));
    if (!comment.getNews().getId().equals(newsId)) {
      throw new ResourceNotFoundException(
          MessageResolver.msg("news.error.commentNotFound", commentId));
    }
    return comment;
  }

  private void requireNewsView(News news, Long userId) {
    if (news.getProject() != null) {
      authorizationService.requireProjectView(news.getProject(), userId);
    }
  }

  private void requireNewsEdit(News news, Long userId) {
    if (news.getProject() == null) {
      authorizationService.requireSystemAdmin(userId);
    } else {
      authorizationService.requireProjectPermission(
          news.getProject().getId(), userId, PERMISSION_NEWS_EDIT);
    }
  }

  private void requireNewsDelete(News news, Long userId) {
    if (news.getProject() == null) {
      authorizationService.requireSystemAdmin(userId);
    } else {
      boolean isAdmin = authorizationService.isSystemAdmin(userId);
      if (!canDeleteNews(news, userId, isAdmin)) {
        throw new AccessDeniedException(MessageResolver.msg("news.error.deleteDenied"));
      }
    }
  }

  private boolean canEditProjectNews(Long projectId, Long userId) {
    return authorizationService.hasProjectPermission(projectId, userId, PERMISSION_NEWS_EDIT);
  }

  private boolean canEditNews(News news, Long userId, boolean isAdmin) {
    if (isAdmin) {
      return true;
    }
    return news.getProject() != null
        && authorizationService.hasProjectPermission(
            news.getProject().getId(), userId, PERMISSION_NEWS_EDIT);
  }

  private boolean canDeleteNews(News news, Long userId, boolean isAdmin) {
    if (isAdmin) {
      return true;
    }
    if (news.getProject() == null) {
      return false;
    }
    Long projectId = news.getProject().getId();
    return authorizationService.hasProjectPermission(projectId, userId, PERMISSION_NEWS_DELETE)
        || authorizationService.hasProjectPermission(projectId, userId, PERMISSION_PROJECT_MANAGE);
  }

  private String normalizeScope(String scope) {
    if (scope == null || scope.isBlank()) {
      return "ALL";
    }
    String upper = scope.trim().toUpperCase(Locale.ROOT);
    if ("GLOBAL".equals(upper) || "PROJECT".equals(upper) || "ALL".equals(upper)) {
      return upper;
    }
    return "ALL";
  }

  private String validateTitle(String title) {
    if (title == null || title.isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("news.error.titleRequired"));
    }
    String trimmed = title.trim();
    if (trimmed.length() > 200) {
      throw new IllegalArgumentException(MessageResolver.msg("news.error.titleMax"));
    }
    return trimmed;
  }

  private String validateAndNormalizeSummary(String summary) {
    if (summary == null || summary.isBlank()) {
      return null;
    }
    String trimmed = summary.trim();
    if (trimmed.length() > 500) {
      throw new IllegalArgumentException(MessageResolver.msg("news.error.summaryMax"));
    }
    return trimmed;
  }

  private String validateCommentContent(String content) {
    if (content == null || content.isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("news.error.commentRequired"));
    }
    return content.trim();
  }

  private Map<Long, Long> loadCommentCounts(List<News> newsList) {
    if (newsList.isEmpty()) {
      return Map.of();
    }
    List<Long> ids = newsList.stream().map(News::getId).toList();
    Map<Long, Long> counts = new HashMap<>();
    for (Object[] row : newsCommentRepository.countByNewsIds(ids)) {
      counts.put((Long) row[0], (Long) row[1]);
    }
    return counts;
  }

  private NewsSummaryResponse toSummaryResponse(
      News news, long commentCount, boolean canEdit, boolean canDelete) {
    Project project = news.getProject();
    User author = news.getAuthor();
    return new NewsSummaryResponse(
        news.getId(),
        project != null ? project.getId() : null,
        project != null ? project.getIdentifier() : null,
        project != null ? project.getName() : null,
        project == null,
        news.getTitle(),
        news.getSummary(),
        news.isPinned(),
        author.getId(),
        author.getUsername(),
        author.getDisplayName(),
        commentCount,
        news.getCreatedAt(),
        news.getUpdatedAt(),
        canEdit,
        canDelete);
  }

  private NewsDetailResponse toDetailResponse(News news, Long userId, boolean isAdmin) {
    Project project = news.getProject();
    User author = news.getAuthor();
    boolean canDeleteAny = canDeleteNews(news, userId, isAdmin);
    List<NewsCommentResponse> comments =
        newsCommentRepository.findByNewsIdOrderByCreatedAtAsc(news.getId()).stream()
            .map(c -> toCommentResponse(c, userId, isAdmin, canDeleteAny))
            .toList();
    return new NewsDetailResponse(
        news.getId(),
        project != null ? project.getId() : null,
        project != null ? project.getIdentifier() : null,
        project != null ? project.getName() : null,
        project == null,
        news.getTitle(),
        news.getSummary(),
        news.getContent(),
        news.isPinned(),
        author.getId(),
        author.getUsername(),
        author.getDisplayName(),
        comments.size(),
        news.getCreatedAt(),
        news.getUpdatedAt(),
        canEditNews(news, userId, isAdmin),
        canDeleteAny,
        true,
        comments);
  }

  @SuppressWarnings("unchecked")
  private Join<News, Project> fetchOrJoinProject(Root<News> root, CriteriaQuery<?> query) {
    if (query != null
        && query.getResultType() != Long.class
        && query.getResultType() != long.class) {
      Fetch<News, Project> projectFetch = root.fetch("project", JoinType.LEFT);
      root.fetch("author", JoinType.LEFT);
      return (Join<News, Project>) projectFetch;
    }
    return root.join("project", JoinType.LEFT);
  }

  private NewsCommentResponse toCommentResponse(
      NewsComment comment, Long userId, boolean isAdmin, boolean canDeleteAny) {
    User author = comment.getUser();
    boolean isOwner = author.getId().equals(userId);
    return new NewsCommentResponse(
        comment.getId(),
        comment.getNews().getId(),
        author.getId(),
        author.getUsername(),
        author.getDisplayName(),
        comment.getContent(),
        comment.getCreatedAt(),
        comment.getUpdatedAt(),
        comment.getUpdatedAt() != null,
        isAdmin || isOwner,
        canDeleteAny || isOwner);
  }
}
