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
import org.parfait.prjmgr.backend.dto.CalendarResponse;
import org.parfait.prjmgr.backend.entity.Holiday;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.HolidayRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link CalendarService} の単体テスト。 */
@ExtendWith(MockitoExtension.class)
class CalendarServiceTest {

  private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
  // 2026-12-23 (水) 12:00 JST
  private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 12, 23);
  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-23T03:00:00Z"), JST);

  @Mock private IssueRepository issueRepository;
  @Mock private ProjectRepository projectRepository;
  @Mock private VersionRepository versionRepository;
  @Mock private HolidayRepository holidayRepository;
  @Mock private AuthorizationService authorizationService;
  @Mock private IssueService issueService;

  private CalendarService calendarService;
  private Project publicProject;
  private Project privateProject;
  private Tracker tracker;
  private IssueStatus openStatus;
  private IssueStatus closedStatus;
  private Priority priority;

  @BeforeEach
  void setUp() {
    calendarService =
        new CalendarService(
            issueRepository,
            projectRepository,
            versionRepository,
            holidayRepository,
            authorizationService,
            issueService,
            FIXED_CLOCK);

    publicProject = new Project();
    ReflectionTestUtils.setField(publicProject, "id", 1L);
    publicProject.setName("公開PJ");
    publicProject.setPublicProject(true);

    privateProject = new Project();
    ReflectionTestUtils.setField(privateProject, "id", 2L);
    privateProject.setName("非公開PJ");
    privateProject.setPublicProject(false);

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
  void buildsMonthGridAndOverdueFlagsAndHolidaysAndMilestones() {
    Issue overdueIssue =
        buildIssue(
            10L, "期限超過チケット", openStatus, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 20));
    UserGroup group = new UserGroup();
    ReflectionTestUtils.setField(group, "id", 3L);
    group.setName("開発チーム");
    overdueIssue.setAssigneeGroup(group);

    Issue closedPastIssue =
        buildIssue(
            11L, "完了済みチケット", closedStatus, LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 15));

    Version inRange = buildVersion(100L, publicProject, "v1.0", LocalDate.of(2026, 12, 25));
    Version outOfRange = buildVersion(101L, publicProject, "v2.0", LocalDate.of(2027, 2, 1));

    Holiday holiday = new Holiday();
    ReflectionTestUtils.setField(holiday, "id", 1L);
    holiday.setHolidayDate(LocalDate.of(2026, 12, 23));
    holiday.setName("創立記念日");
    holiday.setHolidayType("COMPANY");

    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class)))
        .thenReturn(List.of(overdueIssue, closedPastIssue));
    when(authorizationService.isSystemAdmin(10L)).thenReturn(false);
    when(authorizationService.findMemberProjectIds(10L)).thenReturn(List.of());
    when(projectRepository.findAll()).thenReturn(List.of(publicProject, privateProject));
    when(versionRepository.findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc(List.of(1L)))
        .thenReturn(List.of(inRange, outOfRange));
    when(holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAscIdAsc(
            LocalDate.of(2026, 11, 29), LocalDate.of(2027, 1, 2)))
        .thenReturn(List.of(holiday));

    CalendarResponse response =
        calendarService.getCalendarData(
            "month", 2026, 12, null, null, null, null, null, null, null, null, null, null, null,
            null, 10L);

    assertThat(response.view()).isEqualTo("month");
    assertThat(response.today()).isEqualTo(FIXED_TODAY);
    assertThat(response.periodStart()).isEqualTo(LocalDate.of(2026, 12, 1));
    assertThat(response.periodEnd()).isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(response.gridStart()).isEqualTo(LocalDate.of(2026, 11, 29));
    assertThat(response.gridEnd()).isEqualTo(LocalDate.of(2027, 1, 2));
    assertThat(response.totalCount()).isEqualTo(2);
    assertThat(response.truncated()).isFalse();

    // 期日昇順でソートされ、未クローズ過去期日のみ overdue=true
    assertThat(response.items()).hasSize(2);
    assertThat(response.items().get(0).id()).isEqualTo(11L);
    assertThat(response.items().get(0).overdue()).isFalse();
    assertThat(response.items().get(1).id()).isEqualTo(10L);
    assertThat(response.items().get(1).overdue()).isTrue();
    assertThat(response.items().get(1).assigneeName()).isEqualTo("開発チーム（グループ）");

    // 範囲内の閲覧可能プロジェクトのマイルストーンのみ返却（非公開PJは対象外）
    assertThat(response.milestones()).hasSize(1);
    assertThat(response.milestones().get(0).name()).isEqualTo("v1.0");
    assertThat(response.holidays()).hasSize(1);
    assertThat(response.holidays().get(0).name()).isEqualTo("創立記念日");
  }

  @Test
  @SuppressWarnings("unchecked")
  void buildsSundayStartWeekRangeAndFallbacksOnInvalidYearMonth() {
    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class))).thenReturn(List.of());
    when(authorizationService.isSystemAdmin(1L)).thenReturn(true);
    when(projectRepository.findAll()).thenReturn(List.of());
    when(holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAscIdAsc(any(), any()))
        .thenReturn(List.of());

    // 週表示（2026-12-23 水曜 -> 日曜 12/20 〜 土曜 12/26）
    CalendarResponse weekRes =
        calendarService.getCalendarData(
            "week",
            null,
            null,
            LocalDate.of(2026, 12, 23),
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            1L);
    assertThat(weekRes.view()).isEqualTo("week");
    assertThat(weekRes.gridStart()).isEqualTo(LocalDate.of(2026, 12, 20));
    assertThat(weekRes.gridEnd()).isEqualTo(LocalDate.of(2026, 12, 26));
    assertThat(weekRes.baseDate()).isEqualTo(LocalDate.of(2026, 12, 20));

    // 不正な年月・未知の view は JST 当月・month に安全フォールバック
    CalendarResponse fallbackRes =
        calendarService.getCalendarData(
            "invalid", 9999, 13, null, null, null, null, null, null, null, null, null, null, null,
            null, 1L);
    assertThat(fallbackRes.view()).isEqualTo("month");
    assertThat(fallbackRes.year()).isEqualTo(2026);
    assertThat(fallbackRes.month()).isEqualTo(12);
  }

  @Test
  @SuppressWarnings("unchecked")
  void truncatesItemsWhenExceedingLimit() {
    List<Issue> many = new ArrayList<>();
    for (long i = 1; i <= 5; i++) {
      many.add(
          buildIssue(
              i, "チケット" + i, openStatus, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2)));
    }
    when(issueService.buildSearchSpecification(
            any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn((root, query, cb) -> cb.conjunction());
    when(issueRepository.findAll(any(Specification.class))).thenReturn(many);
    when(authorizationService.isSystemAdmin(1L)).thenReturn(true);
    when(projectRepository.findAll()).thenReturn(List.of());
    when(holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAscIdAsc(any(), any()))
        .thenReturn(List.of());

    CalendarResponse response =
        calendarService.getCalendarData(
            "month", 2026, 12, null, null, null, null, null, null, null, null, null, null, null, 3,
            1L);

    assertThat(response.totalCount()).isEqualTo(5);
    assertThat(response.limit()).isEqualTo(3);
    assertThat(response.truncated()).isTrue();
    assertThat(response.items()).hasSize(3);
  }

  @Test
  void rejectsMissingOrUnauthorizedProject() {
    when(projectRepository.findById(999L)).thenReturn(Optional.empty());
    assertThatThrownBy(
            () ->
                calendarService.getCalendarData(
                    "month", 2026, 12, null, 999L, null, null, null, null, null, null, null, null,
                    null, null, 1L))
        .isInstanceOf(ResourceNotFoundException.class);

    when(projectRepository.findById(2L)).thenReturn(Optional.of(privateProject));
    doThrow(new AccessDeniedException("権限なし"))
        .when(authorizationService)
        .requireProjectView(privateProject, 99L);
    assertThatThrownBy(
            () ->
                calendarService.getCalendarData(
                    "month", 2026, 12, null, 2L, null, null, null, null, null, null, null, null,
                    null, null, 99L))
        .isInstanceOf(AccessDeniedException.class);
  }

  private Issue buildIssue(
      Long id, String subject, IssueStatus status, LocalDate startDate, LocalDate dueDate) {
    Issue issue = new Issue();
    ReflectionTestUtils.setField(issue, "id", id);
    issue.setProject(publicProject);
    issue.setTracker(tracker);
    issue.setStatus(status);
    issue.setPriority(priority);
    issue.setSubject(subject);
    issue.setStartDate(startDate);
    issue.setDueDate(dueDate);
    return issue;
  }

  private Version buildVersion(Long id, Project project, String name, LocalDate dueDate) {
    Version version = new Version();
    ReflectionTestUtils.setField(version, "id", id);
    version.setProject(project);
    version.setName(name);
    version.setDueDate(dueDate);
    version.setStatus("OPEN");
    return version;
  }
}
