package org.parfait.prjmgr.backend.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.parfait.prjmgr.backend.dto.TimeEntryRequest;
import org.parfait.prjmgr.backend.dto.TimeEntryResponse;
import org.parfait.prjmgr.backend.dto.TimeSummaryResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.TimeEntry;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.TimeEntryRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 作業時間（工数）記録・集計のビジネスロジックを提供するサービス。 */
@Service
public class TimeEntryService {

  private static final Logger log = LoggerFactory.getLogger(TimeEntryService.class);

  private final TimeEntryRepository timeEntryRepository;
  private final ProjectRepository projectRepository;
  private final IssueRepository issueRepository;
  private final UserRepository userRepository;
  private final AuthorizationService authorizationService;

  @PersistenceContext private EntityManager entityManager;

  public TimeEntryService(
      TimeEntryRepository timeEntryRepository,
      ProjectRepository projectRepository,
      IssueRepository issueRepository,
      UserRepository userRepository,
      AuthorizationService authorizationService) {
    this.timeEntryRepository = timeEntryRepository;
    this.projectRepository = projectRepository;
    this.issueRepository = issueRepository;
    this.userRepository = userRepository;
    this.authorizationService = authorizationService;
  }

  /**
   * 検索条件に一致する工数記録をページング取得します。
   *
   * @param projectId プロジェクトID（任意）
   * @param issueId チケットID（任意）
   * @param userId 作業ユーザーID（任意）
   * @param from 集計開始日（任意）
   * @param to 集計終了日（任意）
   * @param currentUserId 閲覧実行ユーザーのID
   * @param pageable ページング情報
   * @return 工数記録ページ
   */
  @Transactional(readOnly = true)
  public Page<TimeEntryResponse> searchTimeEntries(
      Long projectId,
      Long issueId,
      Long userId,
      LocalDate from,
      LocalDate to,
      Long currentUserId,
      Pageable pageable) {
    Specification<TimeEntry> spec = buildSpec(projectId, issueId, userId, from, to, currentUserId);
    return timeEntryRepository.findAll(spec, pageable).map(TimeEntryResponse::from);
  }

  /**
   * 検索条件に一致する工数記録の合計時間と件数を集計します。
   *
   * @param projectId プロジェクトID（任意）
   * @param issueId チケットID（任意）
   * @param userId 作業ユーザーID（任意）
   * @param from 集計開始日（任意）
   * @param to 集計終了日（任意）
   * @param currentUserId 集計実行ユーザーのID
   * @return 合計工数サマリー
   */
  @Transactional(readOnly = true)
  public TimeSummaryResponse summarizeTimeEntries(
      Long projectId, Long issueId, Long userId, LocalDate from, LocalDate to, Long currentUserId) {
    Specification<TimeEntry> spec = buildSpec(projectId, issueId, userId, from, to, currentUserId);
    if (entityManager != null) {
      CriteriaBuilder cb = entityManager.getCriteriaBuilder();
      CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
      Root<TimeEntry> root = cq.from(TimeEntry.class);
      Predicate predicate = spec.toPredicate(root, cq, cb);
      cq.multiselect(cb.coalesce(cb.sum(root.get("hours")), BigDecimal.ZERO), cb.count(root));
      if (predicate != null) {
        cq.where(predicate);
      }
      Object[] row = entityManager.createQuery(cq).getSingleResult();
      BigDecimal total = row[0] instanceof BigDecimal bd ? bd : BigDecimal.ZERO;
      long count = row[1] instanceof Number num ? num.longValue() : 0L;
      return new TimeSummaryResponse(total, count);
    }
    List<TimeEntry> entries = timeEntryRepository.findAll(spec);
    BigDecimal total =
        entries.stream().map(TimeEntry::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    return new TimeSummaryResponse(total, entries.size());
  }

  /**
   * 新規工数記録を登録します。対象プロジェクトの {@code TIME_LOG} 権限が必要です。
   *
   * @param request 工数登録リクエスト
   * @param userId 登録ユーザーのID
   * @return 登録された工数記録
   */
  @Transactional
  public TimeEntryResponse createTimeEntry(TimeEntryRequest request, Long userId) {
    authorizationService.requireProjectPermission(request.projectId(), userId, "TIME_LOG");
    TimeEntry entry = new TimeEntry();
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));
    entry.setUser(user);
    applyFields(entry, request);
    TimeEntry saved = timeEntryRepository.save(entry);
    log.info(
        "工数を記録しました: timeEntryId={}, projectId={}, userId={}, hours={}",
        saved.getId(),
        saved.getProject().getId(),
        userId,
        saved.getHours());
    return TimeEntryResponse.from(saved);
  }

  /**
   * 既存の工数記録を更新します。
   *
   * <p>記録者本人であれば編集可能で、他者の記録を更新する場合は {@code PROJECT_MANAGE} 権限が必要です。
   *
   * @param id 工数記録ID
   * @param request 工数更新リクエスト
   * @param operatorUserId 操作実行ユーザーのID
   * @return 更新された工数記録
   */
  @Transactional
  public TimeEntryResponse updateTimeEntry(Long id, TimeEntryRequest request, Long operatorUserId) {
    TimeEntry entry =
        timeEntryRepository
            .findById(id)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("timeEntry.error.notFound", id)));
    Long originalProjectId = entry.getProject().getId();
    Long targetProjectId = request.projectId();
    if (entry.getUser().getId().equals(operatorUserId)) {
      // 本人更新時でも元プロジェクトおよび変更先プロジェクトへの TIME_LOG 権限を必須検証する（SEC-M7）
      authorizationService.requireProjectPermission(originalProjectId, operatorUserId, "TIME_LOG");
      if (!originalProjectId.equals(targetProjectId)) {
        authorizationService.requireProjectPermission(targetProjectId, operatorUserId, "TIME_LOG");
      }
    } else {
      // 本人以外の工数を変更する場合は元プロジェクト（および移動先プロジェクト）の管理権限を要求する
      authorizationService.requireProjectPermission(
          originalProjectId, operatorUserId, "PROJECT_MANAGE");
      if (!originalProjectId.equals(targetProjectId)) {
        authorizationService.requireProjectPermission(
            targetProjectId, operatorUserId, "PROJECT_MANAGE");
      }
    }
    applyFields(entry, request);
    return TimeEntryResponse.from(timeEntryRepository.save(entry));
  }

  /**
   * 工数記録を削除します。
   *
   * <p>記録者本人であれば削除可能で、他者の記録を削除する場合は {@code PROJECT_MANAGE} 権限が必要です。
   *
   * @param id 工数記録ID
   * @param operatorUserId 操作実行ユーザーのID
   */
  @Transactional
  public void deleteTimeEntry(Long id, Long operatorUserId) {
    TimeEntry entry =
        timeEntryRepository
            .findById(id)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("timeEntry.error.notFound", id)));
    // 本人削除時は元プロジェクトの TIME_LOG 権限、他者削除時は PROJECT_MANAGE 権限を要求する（SEC-M7）
    if (entry.getUser().getId().equals(operatorUserId)) {
      authorizationService.requireProjectPermission(
          entry.getProject().getId(), operatorUserId, "TIME_LOG");
    } else {
      authorizationService.requireProjectPermission(
          entry.getProject().getId(), operatorUserId, "PROJECT_MANAGE");
    }
    timeEntryRepository.delete(entry);
    log.info("工数記録を削除しました: timeEntryId={}, operatorUserId={}", id, operatorUserId);
  }

  /**
   * リクエスト内容を工数記録エンティティへ反映します。
   *
   * @param entry 反映先の工数記録エンティティ
   * @param request リクエストDTO
   */
  private void applyFields(TimeEntry entry, TimeEntryRequest request) {
    Project project =
        projectRepository
            .findById(request.projectId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("project.error.notFound", request.projectId())));
    Issue issue = null;
    if (request.issueId() != null) {
      issue =
          issueRepository
              .findById(request.issueId())
              .orElseThrow(
                  () ->
                      new ResourceNotFoundException(
                          MessageResolver.msg("issue.error.notFound", request.issueId())));
      if (!issue.getProject().getId().equals(project.getId())) {
        // 他プロジェクトのチケット紐付けによる非公開チケット題名漏洩・存在推測を防止する
        throw new ResourceNotFoundException(
            MessageResolver.msg("issue.error.notFound", request.issueId()));
      }
    }
    entry.setProject(project);
    entry.setIssue(issue);
    entry.setActivityName(request.activityName());
    entry.setSpentOn(request.spentOn());
    entry.setHours(request.hours());
    entry.setComments(request.comments());
  }

  /**
   * 閲覧権限および任意指定のフィルタ条件から動的な JPA {@link Specification} を組み立てます。
   *
   * @param projectId プロジェクトID（任意）
   * @param issueId チケットID（任意）
   * @param userId 作業ユーザーID（任意）
   * @param from 集計開始日（任意）
   * @param to 集計終了日（任意）
   * @param currentUserId 閲覧実行ユーザーのID
   * @return 組み立てられた検索条件 Specification
   */
  private Specification<TimeEntry> buildSpec(
      Long projectId, Long issueId, Long userId, LocalDate from, LocalDate to, Long currentUserId) {
    // 初期状態は常に真となる述語から開始し、指定された条件を AND で連結する
    Specification<TimeEntry> spec = (root, query, cb) -> cb.conjunction();
    if (!authorizationService.isSystemAdmin(currentUserId)) {
      List<Long> memberProjectIds = authorizationService.findMemberProjectIds(currentUserId);
      // 非管理者は公開プロジェクトまたは自身がメンバーとして所属するプロジェクトのみ閲覧可能とする
      // 所属プロジェクトが空の場合は空リストに対する IN 句を避けるため公開フラグのみで絞り込む
      spec =
          spec.and(
              (root, query, cb) ->
                  memberProjectIds.isEmpty()
                      ? cb.isTrue(root.get("project").get("publicProject"))
                      : cb.or(
                          cb.isTrue(root.get("project").get("publicProject")),
                          root.get("project").get("id").in(memberProjectIds)));
    }
    if (projectId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("project").get("id"), projectId));
    }
    if (issueId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("issue").get("id"), issueId));
    }
    if (userId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("user").get("id"), userId));
    }
    if (from != null) {
      spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("spentOn"), from));
    }
    if (to != null) {
      spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("spentOn"), to));
    }
    return spec;
  }
}
