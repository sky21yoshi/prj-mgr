package org.parfait.prjmgr.backend.service;

import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.GlobalSearchItemResponse;
import org.parfait.prjmgr.backend.dto.GlobalSearchResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.News;
import org.parfait.prjmgr.backend.entity.NewsComment;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.parfait.prjmgr.backend.entity.WikiPage;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.NewsCommentRepository;
import org.parfait.prjmgr.backend.repository.NewsRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.RepositoryCommitRepository;
import org.parfait.prjmgr.backend.repository.WikiPageRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 既存 6 データソース（チケット・Wiki・チケットコメント・コミット・ニュース・ニュースコメント）を横断検索するサービス。 */
@Service
public class GlobalSearchService {

  /** 検索対象種別定数。 */
  public static final String TYPE_ISSUE = "ISSUE";

  public static final String TYPE_WIKI = "WIKI";
  public static final String TYPE_COMMENT = "COMMENT";
  public static final String TYPE_COMMIT = "COMMIT";
  public static final String TYPE_NEWS = "NEWS";
  public static final String TYPE_NEWS_COMMENT = "NEWS_COMMENT";

  /** 全 6 種別の固定表示順。 */
  public static final List<String> ALL_TYPES =
      List.of(TYPE_ISSUE, TYPE_WIKI, TYPE_COMMENT, TYPE_COMMIT, TYPE_NEWS, TYPE_NEWS_COMMENT);

  /** 検索キーワード最大文字数。 */
  public static final int MAX_QUERY_LENGTH = 200;

  /** AND 検索トークン最大語数。 */
  public static final int MAX_TERMS = 5;

  /** 統合検索結果の最大取得・表示件数上限。 */
  public static final int MAX_RESULTS = 200;

  /** 1 ページあたりの既定・最大件数。 */
  public static final int DEFAULT_PAGE_SIZE = 20;

  public static final int MAX_PAGE_SIZE = 50;

  private static final int SNIPPET_MAX_LENGTH = 200;
  private static final int SNIPPET_CONTEXT_BEFORE = 60;
  private static final char LIKE_ESCAPE = '\\';

  private static final Map<String, Integer> TYPE_ORDER =
      Map.of(
          TYPE_ISSUE, 0,
          TYPE_WIKI, 1,
          TYPE_COMMENT, 2,
          TYPE_COMMIT, 3,
          TYPE_NEWS, 4,
          TYPE_NEWS_COMMENT, 5);

  private static final Comparator<GlobalSearchItemResponse> RESULT_COMPARATOR =
      Comparator.comparing(
              GlobalSearchItemResponse::occurredAt, Comparator.nullsLast(Comparator.reverseOrder()))
          .thenComparingInt(item -> TYPE_ORDER.getOrDefault(item.type(), 99))
          .thenComparing(GlobalSearchItemResponse::id, Comparator.reverseOrder());

  private final ProjectRepository projectRepository;
  private final IssueRepository issueRepository;
  private final WikiPageRepository wikiPageRepository;
  private final IssueJournalRepository issueJournalRepository;
  private final RepositoryCommitRepository repositoryCommitRepository;
  private final NewsRepository newsRepository;
  private final NewsCommentRepository newsCommentRepository;
  private final AuthorizationService authorizationService;

  public GlobalSearchService(
      ProjectRepository projectRepository,
      IssueRepository issueRepository,
      WikiPageRepository wikiPageRepository,
      IssueJournalRepository issueJournalRepository,
      RepositoryCommitRepository repositoryCommitRepository,
      NewsRepository newsRepository,
      NewsCommentRepository newsCommentRepository,
      AuthorizationService authorizationService) {
    this.projectRepository = projectRepository;
    this.issueRepository = issueRepository;
    this.wikiPageRepository = wikiPageRepository;
    this.issueJournalRepository = issueJournalRepository;
    this.repositoryCommitRepository = repositoryCommitRepository;
    this.newsRepository = newsRepository;
    this.newsCommentRepository = newsCommentRepository;
    this.authorizationService = authorizationService;
  }

  /**
   * 指定条件で 6 種別のデータを横断検索します。
   *
   * @param query 検索キーワード（最大 200 文字・空白区切り AND・最大 5 語）
   * @param requestedTypes 対象種別一覧（未指定・空時は全 6 種別）
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param titleOnly タイトル系フィールドのみ検索する場合は {@code true}
   * @param page ページ番号（0 始まり）
   * @param size ページサイズ（既定 20・最大 50）
   * @param userId 実行ユーザー ID
   * @return 横断検索レスポンス
   */
  @Transactional(readOnly = true)
  public GlobalSearchResponse search(
      String query,
      List<String> requestedTypes,
      Long projectId,
      boolean titleOnly,
      int page,
      int size,
      Long userId) {
    int safePage = Math.max(page, 0);
    int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
    List<String> selectedTypes = normalizeTypes(requestedTypes);

    // プロジェクト指定時は空検索でも存在・権限チェックを必ず行う
    Set<Long> accessibleProjectIds = resolveAccessibleProjectIds(userId, projectId);

    String trimmedQuery = query != null ? query.trim() : "";
    if (trimmedQuery.length() > MAX_QUERY_LENGTH) {
      throw new IllegalArgumentException(
          MessageResolver.msg("search.error.queryMax", MAX_QUERY_LENGTH));
    }

    Map<String, Long> emptyFacets = createEmptyFacets();
    if (trimmedQuery.isEmpty()) {
      return new GlobalSearchResponse(
          "",
          List.of(),
          false,
          projectId,
          titleOnly,
          selectedTypes,
          emptyFacets,
          0L,
          0L,
          false,
          0,
          safeSize,
          0,
          List.of());
    }

    List<String> terms = parseTerms(trimmedQuery);
    if (terms.isEmpty()) {
      return new GlobalSearchResponse(
          "",
          List.of(),
          false,
          projectId,
          titleOnly,
          selectedTypes,
          emptyFacets,
          0L,
          0L,
          false,
          0,
          safeSize,
          0,
          List.of());
    }

    List<String> escapedPatterns =
        terms.stream().map(t -> "%" + escapeLike(t.toLowerCase(Locale.ROOT)) + "%").toList();

    Map<String, Long> facetCounts = createEmptyFacets();
    List<GlobalSearchItemResponse> merged = new ArrayList<>();
    PageRequest capPage = PageRequest.of(0, MAX_RESULTS);

    // 1. ISSUE（PERF-M2: 選択種別は Page#getTotalElements() をファセットに流用し二重 COUNT(*) を回避）
    if (!accessibleProjectIds.isEmpty()) {
      Specification<Issue> issueSpec =
          buildIssueSpec(accessibleProjectIds, escapedPatterns, titleOnly);
      if (selectedTypes.contains(TYPE_ISSUE)) {
        PageRequest req =
            capPage.withSort(Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));
        Page<Issue> resultPage = issueRepository.findAll(issueSpec, req);
        facetCounts.put(TYPE_ISSUE, resultPage.getTotalElements());
        for (Issue issue : resultPage.getContent()) {
          merged.add(toIssueItem(issue, terms));
        }
      } else {
        facetCounts.put(TYPE_ISSUE, issueRepository.count(issueSpec));
      }
    }

    // 2. WIKI
    if (!accessibleProjectIds.isEmpty()) {
      Specification<WikiPage> wikiSpec =
          buildWikiSpec(accessibleProjectIds, escapedPatterns, titleOnly);
      if (selectedTypes.contains(TYPE_WIKI)) {
        PageRequest req =
            capPage.withSort(Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));
        Page<WikiPage> resultPage = wikiPageRepository.findAll(wikiSpec, req);
        facetCounts.put(TYPE_WIKI, resultPage.getTotalElements());
        for (WikiPage wiki : resultPage.getContent()) {
          merged.add(toWikiItem(wiki, terms));
        }
      } else {
        facetCounts.put(TYPE_WIKI, wikiPageRepository.count(wikiSpec));
      }
    }

    // 3. COMMENT (titleOnly 時は対象外)
    if (!titleOnly && !accessibleProjectIds.isEmpty()) {
      Specification<IssueJournal> commentSpec =
          buildCommentSpec(accessibleProjectIds, escapedPatterns);
      if (selectedTypes.contains(TYPE_COMMENT)) {
        PageRequest req =
            capPage.withSort(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<IssueJournal> resultPage = issueJournalRepository.findAll(commentSpec, req);
        facetCounts.put(TYPE_COMMENT, resultPage.getTotalElements());
        for (IssueJournal journal : resultPage.getContent()) {
          merged.add(toCommentItem(journal, terms));
        }
      } else {
        facetCounts.put(TYPE_COMMENT, issueJournalRepository.count(commentSpec));
      }
    }

    // 4. COMMIT (titleOnly 時は対象外)
    if (!titleOnly && !accessibleProjectIds.isEmpty()) {
      Specification<RepositoryCommit> commitSpec =
          buildCommitSpec(accessibleProjectIds, escapedPatterns);
      if (selectedTypes.contains(TYPE_COMMIT)) {
        PageRequest req =
            capPage.withSort(Sort.by(Sort.Order.desc("committedAt"), Sort.Order.desc("id")));
        Page<RepositoryCommit> resultPage = repositoryCommitRepository.findAll(commitSpec, req);
        facetCounts.put(TYPE_COMMIT, resultPage.getTotalElements());
        for (RepositoryCommit commit : resultPage.getContent()) {
          merged.add(toCommitItem(commit, terms));
        }
      } else {
        facetCounts.put(TYPE_COMMIT, repositoryCommitRepository.count(commitSpec));
      }
    }

    // 5. NEWS (projectId 未指定時はシステム全体のお知らせも含む)
    boolean includeGlobal = projectId == null;
    if (includeGlobal || !accessibleProjectIds.isEmpty()) {
      Specification<News> newsSpec =
          buildNewsSpec(accessibleProjectIds, includeGlobal, escapedPatterns, titleOnly);
      if (selectedTypes.contains(TYPE_NEWS)) {
        PageRequest req =
            capPage.withSort(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<News> resultPage = newsRepository.findAll(newsSpec, req);
        facetCounts.put(TYPE_NEWS, resultPage.getTotalElements());
        for (News news : resultPage.getContent()) {
          merged.add(toNewsItem(news, terms));
        }
      } else {
        facetCounts.put(TYPE_NEWS, newsRepository.count(newsSpec));
      }
    }

    // 6. NEWS_COMMENT (titleOnly 時は対象外)
    if (!titleOnly && (includeGlobal || !accessibleProjectIds.isEmpty())) {
      Specification<NewsComment> newsCommentSpec =
          buildNewsCommentSpec(accessibleProjectIds, includeGlobal, escapedPatterns);
      if (selectedTypes.contains(TYPE_NEWS_COMMENT)) {
        PageRequest req =
            capPage.withSort(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<NewsComment> resultPage = newsCommentRepository.findAll(newsCommentSpec, req);
        facetCounts.put(TYPE_NEWS_COMMENT, resultPage.getTotalElements());
        for (NewsComment comment : resultPage.getContent()) {
          merged.add(toNewsCommentItem(comment, terms));
        }
      } else {
        facetCounts.put(TYPE_NEWS_COMMENT, newsCommentRepository.count(newsCommentSpec));
      }
    }

    long totalCount = 0L;
    for (String type : selectedTypes) {
      totalCount += facetCounts.getOrDefault(type, 0L);
    }

    merged.sort(RESULT_COMPARATOR);
    boolean truncated = totalCount > MAX_RESULTS;
    List<GlobalSearchItemResponse> capped =
        merged.size() > MAX_RESULTS ? merged.subList(0, MAX_RESULTS) : merged;

    int displayedTotal = capped.size();
    int totalPages = displayedTotal == 0 ? 0 : (displayedTotal + safeSize - 1) / safeSize;
    int effectivePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
    int fromIdx = effectivePage * safeSize;
    int toIdx = Math.min(fromIdx + safeSize, displayedTotal);
    List<GlobalSearchItemResponse> pageItems =
        fromIdx < displayedTotal ? new ArrayList<>(capped.subList(fromIdx, toIdx)) : List.of();

    return new GlobalSearchResponse(
        trimmedQuery,
        terms,
        true,
        projectId,
        titleOnly,
        selectedTypes,
        facetCounts,
        totalCount,
        displayedTotal,
        truncated,
        effectivePage,
        safeSize,
        totalPages,
        pageItems);
  }

  private Specification<Issue> buildIssueSpec(
      Set<Long> projectIds, List<String> patterns, boolean titleOnly) {
    return (root, query, cb) -> {
      if (isDataQuery(query)) {
        root.fetch("project", JoinType.LEFT);
        root.fetch("author", JoinType.LEFT);
      }
      List<Predicate> preds = new ArrayList<>();
      preds.add(root.get("project").get("id").in(projectIds));
      for (String pattern : patterns) {
        Predicate subjectLike = cb.like(cb.lower(root.get("subject")), pattern, LIKE_ESCAPE);
        if (titleOnly) {
          preds.add(subjectLike);
        } else {
          Predicate descLike =
              cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern, LIKE_ESCAPE);
          preds.add(cb.or(subjectLike, descLike));
        }
      }
      return cb.and(preds.toArray(new Predicate[0]));
    };
  }

  private Specification<WikiPage> buildWikiSpec(
      Set<Long> projectIds, List<String> patterns, boolean titleOnly) {
    return (root, query, cb) -> {
      if (isDataQuery(query)) {
        root.fetch("project", JoinType.LEFT);
        root.fetch("author", JoinType.LEFT);
        root.fetch("updatedBy", JoinType.LEFT);
      }
      List<Predicate> preds = new ArrayList<>();
      preds.add(root.get("project").get("id").in(projectIds));
      for (String pattern : patterns) {
        Predicate titleLike = cb.like(cb.lower(root.get("title")), pattern, LIKE_ESCAPE);
        if (titleOnly) {
          preds.add(titleLike);
        } else {
          Predicate contentLike =
              cb.like(cb.lower(cb.coalesce(root.get("content"), "")), pattern, LIKE_ESCAPE);
          preds.add(cb.or(titleLike, contentLike));
        }
      }
      return cb.and(preds.toArray(new Predicate[0]));
    };
  }

  private Specification<IssueJournal> buildCommentSpec(
      Set<Long> projectIds, List<String> patterns) {
    return (root, query, cb) -> {
      if (isDataQuery(query)) {
        root.fetch("issue", JoinType.INNER).fetch("project", JoinType.INNER);
        root.fetch("user", JoinType.LEFT);
      }
      List<Predicate> preds = new ArrayList<>();
      preds.add(root.get("issue").get("project").get("id").in(projectIds));
      preds.add(cb.isNotNull(root.get("notes")));
      preds.add(cb.notEqual(cb.trim(root.get("notes")), ""));
      for (String pattern : patterns) {
        preds.add(cb.like(cb.lower(root.get("notes")), pattern, LIKE_ESCAPE));
      }
      return cb.and(preds.toArray(new Predicate[0]));
    };
  }

  private Specification<RepositoryCommit> buildCommitSpec(
      Set<Long> projectIds, List<String> patterns) {
    return (root, query, cb) -> {
      if (isDataQuery(query)) {
        root.fetch("repository", JoinType.INNER).fetch("project", JoinType.INNER);
      }
      List<Predicate> preds = new ArrayList<>();
      preds.add(root.get("repository").get("project").get("id").in(projectIds));
      for (String pattern : patterns) {
        Predicate msgLike =
            cb.like(cb.lower(cb.coalesce(root.get("message"), "")), pattern, LIKE_ESCAPE);
        Predicate shaLike = cb.like(cb.lower(root.get("commitSha")), pattern, LIKE_ESCAPE);
        preds.add(cb.or(msgLike, shaLike));
      }
      return cb.and(preds.toArray(new Predicate[0]));
    };
  }

  @SuppressWarnings("unchecked")
  private Specification<News> buildNewsSpec(
      Set<Long> projectIds, boolean includeGlobal, List<String> patterns, boolean titleOnly) {
    return (root, query, cb) -> {
      Join<News, Project> projectJoin;
      if (isDataQuery(query)) {
        Fetch<News, Project> projectFetch = root.fetch("project", JoinType.LEFT);
        root.fetch("author", JoinType.LEFT);
        projectJoin = (Join<News, Project>) projectFetch;
      } else {
        projectJoin = root.join("project", JoinType.LEFT);
      }
      List<Predicate> preds = new ArrayList<>();
      if (includeGlobal) {
        if (projectIds.isEmpty()) {
          preds.add(cb.isNull(root.get("project")));
        } else {
          preds.add(cb.or(cb.isNull(root.get("project")), projectJoin.get("id").in(projectIds)));
        }
      } else {
        preds.add(projectJoin.get("id").in(projectIds));
      }
      for (String pattern : patterns) {
        Predicate titleLike = cb.like(cb.lower(root.get("title")), pattern, LIKE_ESCAPE);
        if (titleOnly) {
          preds.add(titleLike);
        } else {
          Predicate summaryLike =
              cb.like(cb.lower(cb.coalesce(root.get("summary"), "")), pattern, LIKE_ESCAPE);
          Predicate contentLike =
              cb.like(cb.lower(cb.coalesce(root.get("content"), "")), pattern, LIKE_ESCAPE);
          preds.add(cb.or(titleLike, summaryLike, contentLike));
        }
      }
      return cb.and(preds.toArray(new Predicate[0]));
    };
  }

  @SuppressWarnings("unchecked")
  private Specification<NewsComment> buildNewsCommentSpec(
      Set<Long> projectIds, boolean includeGlobal, List<String> patterns) {
    return (root, query, cb) -> {
      Join<NewsComment, News> newsJoin;
      Join<News, Project> projectJoin;
      if (isDataQuery(query)) {
        Fetch<NewsComment, News> newsFetch = root.fetch("news", JoinType.INNER);
        Fetch<News, Project> projectFetch = newsFetch.fetch("project", JoinType.LEFT);
        root.fetch("user", JoinType.LEFT);
        newsJoin = (Join<NewsComment, News>) newsFetch;
        projectJoin = (Join<News, Project>) projectFetch;
      } else {
        newsJoin = root.join("news", JoinType.INNER);
        projectJoin = newsJoin.join("project", JoinType.LEFT);
      }
      List<Predicate> preds = new ArrayList<>();
      if (includeGlobal) {
        if (projectIds.isEmpty()) {
          preds.add(cb.isNull(newsJoin.get("project")));
        } else {
          preds.add(
              cb.or(cb.isNull(newsJoin.get("project")), projectJoin.get("id").in(projectIds)));
        }
      } else {
        preds.add(projectJoin.get("id").in(projectIds));
      }
      for (String pattern : patterns) {
        preds.add(cb.like(cb.lower(root.get("content")), pattern, LIKE_ESCAPE));
      }
      return cb.and(preds.toArray(new Predicate[0]));
    };
  }

  private boolean isDataQuery(jakarta.persistence.criteria.CriteriaQuery<?> query) {
    if (query == null) {
      return false;
    }
    Class<?> resultType = query.getResultType();
    return resultType != Long.class && resultType != long.class;
  }

  private GlobalSearchItemResponse toIssueItem(Issue issue, List<String> terms) {
    OffsetDateTime dt = issue.getUpdatedAt() != null ? issue.getUpdatedAt() : issue.getCreatedAt();
    return new GlobalSearchItemResponse(
        TYPE_ISSUE,
        MessageResolver.msg("search.type.issue"),
        issue.getId(),
        null,
        issue.getProject().getId(),
        issue.getProject().getName(),
        "#" + issue.getId() + " " + issue.getSubject(),
        buildSnippet(issue.getDescription(), terms),
        issue.getAuthor().getDisplayName(),
        dt);
  }

  private GlobalSearchItemResponse toWikiItem(WikiPage wiki, List<String> terms) {
    OffsetDateTime dt = wiki.getUpdatedAt() != null ? wiki.getUpdatedAt() : wiki.getCreatedAt();
    String authorName =
        wiki.getUpdatedBy() != null
            ? wiki.getUpdatedBy().getDisplayName()
            : wiki.getAuthor().getDisplayName();
    return new GlobalSearchItemResponse(
        TYPE_WIKI,
        "Wiki",
        wiki.getId(),
        null,
        wiki.getProject().getId(),
        wiki.getProject().getName(),
        wiki.getTitle(),
        buildSnippet(wiki.getContent(), terms),
        authorName,
        dt);
  }

  private GlobalSearchItemResponse toCommentItem(IssueJournal journal, List<String> terms) {
    Issue issue = journal.getIssue();
    return new GlobalSearchItemResponse(
        TYPE_COMMENT,
        MessageResolver.msg("search.type.issueComment"),
        journal.getId(),
        issue.getId(),
        issue.getProject().getId(),
        issue.getProject().getName(),
        "#" + issue.getId() + " " + issue.getSubject(),
        buildSnippet(journal.getNotes(), terms),
        journal.getUser().getDisplayName(),
        journal.getCreatedAt());
  }

  private GlobalSearchItemResponse toCommitItem(RepositoryCommit commit, List<String> terms) {
    Project project = commit.getRepository().getProject();
    String shortSha =
        commit.getCommitSha() != null && commit.getCommitSha().length() > 7
            ? commit.getCommitSha().substring(0, 7)
            : commit.getCommitSha();
    String firstLine = extractFirstLine(commit.getMessage());
    return new GlobalSearchItemResponse(
        TYPE_COMMIT,
        MessageResolver.msg("search.type.commit"),
        commit.getId(),
        null,
        project.getId(),
        project.getName(),
        shortSha + " " + firstLine,
        buildSnippet(commit.getMessage(), terms),
        commit.getAuthorName(),
        commit.getCommittedAt());
  }

  private GlobalSearchItemResponse toNewsItem(News news, List<String> terms) {
    Project project = news.getProject();
    String sourceText =
        (news.getSummary() != null && !news.getSummary().isBlank())
            ? news.getSummary() + " " + (news.getContent() != null ? news.getContent() : "")
            : news.getContent();
    return new GlobalSearchItemResponse(
        TYPE_NEWS,
        MessageResolver.msg("search.type.news"),
        news.getId(),
        null,
        project != null ? project.getId() : null,
        project != null ? project.getName() : MessageResolver.msg("activity.label.systemGlobal"),
        news.getTitle(),
        buildSnippet(sourceText, terms),
        news.getAuthor().getDisplayName(),
        news.getCreatedAt());
  }

  private GlobalSearchItemResponse toNewsCommentItem(NewsComment comment, List<String> terms) {
    News news = comment.getNews();
    Project project = news.getProject();
    return new GlobalSearchItemResponse(
        TYPE_NEWS_COMMENT,
        MessageResolver.msg("search.type.newsComment"),
        comment.getId(),
        news.getId(),
        project != null ? project.getId() : null,
        project != null ? project.getName() : MessageResolver.msg("activity.label.systemGlobal"),
        news.getTitle(),
        buildSnippet(comment.getContent(), terms),
        comment.getUser().getDisplayName(),
        comment.getCreatedAt());
  }

  private Set<Long> resolveAccessibleProjectIds(Long userId, Long projectId) {
    if (projectId != null) {
      Project project =
          projectRepository
              .findById(projectId)
              .orElseThrow(
                  () ->
                      new ResourceNotFoundException(
                          MessageResolver.msg("project.error.notFound", projectId)));
      authorizationService.requireProjectView(project, userId);
      return Set.of(project.getId());
    }
    return authorizationService.findAccessibleProjectIds(userId);
  }

  private List<String> normalizeTypes(List<String> requestedTypes) {
    if (requestedTypes == null || requestedTypes.isEmpty()) {
      return ALL_TYPES;
    }
    List<String> valid =
        requestedTypes.stream()
            .filter(t -> t != null && ALL_TYPES.contains(t.trim().toUpperCase(Locale.ROOT)))
            .map(t -> t.trim().toUpperCase(Locale.ROOT))
            .distinct()
            .toList();
    return valid.isEmpty() ? ALL_TYPES : valid;
  }

  private List<String> parseTerms(String query) {
    Map<String, String> unique = new LinkedHashMap<>();
    for (String raw : query.split("[\\s\\u3000]+")) {
      String token = raw.trim();
      if (!token.isEmpty()) {
        unique.putIfAbsent(token.toLowerCase(Locale.ROOT), token);
        if (unique.size() >= MAX_TERMS) {
          break;
        }
      }
    }
    return new ArrayList<>(unique.values());
  }

  private String escapeLike(String value) {
    return LikePatternUtils.escapeLike(value);
  }

  private Map<String, Long> createEmptyFacets() {
    Map<String, Long> map = new LinkedHashMap<>();
    for (String type : ALL_TYPES) {
      map.put(type, 0L);
    }
    return map;
  }

  private String extractFirstLine(String text) {
    if (text == null || text.isBlank()) {
      return MessageResolver.msg("activity.label.noMessage");
    }
    String first = text.split("\\R", 2)[0].trim();
    return first.length() > 80 ? first.substring(0, 80) + "..." : first;
  }

  private String buildSnippet(String text, List<String> terms) {
    if (text == null || text.isBlank()) {
      return null;
    }
    String normalized = text.replaceAll("\\s+", " ").trim();
    if (normalized.length() <= SNIPPET_MAX_LENGTH) {
      return normalized;
    }
    String lower = normalized.toLowerCase(Locale.ROOT);
    int firstHit = -1;
    for (String term : terms) {
      int idx = lower.indexOf(term.toLowerCase(Locale.ROOT));
      if (idx >= 0 && (firstHit < 0 || idx < firstHit)) {
        firstHit = idx;
      }
    }
    int start = firstHit >= 0 ? Math.max(0, firstHit - SNIPPET_CONTEXT_BEFORE) : 0;
    int end = Math.min(normalized.length(), start + SNIPPET_MAX_LENGTH);
    StringBuilder sb = new StringBuilder();
    if (start > 0) {
      sb.append("...");
    }
    sb.append(normalized, start, end);
    if (end < normalized.length()) {
      sb.append("...");
    }
    return sb.toString();
  }
}
