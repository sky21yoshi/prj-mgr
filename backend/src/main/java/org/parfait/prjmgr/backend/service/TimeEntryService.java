package org.parfait.prjmgr.backend.service;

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

  @Transactional(readOnly = true)
  public TimeSummaryResponse summarizeTimeEntries(
      Long projectId, Long issueId, Long userId, LocalDate from, LocalDate to, Long currentUserId) {
    Specification<TimeEntry> spec = buildSpec(projectId, issueId, userId, from, to, currentUserId);
    List<TimeEntry> entries = timeEntryRepository.findAll(spec);
    BigDecimal total =
        entries.stream().map(TimeEntry::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    return new TimeSummaryResponse(total, entries.size());
  }

  @Transactional
  public TimeEntryResponse createTimeEntry(TimeEntryRequest request, Long userId) {
    authorizationService.requireProjectPermission(request.projectId(), userId, "TIME_LOG");
    TimeEntry entry = new TimeEntry();
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + userId));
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

  @Transactional
  public TimeEntryResponse updateTimeEntry(Long id, TimeEntryRequest request, Long operatorUserId) {
    TimeEntry entry =
        timeEntryRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("工数記録が見つかりません: " + id));
    if (!entry.getUser().getId().equals(operatorUserId)) {
      authorizationService.requireProjectPermission(
          entry.getProject().getId(), operatorUserId, "PROJECT_MANAGE");
    }
    applyFields(entry, request);
    return TimeEntryResponse.from(timeEntryRepository.save(entry));
  }

  @Transactional
  public void deleteTimeEntry(Long id, Long operatorUserId) {
    TimeEntry entry =
        timeEntryRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("工数記録が見つかりません: " + id));
    if (!entry.getUser().getId().equals(operatorUserId)) {
      authorizationService.requireProjectPermission(
          entry.getProject().getId(), operatorUserId, "PROJECT_MANAGE");
    }
    timeEntryRepository.delete(entry);
    log.info("工数記録を削除しました: timeEntryId={}, operatorUserId={}", id, operatorUserId);
  }

  private void applyFields(TimeEntry entry, TimeEntryRequest request) {
    Project project =
        projectRepository
            .findById(request.projectId())
            .orElseThrow(
                () -> new ResourceNotFoundException("プロジェクトが見つかりません: " + request.projectId()));
    Issue issue = null;
    if (request.issueId() != null) {
      issue =
          issueRepository
              .findById(request.issueId())
              .orElseThrow(
                  () -> new ResourceNotFoundException("チケットが見つかりません: " + request.issueId()));
    }
    entry.setProject(project);
    entry.setIssue(issue);
    entry.setActivityName(request.activityName());
    entry.setSpentOn(request.spentOn());
    entry.setHours(request.hours());
    entry.setComments(request.comments());
  }

  private Specification<TimeEntry> buildSpec(
      Long projectId, Long issueId, Long userId, LocalDate from, LocalDate to, Long currentUserId) {
    Specification<TimeEntry> spec = (root, query, cb) -> cb.conjunction();
    if (!authorizationService.isSystemAdmin(currentUserId)) {
      List<Long> memberProjectIds = authorizationService.findMemberProjectIds(currentUserId);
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
