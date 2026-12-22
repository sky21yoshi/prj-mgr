package org.parfait.prjmgr.backend.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.parfait.prjmgr.backend.dto.MyPageIssueItem;
import org.parfait.prjmgr.backend.dto.MyPageResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueWatcherRepository;
import org.parfait.prjmgr.backend.repository.UserGroupMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** マイページ（ダッシュボード）用の担当・期限間近・ウォッチ中チケット集約サービス。 */
@Service
public class MyPageService {

  /** 期限間近と判定する日数しきい値（JST 当日から 7 日以内）。 */
  public static final int DUE_SOON_DAYS = 7;

  /** 各セクション（担当・期限間近・ウォッチ中）の最大表示件数。 */
  public static final int SECTION_LIMIT = 10;

  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");

  /** 担当チケットの並び順（期日昇順・null 末尾 → 更新日時降順 → ID 降順）。 */
  private static final Comparator<Issue> ASSIGNED_COMPARATOR =
      Comparator.comparing(Issue::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Issue::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
          .thenComparing(Issue::getId, Comparator.reverseOrder());

  /** 期限超過・期限間近チケットの並び順（期日昇順 → 優先度表示順降順 → 更新日時降順 → ID 降順）。 */
  private static final Comparator<Issue> DUE_COMPARATOR =
      Comparator.comparing(Issue::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(
              i -> i.getPriority() != null ? i.getPriority().getDisplayOrder() : 0,
              Comparator.reverseOrder())
          .thenComparing(Issue::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
          .thenComparing(Issue::getId, Comparator.reverseOrder());

  /** ウォッチ中チケットの並び順（更新日時降順 → ID 降順）。 */
  private static final Comparator<Issue> WATCHED_COMPARATOR =
      Comparator.comparing(Issue::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
          .thenComparing(Issue::getId, Comparator.reverseOrder());

  private final IssueRepository issueRepository;
  private final IssueWatcherRepository issueWatcherRepository;
  private final UserGroupMemberRepository userGroupMemberRepository;
  private final AuthorizationService authorizationService;
  private final Clock clock;

  /**
   * 本番 DI 用コンストラクタ（JST システムクロックを使用）。
   *
   * @param issueRepository チケットリポジトリ
   * @param issueWatcherRepository ウォッチャーリポジトリ
   * @param userGroupMemberRepository グループメンバーリポジトリ
   * @param authorizationService 認可サービス
   */
  @Autowired
  public MyPageService(
      IssueRepository issueRepository,
      IssueWatcherRepository issueWatcherRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      AuthorizationService authorizationService) {
    this(
        issueRepository,
        issueWatcherRepository,
        userGroupMemberRepository,
        authorizationService,
        Clock.system(JST_ZONE));
  }

  /**
   * テスト用に任意 {@link Clock} を注入可能なコンストラクタ。
   *
   * @param issueRepository チケットリポジトリ
   * @param issueWatcherRepository ウォッチャーリポジトリ
   * @param userGroupMemberRepository グループメンバーリポジトリ
   * @param authorizationService 認可サービス
   * @param clock 基準日算出用クロック
   */
  public MyPageService(
      IssueRepository issueRepository,
      IssueWatcherRepository issueWatcherRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      AuthorizationService authorizationService,
      Clock clock) {
    this.issueRepository = issueRepository;
    this.issueWatcherRepository = issueWatcherRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.authorizationService = authorizationService;
    this.clock = clock;
  }

  /**
   * 指定ユーザーのマイページ集約データ（サマリー件数および各ウィジェット一覧）を取得します。
   *
   * @param userId ログインユーザー ID
   * @return マイページ集約レスポンス
   */
  @Transactional(readOnly = true)
  public MyPageResponse getMyPage(Long userId) {
    LocalDate today = LocalDate.now(clock.withZone(JST_ZONE));
    LocalDate dueSoonLimitDate = today.plusDays(DUE_SOON_DAYS);

    // 1. 閲覧権限（非公開プロジェクト除外）＋未クローズの共通ベース Specification
    Specification<Issue> baseOpenSpec = buildAccessibleOpenSpec(userId);

    // 2. 所属グループ ID とウォッチ中チケット ID を取得
    Set<Long> memberGroupIds =
        userGroupMemberRepository.findByIdUserId(userId).stream()
            .map(m -> m.getId().getGroupId())
            .collect(Collectors.toSet());
    Set<Long> watchedIssueIds =
        issueWatcherRepository.findByIdUserId(userId).stream()
            .map(w -> w.getId().getIssueId())
            .collect(Collectors.toSet());

    // 3. 担当チケット（個人担当 OR 所属グループ担当）
    Specification<Issue> assignedSpec =
        baseOpenSpec.and(
            (root, query, cb) ->
                memberGroupIds.isEmpty()
                    ? cb.equal(root.get("assignee").get("id"), userId)
                    : cb.or(
                        cb.equal(root.get("assignee").get("id"), userId),
                        root.get("assigneeGroup").get("id").in(memberGroupIds)));
    List<Issue> assignedAll = new ArrayList<>(issueRepository.findAll(assignedSpec));
    assignedAll.sort(ASSIGNED_COMPARATOR);

    // 4. ウォッチ中チケット（閲覧権限チェック済みの未クローズのみ）
    List<Issue> watchedAll;
    if (watchedIssueIds.isEmpty()) {
      watchedAll = List.of();
    } else {
      Specification<Issue> watchedSpec =
          baseOpenSpec.and((root, query, cb) -> root.get("id").in(watchedIssueIds));
      watchedAll = new ArrayList<>(issueRepository.findAll(watchedSpec));
      watchedAll.sort(WATCHED_COMPARATOR);
    }

    // 5. 期限超過・期限間近チケット（担当 ∪ ウォッチ中、チケット ID で重複排除）
    Map<Long, Issue> involvedById = new LinkedHashMap<>();
    for (Issue issue : assignedAll) {
      involvedById.put(issue.getId(), issue);
    }
    for (Issue issue : watchedAll) {
      involvedById.putIfAbsent(issue.getId(), issue);
    }

    List<Issue> dueAll = new ArrayList<>();
    int overdueTotal = 0;
    int dueSoonTotal = 0;
    for (Issue issue : involvedById.values()) {
      LocalDate dueDate = issue.getDueDate();
      if (dueDate == null || dueDate.isAfter(dueSoonLimitDate)) {
        continue;
      }
      dueAll.add(issue);
      if (dueDate.isBefore(today)) {
        overdueTotal++;
      } else {
        dueSoonTotal++;
      }
    }
    dueAll.sort(DUE_COMPARATOR);

    return new MyPageResponse(
        today,
        DUE_SOON_DAYS,
        SECTION_LIMIT,
        assignedAll.size(),
        overdueTotal,
        dueSoonTotal,
        watchedAll.size(),
        toLimitedItems(assignedAll, today),
        toLimitedItems(dueAll, today),
        toLimitedItems(watchedAll, today));
  }

  private Specification<Issue> buildAccessibleOpenSpec(Long userId) {
    Specification<Issue> spec = (root, query, cb) -> cb.isFalse(root.get("status").get("closed"));
    if (!authorizationService.isSystemAdmin(userId)) {
      List<Long> memberProjectIds = authorizationService.findMemberProjectIds(userId);
      spec =
          spec.and(
              (root, query, cb) ->
                  memberProjectIds.isEmpty()
                      ? cb.isTrue(root.get("project").get("publicProject"))
                      : cb.or(
                          cb.isTrue(root.get("project").get("publicProject")),
                          root.get("project").get("id").in(memberProjectIds)));
    }
    return spec;
  }

  private List<MyPageIssueItem> toLimitedItems(List<Issue> issues, LocalDate today) {
    int limit = Math.min(issues.size(), SECTION_LIMIT);
    List<MyPageIssueItem> result = new ArrayList<>(limit);
    for (int i = 0; i < limit; i++) {
      result.add(MyPageIssueItem.from(issues.get(i), today, DUE_SOON_DAYS));
    }
    return result;
  }
}
