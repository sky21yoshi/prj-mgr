package org.parfait.prjmgr.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.parfait.prjmgr.backend.dto.GanttIssueItem;
import org.parfait.prjmgr.backend.dto.GanttResponse;
import org.parfait.prjmgr.backend.entity.Holiday;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.HolidayRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link GanttService} の単体テスト。 */
@ExtendWith(MockitoExtension.class)
class GanttServiceTest {

  private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
  private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 12, 21);
  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-21T03:00:00Z"), JST);

  @Mock private IssueRepository issueRepository;
  @Mock private ProjectRepository projectRepository;
  @Mock private VersionRepository versionRepository;
  @Mock private HolidayRepository holidayRepository;
  @Mock private AuthorizationService authorizationService;
  @Mock private IssueService issueService;

  private GanttService ganttService;
  private Project project;
  private Tracker tracker;
  private IssueStatus openStatus;
  private IssueStatus closedStatus;
  private Priority priority;

  @BeforeEach
  void setUp() {
    ganttService =
        new GanttService(
            issueRepository,
            projectRepository,
            versionRepository,
            holidayRepository,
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

    openStatus = new IssueStatus();
    ReflectionTestUtils.setField(openStatus, "id", 1L);
    openStatus.setName("進行中");
    openStatus.setClosed(false);

    closedStatus = new IssueStatus();
    ReflectionTestUtils.setField(closedStatus, "id", 4L);
    closedStatus.setName("完了");
    closedStatus.setClosed(true);

    priority = new Priority();
    ReflectionTestUtils.setField(priority, "id", 1L);
    priority.setName("通常");
  }

  @Test
  @SuppressWarnings("unchecked")
  void sortsByStartDateDueDateIdWithinHierarchyAndPromotesOrphanChildren() {
    Issue parentLate =
        issue(10L, null, openStatus, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 25));
    Issue parentEarly =
        issue(20L, null, openStatus, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
    Issue childB =
        issue(22L, parentEarly, openStatus, LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 10));
    Issue childA =
        issue(21L, parentEarly, openStatus, LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 8));
    Issue noDateRoot = issue(5L, null, openStatus, null, null);

    // フィルタ結果に含まれない親を持つ孤立子チケット（ルート昇格対象）
    Issue excludedParent = issue(999L, null, closedStatus, null, null);
    Issue orphanChild =
        issue(
            30L, excludedParent, openStatus, LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 6));

    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class)))
        .thenReturn(List.of(noDateRoot, parentLate, childB, orphanChild, parentEarly, childA));
    when(versionRepository.findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc(any()))
        .thenReturn(List.of());

    GanttResponse response =
        ganttService.getGanttData(
            null, null, true, null, null, null, null, null, null, null, null, 1L);

    assertThat(response.today()).isEqualTo(FIXED_TODAY);
    assertThat(response.items())
        .extracting(GanttIssueItem::id)
        .containsExactly(20L, 21L, 22L, 30L, 10L, 5L);
    assertThat(response.items().get(0).depth()).isEqualTo(0);
    assertThat(response.items().get(0).hasChildren()).isTrue();
    assertThat(response.items().get(1).depth()).isEqualTo(1);
    assertThat(response.items().get(1).displayParentId()).isEqualTo(20L);
    // 親除外の子チケットはルート昇格
    assertThat(response.items().get(3).id()).isEqualTo(30L);
    assertThat(response.items().get(3).depth()).isEqualTo(0);
    assertThat(response.items().get(3).displayParentId()).isNull();
  }

  @Test
  @SuppressWarnings("unchecked")
  void handlesCyclicParentReferencesWithoutInfiniteLoop() {
    Issue a = issue(1L, null, openStatus, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5));
    Issue b = issue(2L, a, openStatus, LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 6));
    a.setParent(b);

    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class))).thenReturn(List.of(a, b));
    when(versionRepository.findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc(any()))
        .thenReturn(List.of());

    GanttResponse response =
        ganttService.getGanttData(
            null, null, null, null, null, null, null, null, null, null, null, 1L);

    assertThat(response.items()).extracting(GanttIssueItem::id).containsExactlyInAnyOrder(1L, 2L);
  }

  @Test
  @SuppressWarnings("unchecked")
  void truncatesAtMaxItems500AndRecomputesHasChildren() {
    List<Issue> many = new ArrayList<>();
    for (long i = 1; i <= 505; i++) {
      many.add(issue(i, null, openStatus, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10)));
    }
    // 500 番目の親に 501 番目の子を紐付け（切り詰め後は子が表示外になるため hasChildren=false が期待）
    many.get(500).setParent(many.get(499));

    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class))).thenReturn(many);
    when(versionRepository.findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc(any()))
        .thenReturn(List.of());

    GanttResponse response =
        ganttService.getGanttData(
            null, null, null, null, null, null, null, null, null, null, null, 500, 1L);

    assertThat(response.totalCount()).isEqualTo(505);
    assertThat(response.maxItems()).isEqualTo(500);
    assertThat(response.truncated()).isTrue();
    assertThat(response.items()).hasSize(500);
    assertThat(response.items().get(499).hasChildren()).isFalse();

    // limit 未指定時は既定 100 件、500 超指定時は 500 へクランプ、カスタム 50 件も反映
    GanttResponse defaultRes =
        ganttService.getGanttData(
            null, null, null, null, null, null, null, null, null, null, null, null, 1L);
    assertThat(defaultRes.maxItems()).isEqualTo(100);
    assertThat(defaultRes.items()).hasSize(100);
    assertThat(defaultRes.truncated()).isTrue();

    GanttResponse customRes =
        ganttService.getGanttData(
            null, null, null, null, null, null, null, null, null, null, null, 50, 1L);
    assertThat(customRes.maxItems()).isEqualTo(50);
    assertThat(customRes.items()).hasSize(50);

    GanttResponse clampedRes =
        ganttService.getGanttData(
            null, null, null, null, null, null, null, null, null, null, null, 999, 1L);
    assertThat(clampedRes.maxItems()).isEqualTo(500);
    assertThat(clampedRes.items()).hasSize(500);
  }

  @Test
  @SuppressWarnings("unchecked")
  void computesDelayedFlagAndDateRangeWithOngoingActualAndMilestones() {
    // 期日が昨日（未完了）→ 遅延
    Issue delayedIssue =
        issue(1L, null, openStatus, LocalDate.of(2026, 12, 10), FIXED_TODAY.minusDays(1));
    // 期日が当日（未完了）→ 遅延外
    Issue dueTodayIssue = issue(2L, null, openStatus, LocalDate.of(2026, 12, 15), FIXED_TODAY);
    // 期日が昨日（完了）→ 遅延外
    Issue closedPastDue =
        issue(3L, null, closedStatus, LocalDate.of(2026, 12, 1), FIXED_TODAY.minusDays(2));
    // 進行中実績（開始日のみ、完了日なし）
    Issue ongoingActual = issue(4L, null, openStatus, null, null);
    ongoingActual.setActualStartDate(LocalDate.of(2026, 12, 18));

    Version ms = new Version();
    ReflectionTestUtils.setField(ms, "id", 100L);
    ms.setProject(project);
    ms.setName("v1.0");
    ms.setDueDate(LocalDate.of(2027, 1, 10));
    ms.setStatus("OPEN");

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class)))
        .thenReturn(List.of(delayedIssue, dueTodayIssue, closedPastDue, ongoingActual));
    when(versionRepository.findByProjectIdAndDueDateIsNotNullOrderByDueDateAscIdAsc(1L))
        .thenReturn(List.of(ms));

    GanttResponse response =
        ganttService.getGanttData(
            1L, null, null, null, null, null, null, null, null, null, null, 1L);

    assertThat(
            response.items().stream()
                .filter(i -> i.id().equals(1L))
                .findFirst()
                .orElseThrow()
                .delayed())
        .isTrue();
    assertThat(
            response.items().stream()
                .filter(i -> i.id().equals(2L))
                .findFirst()
                .orElseThrow()
                .delayed())
        .isFalse();
    assertThat(
            response.items().stream()
                .filter(i -> i.id().equals(3L))
                .findFirst()
                .orElseThrow()
                .delayed())
        .isFalse();
    assertThat(response.rangeStart()).isEqualTo(LocalDate.of(2026, 12, 1).minusDays(7));
    assertThat(response.rangeEnd()).isEqualTo(LocalDate.of(2027, 1, 10).plusDays(14));
    assertThat(response.milestones()).hasSize(1);
    assertThat(response.milestones().get(0).name()).isEqualTo("v1.0");
  }

  @Test
  @SuppressWarnings("unchecked")
  void fallsBackToOneMonthAroundTodayWhenNoDatesExist() {
    Issue noDate = issue(1L, null, openStatus, null, null);
    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class))).thenReturn(List.of(noDate));
    when(versionRepository.findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc(any()))
        .thenReturn(List.of());

    GanttResponse response =
        ganttService.getGanttData(
            null, null, null, null, null, null, null, null, null, null, null, 1L);

    assertThat(response.rangeStart()).isEqualTo(FIXED_TODAY.minusMonths(1));
    assertThat(response.rangeEnd()).isEqualTo(FIXED_TODAY.plusMonths(1));
  }

  @Test
  void rejectsMissingOrUnauthorizedProjectId() {
    when(projectRepository.findById(999L)).thenReturn(Optional.empty());
    assertThatThrownBy(
            () ->
                ganttService.getGanttData(
                    999L, null, null, null, null, null, null, null, null, null, null, 2L))
        .isInstanceOf(ResourceNotFoundException.class);

    Project privateProject = new Project();
    ReflectionTestUtils.setField(privateProject, "id", 2L);
    privateProject.setPublicProject(false);
    when(projectRepository.findById(2L)).thenReturn(Optional.of(privateProject));
    doThrow(new AccessDeniedException("権限なし"))
        .when(authorizationService)
        .requireProjectView(privateProject, 2L);

    assertThatThrownBy(
            () ->
                ganttService.getGanttData(
                    2L, null, null, null, null, null, null, null, null, null, null, 2L))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @SuppressWarnings("unchecked")
  void processes100HierarchicalIssuesWellWithinPerformanceBudget() {
    List<Issue> issues = new ArrayList<>();
    for (long i = 1; i <= 100; i++) {
      Issue parent = (i > 1 && i % 5 != 1) ? issues.get((int) ((i - 1) / 5) * 5) : null;
      issues.add(
          issue(
              i,
              parent,
              openStatus,
              LocalDate.of(2026, 12, 1).plusDays(i % 20),
              LocalDate.of(2026, 12, 15).plusDays(i % 20)));
    }
    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class))).thenReturn(issues);
    when(versionRepository.findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc(any()))
        .thenReturn(List.of());
    Holiday holiday = new Holiday();
    holiday.setHolidayDate(LocalDate.of(2026, 12, 23));
    holiday.setName("会社休日");
    holiday.setHolidayType("COMPANY");
    when(holidayRepository.findAllByOrderByHolidayDateAscIdAsc()).thenReturn(List.of(holiday));

    long startMs = System.currentTimeMillis();
    GanttResponse response =
        ganttService.getGanttData(
            null, null, true, null, null, null, null, null, null, null, null, 100, 1L);
    long elapsedMs = System.currentTimeMillis() - startMs;

    assertThat(response.items()).hasSize(100);
    assertThat(response.holidays()).hasSize(1);
    assertThat(response.holidays().get(0).name()).isEqualTo("会社休日");
    assertThat(elapsedMs).isLessThan(1000L);
  }

  private Issue issue(
      Long id, Issue parent, IssueStatus status, LocalDate startDate, LocalDate dueDate) {
    Issue issue = new Issue();
    ReflectionTestUtils.setField(issue, "id", id);
    issue.setProject(project);
    issue.setTracker(tracker);
    issue.setStatus(status);
    issue.setPriority(priority);
    issue.setParent(parent);
    issue.setSubject("チケット" + id);
    issue.setStartDate(startDate);
    issue.setDueDate(dueDate);
    issue.setDoneRatio((short) 50);
    return issue;
  }
}
