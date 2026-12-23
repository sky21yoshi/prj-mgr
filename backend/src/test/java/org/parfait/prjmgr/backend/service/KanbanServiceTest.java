package org.parfait.prjmgr.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.parfait.prjmgr.backend.dto.KanbanCardItem;
import org.parfait.prjmgr.backend.dto.KanbanMoveResponse;
import org.parfait.prjmgr.backend.dto.KanbanResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link KanbanService} の単体テスト。 */
@ExtendWith(MockitoExtension.class)
class KanbanServiceTest {

  private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
  private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 12, 23);
  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-23T03:00:00Z"), JST);

  @Mock private IssueRepository issueRepository;
  @Mock private IssueStatusRepository issueStatusRepository;
  @Mock private ProjectRepository projectRepository;
  @Mock private ProjectMemberRepository projectMemberRepository;
  @Mock private AuthorizationService authorizationService;
  @Mock private IssueService issueService;

  private KanbanService kanbanService;
  private Project project;
  private Tracker tracker;
  private IssueStatus newStatus;
  private IssueStatus inProgressStatus;
  private IssueStatus closedStatus;
  private Priority highPriority;
  private Priority lowPriority;

  @BeforeEach
  void setUp() {
    kanbanService =
        new KanbanService(
            issueRepository,
            issueStatusRepository,
            projectRepository,
            projectMemberRepository,
            authorizationService,
            issueService,
            FIXED_CLOCK);

    project = new Project();
    ReflectionTestUtils.setField(project, "id", 1L);
    project.setName("サンプルPJ");
    project.setPublicProject(true);

    tracker = new Tracker();
    ReflectionTestUtils.setField(tracker, "id", 1L);
    tracker.setName("Feature");

    newStatus = new IssueStatus();
    ReflectionTestUtils.setField(newStatus, "id", 1L);
    newStatus.setName("新規");
    newStatus.setClosed(false);
    newStatus.setDisplayOrder(1);

    inProgressStatus = new IssueStatus();
    ReflectionTestUtils.setField(inProgressStatus, "id", 2L);
    inProgressStatus.setName("進行中");
    inProgressStatus.setClosed(false);
    inProgressStatus.setDisplayOrder(2);

    closedStatus = new IssueStatus();
    ReflectionTestUtils.setField(closedStatus, "id", 4L);
    closedStatus.setName("完了");
    closedStatus.setClosed(true);
    closedStatus.setDisplayOrder(4);

    highPriority = new Priority();
    ReflectionTestUtils.setField(highPriority, "id", 1L);
    highPriority.setName("高");
    highPriority.setDisplayOrder(1);

    lowPriority = new Priority();
    ReflectionTestUtils.setField(lowPriority, "id", 2L);
    lowPriority.setName("低");
    lowPriority.setDisplayOrder(2);
  }

  @Test
  @SuppressWarnings("unchecked")
  void buildsColumnsSortedByDueDatePriorityUpdatedAtAndFlagsMovableCards() {
    Issue parentWithChildren =
        buildIssue(
            10L, "親チケット", newStatus, lowPriority, LocalDate.of(2026, 12, 20), OffsetDateTime.now());
    Issue childEarlyHigh =
        buildIssue(
            11L,
            "高優先度チケット",
            newStatus,
            highPriority,
            LocalDate.of(2026, 12, 20),
            OffsetDateTime.now());
    Issue noDueDate = buildIssue(12L, "期日なし", newStatus, highPriority, null, OffsetDateTime.now());

    Role devRole = new Role();
    devRole.setPermissions(List.of("ISSUE_VIEW", "ISSUE_EDIT"));
    ProjectMember member = new ProjectMember();
    member.setProject(project);
    member.setRoles(Set.of(devRole));

    when(issueStatusRepository.findAllByOrderByDisplayOrderAsc())
        .thenReturn(List.of(newStatus, inProgressStatus, closedStatus));
    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class)))
        .thenReturn(List.of(noDueDate, parentWithChildren, childEarlyHigh));
    when(issueRepository.findParentIdsWithChildren(any())).thenReturn(List.of(10L));
    when(authorizationService.isSystemAdmin(5L)).thenReturn(false);
    when(projectMemberRepository.findByUserId(5L)).thenReturn(List.of(member));

    KanbanResponse response =
        kanbanService.getKanbanBoard(
            null, null, null, null, null, null, null, null, true, null, 5L);

    assertThat(response.today()).isEqualTo(FIXED_TODAY);
    assertThat(response.includeClosed()).isTrue();
    assertThat(response.columns()).hasSize(3);
    assertThat(response.columns().get(0).statusName()).isEqualTo("新規");
    assertThat(response.columns().get(0).count()).isEqualTo(3);

    List<KanbanCardItem> cards = response.columns().get(0).cards();
    // 同日期日内で優先度表示順 1(11) -> 2(10)、期日未設定(12)は末尾
    assertThat(cards).extracting(KanbanCardItem::id).containsExactly(11L, 10L, 12L);
    assertThat(cards.get(0).overdue()).isTrue();
    assertThat(cards.get(0).editable()).isTrue();
    assertThat(cards.get(0).movable()).isTrue();
    // 子持ち親(10)は editable=true だが hasChildren=true のため movable=false
    assertThat(cards.get(1).hasChildren()).isTrue();
    assertThat(cards.get(1).movable()).isFalse();
  }

  @Test
  @SuppressWarnings("unchecked")
  void excludesClosedColumnsWhenIncludeClosedIsFalseAndTruncatesAtLimit() {
    List<Issue> issues = new ArrayList<>();
    for (long i = 1; i <= 4; i++) {
      issues.add(
          buildIssue(i, "タスク" + i, newStatus, highPriority, LocalDate.of(2026, 12, 25), null));
    }

    when(issueStatusRepository.findAllByOrderByDisplayOrderAsc())
        .thenReturn(List.of(newStatus, closedStatus));
    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class))).thenReturn(issues);
    when(issueRepository.findParentIdsWithChildren(any())).thenReturn(List.of());
    when(authorizationService.isSystemAdmin(1L)).thenReturn(true);

    KanbanResponse response =
        kanbanService.getKanbanBoard(null, null, null, null, null, null, null, null, false, 2, 1L);

    assertThat(response.includeClosed()).isFalse();
    assertThat(response.columns()).hasSize(1);
    assertThat(response.columns().get(0).closed()).isFalse();
    assertThat(response.totalCount()).isEqualTo(4);
    assertThat(response.limit()).isEqualTo(2);
    assertThat(response.truncated()).isTrue();
    assertThat(response.columns().get(0).count()).isEqualTo(2);
  }

  @Test
  void returnsUnchangedForSameStatusAndRejectsParentWithChildren() {
    Issue issue = buildIssue(10L, "タスク", newStatus, highPriority, null, null);
    when(issueRepository.findById(10L)).thenReturn(Optional.of(issue));
    when(issueStatusRepository.findById(1L)).thenReturn(Optional.of(newStatus));

    KanbanMoveResponse sameRes = kanbanService.moveIssueStatus(10L, 1L, 5L);
    assertThat(sameRes.changed()).isFalse();
    assertThat(sameRes.parentRefreshRequired()).isFalse();
    verify(issueService, never()).updateIssue(any(), any(), any());

    when(issueStatusRepository.findById(2L)).thenReturn(Optional.of(inProgressStatus));
    when(issueRepository.existsByParentId(10L)).thenReturn(true);
    assertThatThrownBy(() -> kanbanService.moveIssueStatus(10L, 2L, 5L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("自動集計");
  }

  @Test
  void rejectsMissingOrUnauthorizedProject() {
    when(projectRepository.findById(999L)).thenReturn(Optional.empty());
    assertThatThrownBy(
            () ->
                kanbanService.getKanbanBoard(
                    999L, null, null, null, null, null, null, null, true, null, 1L))
        .isInstanceOf(ResourceNotFoundException.class);

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    doThrow(new AccessDeniedException("権限なし"))
        .when(authorizationService)
        .requireProjectView(project, 99L);
    assertThatThrownBy(
            () ->
                kanbanService.getKanbanBoard(
                    1L, null, null, null, null, null, null, null, true, null, 99L))
        .isInstanceOf(AccessDeniedException.class);
  }

  private Issue buildIssue(
      Long id,
      String subject,
      IssueStatus status,
      Priority priority,
      LocalDate dueDate,
      OffsetDateTime updatedAt) {
    Issue issue = new Issue();
    ReflectionTestUtils.setField(issue, "id", id);
    issue.setProject(project);
    issue.setTracker(tracker);
    issue.setStatus(status);
    issue.setPriority(priority);
    issue.setSubject(subject);
    issue.setDueDate(dueDate);
    ReflectionTestUtils.setField(issue, "updatedAt", updatedAt);
    return issue;
  }
}
