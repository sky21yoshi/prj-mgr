package org.parfait.prjmgr.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.parfait.prjmgr.backend.dto.RoadmapResponse;
import org.parfait.prjmgr.backend.dto.RoadmapVersionItem;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.TimeEntryRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link RoadmapService} の単体テスト。 */
@ExtendWith(MockitoExtension.class)
class RoadmapServiceTest {

  private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
  private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 12, 22);
  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-22T03:00:00Z"), JST);

  @Mock private ProjectRepository projectRepository;
  @Mock private VersionRepository versionRepository;
  @Mock private IssueRepository issueRepository;
  @Mock private TimeEntryRepository timeEntryRepository;
  @Mock private AuthorizationService authorizationService;

  private RoadmapService roadmapService;
  private Project project;
  private Tracker featureTracker;
  private IssueStatus openStatus;
  private IssueStatus closedStatus;
  private IssueStatus rejectedStatus;
  private Priority normalPriority;

  @BeforeEach
  void setUp() {
    roadmapService =
        new RoadmapService(
            projectRepository,
            versionRepository,
            issueRepository,
            timeEntryRepository,
            authorizationService,
            FIXED_CLOCK);

    project = new Project();
    ReflectionTestUtils.setField(project, "id", 1L);
    project.setIdentifier("sample-prj");
    project.setName("サンプルPJ");
    project.setPublicProject(true);

    featureTracker = new Tracker();
    ReflectionTestUtils.setField(featureTracker, "id", 1L);
    featureTracker.setName("Feature");

    openStatus = new IssueStatus();
    ReflectionTestUtils.setField(openStatus, "id", 1L);
    openStatus.setName("進行中");
    openStatus.setClosed(false);

    closedStatus = new IssueStatus();
    ReflectionTestUtils.setField(closedStatus, "id", 2L);
    closedStatus.setName("完了");
    closedStatus.setClosed(true);

    rejectedStatus = new IssueStatus();
    ReflectionTestUtils.setField(rejectedStatus, "id", 3L);
    rejectedStatus.setName("却下");
    rejectedStatus.setClosed(true);

    normalPriority = new Priority();
    ReflectionTestUtils.setField(normalPriority, "id", 1L);
    normalPriority.setName("通常");
  }

  @Test
  @SuppressWarnings("unchecked")
  void calculatesProgressExcludingRejectedDetectsOverdueAndOverBudgetAndSortsVersions() {
    Version vOverdue = version(10L, "v1.0", FIXED_TODAY.minusDays(2), "OPEN");
    Version vAllDonePast = version(11L, "v0.9", FIXED_TODAY.minusDays(5), "OPEN");
    Version vNoDueEmpty = version(12L, "vNext", null, "OPEN");
    Version vClosed = version(13L, "v0.1", FIXED_TODAY.minusDays(30), "CLOSED");

    // v1.0: 完了(doneRatio=50でも100%扱い) + 未完了(doneRatio=50) + 却下(集計除外) -> 平均 75%
    Issue i1 = issue(1L, vOverdue, closedStatus, (short) 50, new BigDecimal("8.00"), null);
    Issue i2 =
        issue(
            2L, vOverdue, openStatus, (short) 50, new BigDecimal("4.00"), FIXED_TODAY.minusDays(1));
    Issue iRejected = issue(3L, vOverdue, rejectedStatus, (short) 0, new BigDecimal("10.00"), null);

    // v0.9: 全完了 -> 期日過去でも遅延にならない
    Issue iDone = issue(4L, vAllDonePast, closedStatus, (short) 100, new BigDecimal("2.00"), null);

    // バージョン未設定（未完了のみ対象）
    Issue iUnassignedOpen = issue(5L, null, openStatus, (short) 20, null, FIXED_TODAY.plusDays(3));
    Issue iUnassignedClosed = issue(6L, null, closedStatus, (short) 100, null, null);

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    doNothing().when(authorizationService).requireProjectView(project, 100L);
    when(versionRepository.findByProjectIdOrderByDueDateAscIdAsc(1L))
        .thenReturn(List.of(vNoDueEmpty, vOverdue, vAllDonePast, vClosed));
    when(issueRepository.findAll(any(Specification.class)))
        .thenReturn(List.of(i1, i2, iRejected, iDone, iUnassignedOpen, iUnassignedClosed));
    when(timeEntryRepository.sumHoursByIssueIdIn(anyCollection()))
        .thenReturn(
            List.of(
                new Object[] {1L, new BigDecimal("9.00")},
                new Object[] {2L, new BigDecimal("5.50")},
                new Object[] {3L, new BigDecimal("99.00")}));

    RoadmapResponse res = roadmapService.getRoadmap(1L, 100L, false, null);

    // CLOSED バージョンは既定除外、並び順は v0.9(5日前) -> v1.0(2日前) -> vNext(期日なし)
    assertThat(res.versions())
        .extracting(RoadmapVersionItem::name)
        .containsExactly("v0.9", "v1.0", "vNext");

    RoadmapVersionItem itemV09 = res.versions().get(0);
    assertThat(itemV09.progressRate()).isEqualTo(100);
    assertThat(itemV09.overdue()).isFalse();

    RoadmapVersionItem itemV10 = res.versions().get(1);
    assertThat(itemV10.totalIssueCount()).isEqualTo(2);
    assertThat(itemV10.closedIssueCount()).isEqualTo(1);
    assertThat(itemV10.openIssueCount()).isEqualTo(1);
    assertThat(itemV10.rejectedIssueCount()).isEqualTo(1);
    assertThat(itemV10.progressRate()).isEqualTo(75);
    assertThat(itemV10.overdue()).isTrue();
    // 却下(10h/99h)を除外: 予定 8+4=12.00, 実績 9+5.5=14.50 -> 工数超過
    assertThat(itemV10.estimatedHoursTotal()).isEqualByComparingTo("12.00");
    assertThat(itemV10.spentHoursTotal()).isEqualByComparingTo("14.50");
    assertThat(itemV10.overBudget()).isTrue();
    assertThat(itemV10.issues()).hasSize(3);

    RoadmapVersionItem itemVNext = res.versions().get(2);
    assertThat(itemVNext.totalIssueCount()).isZero();
    assertThat(itemVNext.progressRate()).isZero();
    assertThat(itemVNext.overdue()).isFalse();

    // 未設定未完了チケットは 1 件（完了済みは除外）
    assertThat(res.unassignedOpenCount()).isEqualTo(1);
    assertThat(res.unassignedOpenIssues()).hasSize(1);
    assertThat(res.unassignedOpenIssues().get(0).id()).isEqualTo(5L);
  }

  @Test
  @SuppressWarnings("unchecked")
  void handles10VersionsAnd100IssuesWithinPerformanceBudgetAndCapsUnassignedAt10() {
    List<Version> versions = new ArrayList<>();
    for (long v = 1; v <= 10; v++) {
      versions.add(version(v, "v1." + v, FIXED_TODAY.plusDays(v * 5), "OPEN"));
    }
    List<Issue> issues = new ArrayList<>();
    for (long i = 1; i <= 100; i++) {
      Version target = i <= 75 ? versions.get((int) (i % 10)) : null;
      issues.add(
          issue(
              i, target, i % 2 == 0 ? closedStatus : openStatus, (short) 40, BigDecimal.ONE, null));
    }

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    doNothing().when(authorizationService).requireProjectView(project, 100L);
    when(versionRepository.findByProjectIdOrderByDueDateAscIdAsc(1L)).thenReturn(versions);
    when(issueRepository.findAll(any(Specification.class))).thenReturn(issues);
    when(timeEntryRepository.sumHoursByIssueIdIn(anyCollection())).thenReturn(List.of());

    long startMs = System.currentTimeMillis();
    RoadmapResponse res = roadmapService.getRoadmap(1L, 100L, true, null);
    long elapsedMs = System.currentTimeMillis() - startMs;

    assertThat(res.versions()).hasSize(10);
    // 76..100 のうち奇数 12 件が未設定未完了、一覧は最大 10 件に制限されること
    assertThat(res.unassignedOpenCount()).isEqualTo(12);
    assertThat(res.unassignedOpenIssues()).hasSize(10);
    assertThat(elapsedMs).isLessThan(1000L);
  }

  private Version version(Long id, String name, LocalDate dueDate, String status) {
    Version v = new Version();
    ReflectionTestUtils.setField(v, "id", id);
    v.setProject(project);
    v.setName(name);
    v.setDueDate(dueDate);
    v.setStatus(status);
    return v;
  }

  private Issue issue(
      Long id,
      Version version,
      IssueStatus status,
      short doneRatio,
      BigDecimal estimatedHours,
      LocalDate dueDate) {
    Issue i = new Issue();
    ReflectionTestUtils.setField(i, "id", id);
    i.setProject(project);
    i.setTracker(featureTracker);
    i.setStatus(status);
    i.setPriority(normalPriority);
    i.setVersion(version);
    i.setSubject("チケット" + id);
    i.setDoneRatio(doneRatio);
    i.setEstimatedHours(estimatedHours);
    i.setDueDate(dueDate);
    ReflectionTestUtils.setField(
        i, "updatedAt", OffsetDateTime.parse("2026-12-21T10:00:00+09:00").plusMinutes(id));
    return i;
  }
}
