package org.parfait.prjmgr.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.parfait.prjmgr.backend.dto.ActivityItem;
import org.parfait.prjmgr.backend.dto.ActivityResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectRepository;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.parfait.prjmgr.backend.entity.TimeEntry;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.RepositoryCommitRepository;
import org.parfait.prjmgr.backend.repository.TimeEntryRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link ActivityService} の単体テスト。 */
@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {

  private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
  private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 12, 23);
  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-23T01:00:00Z"), JST);

  @Mock private org.parfait.prjmgr.backend.repository.ProjectRepository projectRepository;
  @Mock private IssueRepository issueRepository;
  @Mock private IssueJournalRepository issueJournalRepository;
  @Mock private TimeEntryRepository timeEntryRepository;
  @Mock private RepositoryCommitRepository repositoryCommitRepository;
  @Mock private AuthorizationService authorizationService;

  private ActivityService activityService;
  private Project publicProject;
  private User user;

  @BeforeEach
  void setUp() {
    activityService =
        new ActivityService(
            projectRepository,
            issueRepository,
            issueJournalRepository,
            timeEntryRepository,
            repositoryCommitRepository,
            authorizationService,
            FIXED_CLOCK);

    publicProject = new Project();
    ReflectionTestUtils.setField(publicProject, "id", 1L);
    publicProject.setName("サンプルPJ");
    publicProject.setPublicProject(true);

    user = new User();
    ReflectionTestUtils.setField(user, "id", 10L);
    user.setDisplayName("山田 太郎");
  }

  @Test
  void mergesFourEventTypesInDescOrderNormalizesRangeAndTruncatesLongSummary() {
    Issue issue = new Issue();
    ReflectionTestUtils.setField(issue, "id", 101L);
    issue.setProject(publicProject);
    issue.setAuthor(user);
    issue.setSubject("機能設計");
    issue.setDescription("あ".repeat(150));
    ReflectionTestUtils.setField(
        issue, "createdAt", OffsetDateTime.parse("2026-12-23T08:00:00+09:00"));

    IssueJournal journal = new IssueJournal();
    ReflectionTestUtils.setField(journal, "id", 201L);
    journal.setIssue(issue);
    journal.setUser(user);
    journal.setNotes("レビュー完了しました");
    ReflectionTestUtils.setField(
        journal, "createdAt", OffsetDateTime.parse("2026-12-23T09:00:00+09:00"));

    TimeEntry te = new TimeEntry();
    ReflectionTestUtils.setField(te, "id", 301L);
    te.setProject(publicProject);
    te.setIssue(issue);
    te.setUser(user);
    te.setActivityName("開発");
    te.setHours(new BigDecimal("2.50"));
    te.setComments("実装作業");
    ReflectionTestUtils.setField(
        te, "createdAt", OffsetDateTime.parse("2026-12-22T18:00:00+09:00"));

    ProjectRepository repo = new ProjectRepository();
    repo.setProject(publicProject);
    RepositoryCommit commit = new RepositoryCommit();
    ReflectionTestUtils.setField(commit, "id", 401L);
    commit.setRepository(repo);
    commit.setCommitSha("abcdef1234567890");
    commit.setMessage("feat: タイムライン追加\n詳細説明");
    commit.setAuthorName("taro-dev");
    commit.setCommittedAt(OffsetDateTime.parse("2026-12-23T09:30:00+09:00"));

    when(authorizationService.isSystemAdmin(10L)).thenReturn(false);
    when(authorizationService.findMemberProjectIds(10L)).thenReturn(List.of());
    when(projectRepository.findAll()).thenReturn(List.of(publicProject));
    when(issueRepository.findRecentCreatedByProjectIds(
            anyCollection(), any(), any(), any(Pageable.class)))
        .thenReturn(List.of(issue));
    when(issueJournalRepository.findRecentByProjectIds(
            anyCollection(), any(), any(), any(Pageable.class)))
        .thenReturn(List.of(journal));
    when(timeEntryRepository.findRecentByProjectIds(
            anyCollection(), any(), any(), any(Pageable.class)))
        .thenReturn(List.of(te));
    when(repositoryCommitRepository.findRecentByProjectIds(
            anyCollection(), any(), any(), any(Pageable.class)))
        .thenReturn(List.of(commit));

    // from > to の逆転指定、types 空リスト -> 自動補正・全 4 種別フォールバック
    ActivityResponse res =
        activityService.getActivities(
            10L, null, List.of(), FIXED_TODAY, FIXED_TODAY.minusDays(5), 100);

    assertThat(res.fromDate()).isEqualTo(FIXED_TODAY.minusDays(5));
    assertThat(res.toDate()).isEqualTo(FIXED_TODAY);
    assertThat(res.selectedTypes()).containsExactlyElementsOf(ActivityService.ALL_TYPES);
    assertThat(res.truncated()).isFalse();
    assertThat(res.items())
        .extracting(ActivityItem::eventType)
        .containsExactly("COMMIT", "ISSUE_UPDATED", "ISSUE_CREATED", "TIME_ENTRY");
    assertThat(res.items().get(0).targetId()).isNull();
    assertThat(res.items().get(2).summary()).hasSize(123).endsWith("...");
  }

  @Test
  void marksTruncatedAndCompletes200EventsWithinBudget() {
    List<Issue> manyIssues = new ArrayList<>();
    for (long i = 1; i <= 101; i++) {
      Issue issue = new Issue();
      ReflectionTestUtils.setField(issue, "id", i);
      issue.setProject(publicProject);
      issue.setAuthor(user);
      issue.setSubject("チケット" + i);
      ReflectionTestUtils.setField(
          issue, "createdAt", OffsetDateTime.parse("2026-12-22T00:00:00+09:00").plusMinutes(i));
      manyIssues.add(issue);
    }
    List<TimeEntry> manyEntries = new ArrayList<>();
    for (long i = 1; i <= 101; i++) {
      TimeEntry te = new TimeEntry();
      ReflectionTestUtils.setField(te, "id", i);
      te.setProject(publicProject);
      te.setUser(user);
      te.setActivityName("開発");
      te.setHours(BigDecimal.ONE);
      ReflectionTestUtils.setField(
          te, "createdAt", OffsetDateTime.parse("2026-12-22T00:00:00+09:00").plusMinutes(i));
      manyEntries.add(te);
    }

    when(authorizationService.isSystemAdmin(10L)).thenReturn(true);
    when(projectRepository.findAll()).thenReturn(List.of(publicProject));
    when(issueRepository.findRecentCreatedByProjectIds(
            anyCollection(), any(), any(), any(Pageable.class)))
        .thenReturn(manyIssues);
    when(issueJournalRepository.findRecentByProjectIds(
            anyCollection(), any(), any(), any(Pageable.class)))
        .thenReturn(List.of());
    when(timeEntryRepository.findRecentByProjectIds(
            anyCollection(), any(), any(), any(Pageable.class)))
        .thenReturn(manyEntries);
    when(repositoryCommitRepository.findRecentByProjectIds(
            anyCollection(), any(), any(), any(Pageable.class)))
        .thenReturn(List.of());

    long startMs = System.currentTimeMillis();
    ActivityResponse res = activityService.getActivities(10L, null, null, null, null, 100);
    long elapsedMs = System.currentTimeMillis() - startMs;

    assertThat(res.truncated()).isTrue();
    assertThat(res.items()).hasSize(100);
    assertThat(elapsedMs).isLessThan(1000L);
  }
}
