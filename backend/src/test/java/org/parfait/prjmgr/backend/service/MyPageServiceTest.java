package org.parfait.prjmgr.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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
import org.parfait.prjmgr.backend.dto.MyPageIssueItem;
import org.parfait.prjmgr.backend.dto.MyPageResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.IssueWatcher;
import org.parfait.prjmgr.backend.entity.IssueWatcherId;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.entity.UserGroupMember;
import org.parfait.prjmgr.backend.entity.UserGroupMemberId;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueWatcherRepository;
import org.parfait.prjmgr.backend.repository.UserGroupMemberRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link MyPageService} の単体テスト。 */
@ExtendWith(MockitoExtension.class)
class MyPageServiceTest {

  private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
  private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 12, 22);
  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-22T03:00:00Z"), JST);

  @Mock private IssueRepository issueRepository;
  @Mock private IssueWatcherRepository issueWatcherRepository;
  @Mock private UserGroupMemberRepository userGroupMemberRepository;
  @Mock private AuthorizationService authorizationService;

  private MyPageService myPageService;
  private Project project;
  private Tracker tracker;
  private IssueStatus openStatus;
  private Priority normalPriority;
  private Priority highPriority;
  private User user;
  private UserGroup group;

  @BeforeEach
  void setUp() {
    myPageService =
        new MyPageService(
            issueRepository,
            issueWatcherRepository,
            userGroupMemberRepository,
            authorizationService,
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

    normalPriority = new Priority();
    ReflectionTestUtils.setField(normalPriority, "id", 1L);
    normalPriority.setName("通常");
    normalPriority.setDisplayOrder(2);

    highPriority = new Priority();
    ReflectionTestUtils.setField(highPriority, "id", 2L);
    highPriority.setName("高");
    highPriority.setDisplayOrder(3);

    user = new User();
    ReflectionTestUtils.setField(user, "id", 10L);
    user.setDisplayName("山田 太郎");

    group = new UserGroup();
    ReflectionTestUtils.setField(group, "id", 20L);
    group.setName("開発チーム");
  }

  @Test
  @SuppressWarnings("unchecked")
  void aggregatesAssignedWatchedDueIssuesWithoutDuplicatesAndAppliesJstBoundaries() {
    // 期限超過（昨日、担当＆ウォッチ重複対象）
    Issue overdue = issue(1L, user, null, highPriority, FIXED_TODAY.minusDays(1), 10);
    // 本日期日（グループ担当）
    Issue dueToday = issue(2L, null, group, normalPriority, FIXED_TODAY, 20);
    // 7日後（期限間近の境界：対象）
    Issue dueDay7 = issue(3L, user, null, normalPriority, FIXED_TODAY.plusDays(7), 30);
    // 8日後（期限間近の対象外）
    Issue dueDay8 = issue(4L, user, null, normalPriority, FIXED_TODAY.plusDays(8), 40);
    // 期日未設定（担当一覧の末尾）
    Issue noDue = issue(5L, user, null, normalPriority, null, 50);
    // ウォッチのみ（3日後）
    Issue watchedOnly = issue(6L, null, null, highPriority, FIXED_TODAY.plusDays(3), 60);

    UserGroupMember gm = new UserGroupMember();
    ReflectionTestUtils.setField(gm, "id", new UserGroupMemberId(20L, 10L));
    IssueWatcher w1 = new IssueWatcher();
    ReflectionTestUtils.setField(w1, "id", new IssueWatcherId(1L, 10L));
    IssueWatcher w6 = new IssueWatcher();
    ReflectionTestUtils.setField(w6, "id", new IssueWatcherId(6L, 10L));

    when(authorizationService.isSystemAdmin(10L)).thenReturn(false);
    when(authorizationService.findMemberProjectIds(10L)).thenReturn(List.of(1L));
    when(userGroupMemberRepository.findByIdUserId(10L)).thenReturn(List.of(gm));
    when(issueWatcherRepository.findByIdUserId(10L)).thenReturn(List.of(w1, w6));
    when(issueRepository.findAll(any(Specification.class)))
        .thenReturn(List.of(noDue, dueDay8, dueDay7, dueToday, overdue))
        .thenReturn(List.of(overdue, watchedOnly));

    MyPageResponse res = myPageService.getMyPage(10L);

    assertThat(res.today()).isEqualTo(FIXED_TODAY);
    assertThat(res.dueSoonDays()).isEqualTo(7);
    assertThat(res.sectionLimit()).isEqualTo(10);
    assertThat(res.assignedTotalCount()).isEqualTo(5);
    assertThat(res.watchedTotalCount()).isEqualTo(2);
    // 1L は担当とウォッチの両方に含まれるが重複排除されて 1 件カウント
    assertThat(res.overdueTotalCount()).isEqualTo(1);
    // 2L(当日) + 6L(3日後) + 3L(7日後) = 3 件（4L の 8日後は対象外）
    assertThat(res.dueSoonTotalCount()).isEqualTo(3);

    // 担当チケット：期日昇順、null 末尾
    assertThat(res.assignedIssues())
        .extracting(MyPageIssueItem::id)
        .containsExactly(1L, 2L, 3L, 4L, 5L);
    assertThat(res.assignedIssues().get(1).assigneeGroupName()).isEqualTo("開発チーム");

    // 期限超過・期限間近：期日昇順・重複なし・緊急度ラベル確認
    assertThat(res.dueIssues()).extracting(MyPageIssueItem::id).containsExactly(1L, 2L, 6L, 3L);
    assertThat(res.dueIssues().get(0).dueStatus()).isEqualTo("OVERDUE");
    assertThat(res.dueIssues().get(0).daysRemaining()).isEqualTo(-1L);
    assertThat(res.dueIssues().get(1).dueStatus()).isEqualTo("DUE_TODAY");
    assertThat(res.dueIssues().get(1).daysRemaining()).isEqualTo(0L);
    assertThat(res.dueIssues().get(2).dueStatus()).isEqualTo("DUE_SOON");
    assertThat(res.dueIssues().get(2).daysRemaining()).isEqualTo(3L);

    // ウォッチ中：更新日時降順
    assertThat(res.watchedIssues()).extracting(MyPageIssueItem::id).containsExactly(6L, 1L);
  }

  @Test
  @SuppressWarnings("unchecked")
  void capsEachSectionAt10AndCompletes100IssuesWithinBudget() {
    List<Issue> many = new ArrayList<>();
    for (long i = 1; i <= 100; i++) {
      many.add(issue(i, user, null, normalPriority, FIXED_TODAY.plusDays(i % 7), (int) i));
    }

    when(authorizationService.isSystemAdmin(10L)).thenReturn(true);
    when(userGroupMemberRepository.findByIdUserId(10L)).thenReturn(List.of());
    when(issueWatcherRepository.findByIdUserId(10L)).thenReturn(List.of());
    when(issueRepository.findAll(any(Specification.class))).thenReturn(many);

    long startMs = System.currentTimeMillis();
    MyPageResponse res = myPageService.getMyPage(10L);
    long elapsedMs = System.currentTimeMillis() - startMs;

    assertThat(res.assignedTotalCount()).isEqualTo(100);
    assertThat(res.assignedIssues()).hasSize(10);
    assertThat(res.dueIssues()).hasSize(10);
    assertThat(elapsedMs).isLessThan(1000L);
  }

  private Issue issue(
      Long id,
      User assignee,
      UserGroup assigneeGroup,
      Priority priority,
      LocalDate dueDate,
      int minutesOffset) {
    Issue issue = new Issue();
    ReflectionTestUtils.setField(issue, "id", id);
    issue.setProject(project);
    issue.setTracker(tracker);
    issue.setStatus(openStatus);
    issue.setPriority(priority);
    issue.setSubject("チケット" + id);
    issue.setAssignee(assignee);
    issue.setAssigneeGroup(assigneeGroup);
    issue.setDueDate(dueDate);
    issue.setDoneRatio((short) 40);
    ReflectionTestUtils.setField(
        issue,
        "updatedAt",
        OffsetDateTime.parse("2026-12-21T10:00:00+09:00").plusMinutes(minutesOffset));
    return issue;
  }
}
