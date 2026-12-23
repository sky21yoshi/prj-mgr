package org.parfait.prjmgr.backend.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.CalendarHolidayItem;
import org.parfait.prjmgr.backend.dto.CalendarIssueItem;
import org.parfait.prjmgr.backend.dto.CalendarMilestoneItem;
import org.parfait.prjmgr.backend.dto.CalendarResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.HolidayRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** カレンダー画面描画用のチケット予定・マイルストーン・祝日集約データを提供するサービス。 */
@Service
public class CalendarService {

  /** 1 期間のカレンダー描画で返却するチケット件数の最大上限。 */
  public static final int MAX_ITEMS = 500;

  /** limit 未指定または不正値時に適用する既定の表示件数上限。 */
  public static final int DEFAULT_LIMIT = 500;

  /** 許容する最小年。 */
  private static final int MIN_YEAR = 1900;

  /** 許容する最大年。 */
  private static final int MAX_YEAR = 2100;

  /** 当日判定・遅延判定・期間基準のタイムゾーン（日本標準時）。 */
  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");

  /** チケット返却時の決定的なソート順（期日昇順・null 末尾 → 開始予定日昇順・null 末尾 → ID 昇順）。 */
  private static final Comparator<Issue> CALENDAR_ISSUE_COMPARATOR =
      Comparator.comparing(Issue::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Issue::getStartDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Issue::getId);

  private final IssueRepository issueRepository;
  private final ProjectRepository projectRepository;
  private final VersionRepository versionRepository;
  private final HolidayRepository holidayRepository;
  private final AuthorizationService authorizationService;
  private final IssueService issueService;
  private final Clock clock;

  /**
   * 本番 DI 用コンストラクタ（JST システムクロックを使用）。
   *
   * @param issueRepository チケットリポジトリ
   * @param projectRepository プロジェクトリポジトリ
   * @param versionRepository バージョンリポジトリ
   * @param holidayRepository 祝日・休日リポジトリ
   * @param authorizationService 認可サービス
   * @param issueService チケット検索条件組み立て再利用元サービス
   */
  @Autowired
  public CalendarService(
      IssueRepository issueRepository,
      ProjectRepository projectRepository,
      VersionRepository versionRepository,
      HolidayRepository holidayRepository,
      AuthorizationService authorizationService,
      IssueService issueService) {
    this(
        issueRepository,
        projectRepository,
        versionRepository,
        holidayRepository,
        authorizationService,
        issueService,
        Clock.system(JST_ZONE));
  }

  /**
   * テスト用に任意 {@link Clock} を注入可能なコンストラクタ。
   *
   * @param issueRepository チケットリポジトリ
   * @param projectRepository プロジェクトリポジトリ
   * @param versionRepository バージョンリポジトリ
   * @param holidayRepository 祝日・休日リポジトリ
   * @param authorizationService 認可サービス
   * @param issueService チケット検索条件組み立て再利用元サービス
   * @param clock 基準日算出用クロック
   */
  public CalendarService(
      IssueRepository issueRepository,
      ProjectRepository projectRepository,
      VersionRepository versionRepository,
      HolidayRepository holidayRepository,
      AuthorizationService authorizationService,
      IssueService issueService,
      Clock clock) {
    this.issueRepository = issueRepository;
    this.projectRepository = projectRepository;
    this.versionRepository = versionRepository;
    this.holidayRepository = holidayRepository;
    this.authorizationService = authorizationService;
    this.issueService = issueService;
    this.clock = clock;
  }

  /**
   * 指定された表示モード・期間・検索条件に基づきカレンダー描画データ一式を取得します。
   *
   * @param view 表示モード（"month" または "week"、未指定・不正時は "month"）
   * @param year 表示年（任意、1900〜2100）
   * @param month 表示月（任意、1〜12）
   * @param date 基準日（任意、主に週表示で使用）
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param openOnly 未クローズのみ抽出する場合は true（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassigned 個人・グループとも未割り当てのみ抽出する場合は true（任意）
   * @param versionId 対象バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param limit 表示上限件数（任意、1〜500、未指定時は 500）
   * @param userId 実行ユーザー ID
   * @return カレンダー描画データレスポンス
   */
  @Transactional(readOnly = true)
  public CalendarResponse getCalendarData(
      String view,
      Integer year,
      Integer month,
      LocalDate date,
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassigned,
      Long versionId,
      String keyword,
      Integer limit,
      Long userId) {
    // プロジェクトが明示指定された場合は存在確認および閲覧権限検証を厳密に行う
    if (projectId != null) {
      Project project =
          projectRepository
              .findById(projectId)
              .orElseThrow(() -> new ResourceNotFoundException("プロジェクトが見つかりません: " + projectId));
      authorizationService.requireProjectView(project, userId);
    }

    LocalDate today = LocalDate.now(clock.withZone(JST_ZONE));
    String normalizedView = "week".equalsIgnoreCase(view) ? "week" : "month";
    CalendarPeriod period = resolvePeriod(normalizedView, year, month, date, today);
    int effectiveLimit = normalizeLimit(limit);

    // 既存チケット検索条件に、グリッド範囲内へ開始予定日または期日が含まれる条件を合成する
    Specification<Issue> baseSpec =
        issueService.buildSearchSpecification(
            projectId,
            statusId,
            openOnly,
            trackerId,
            priorityId,
            assigneeId,
            assigneeGroupId,
            null,
            unassigned,
            versionId,
            keyword,
            userId);
    Specification<Issue> dateRangeSpec =
        (root, query, cb) ->
            cb.or(
                cb.between(root.get("startDate"), period.gridStart(), period.gridEnd()),
                cb.between(root.get("dueDate"), period.gridStart(), period.gridEnd()));

    List<Issue> matchedIssues =
        new ArrayList<>(issueRepository.findAll(baseSpec.and(dateRangeSpec)));
    matchedIssues.sort(CALENDAR_ISSUE_COMPARATOR);

    int totalCount = matchedIssues.size();
    boolean truncated = totalCount > effectiveLimit;
    List<Issue> visibleIssues =
        truncated ? matchedIssues.subList(0, effectiveLimit) : matchedIssues;
    List<CalendarIssueItem> items =
        visibleIssues.stream().map(issue -> CalendarIssueItem.from(issue, today)).toList();

    List<CalendarMilestoneItem> milestones =
        findMilestones(projectId, versionId, period.gridStart(), period.gridEnd(), userId);
    List<CalendarHolidayItem> holidays =
        holidayRepository
            .findByHolidayDateBetweenOrderByHolidayDateAscIdAsc(
                period.gridStart(), period.gridEnd())
            .stream()
            .map(CalendarHolidayItem::from)
            .toList();

    return new CalendarResponse(
        normalizedView,
        today,
        period.baseDate(),
        period.baseDate().getYear(),
        period.baseDate().getMonthValue(),
        period.periodStart(),
        period.periodEnd(),
        period.gridStart(),
        period.gridEnd(),
        totalCount,
        effectiveLimit,
        truncated,
        items,
        milestones,
        holidays);
  }

  /**
   * 表示モードと基準パラメータから日曜日始まりの対象期間およびグリッド範囲を算出します。
   *
   * @param view 正規化済み表示モード（"month" / "week"）
   * @param year 指定年（任意）
   * @param month 指定月（任意）
   * @param date 指定基準日（任意）
   * @param today 基準当日（JST）
   * @return 算出済みカレンダー期間
   */
  private CalendarPeriod resolvePeriod(
      String view, Integer year, Integer month, LocalDate date, LocalDate today) {
    if ("week".equals(view)) {
      LocalDate anchor = (date != null && isValidYear(date.getYear())) ? date : today;
      LocalDate weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
      LocalDate weekEnd = weekStart.plusDays(6);
      return new CalendarPeriod(weekStart, weekStart, weekEnd, weekStart, weekEnd);
    }

    LocalDate firstOfMonth;
    if (year != null && month != null && isValidYear(year) && month >= 1 && month <= 12) {
      firstOfMonth = LocalDate.of(year, month, 1);
    } else if (date != null && isValidYear(date.getYear())) {
      firstOfMonth = date.withDayOfMonth(1);
    } else {
      firstOfMonth = today.withDayOfMonth(1);
    }
    LocalDate lastOfMonth = firstOfMonth.with(TemporalAdjusters.lastDayOfMonth());
    LocalDate gridStart = firstOfMonth.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
    LocalDate gridEnd = lastOfMonth.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
    return new CalendarPeriod(firstOfMonth, firstOfMonth, lastOfMonth, gridStart, gridEnd);
  }

  /**
   * 閲覧可能プロジェクトに属し、グリッド範囲内に期日を持つバージョン（マイルストーン）一覧を取得します。
   *
   * @param projectId 明示指定プロジェクト ID（任意）
   * @param versionId 明示指定バージョン ID（任意）
   * @param gridStart グリッド開始日
   * @param gridEnd グリッド終了日
   * @param userId 実行ユーザー ID
   * @return マイルストーン DTO 一覧
   */
  private List<CalendarMilestoneItem> findMilestones(
      Long projectId, Long versionId, LocalDate gridStart, LocalDate gridEnd, Long userId) {
    List<Version> versions;
    if (projectId != null) {
      versions =
          versionRepository.findByProjectIdAndDueDateIsNotNullOrderByDueDateAscIdAsc(projectId);
    } else {
      List<Long> visibleProjectIds = findVisibleProjectIds(userId);
      if (visibleProjectIds.isEmpty()) {
        return List.of();
      }
      versions =
          versionRepository.findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc(
              visibleProjectIds);
    }
    return versions.stream()
        .filter(v -> versionId == null || v.getId().equals(versionId))
        .filter(v -> !v.getDueDate().isBefore(gridStart) && !v.getDueDate().isAfter(gridEnd))
        .map(CalendarMilestoneItem::from)
        .toList();
  }

  /**
   * 指定ユーザーが閲覧権限を持つプロジェクト ID 一覧を取得します。
   *
   * @param userId 実行ユーザー ID
   * @return 閲覧可能プロジェクト ID 一覧
   */
  private List<Long> findVisibleProjectIds(Long userId) {
    if (authorizationService.isSystemAdmin(userId)) {
      return projectRepository.findAll().stream().map(Project::getId).toList();
    }
    Set<Long> memberProjectIds = new HashSet<>(authorizationService.findMemberProjectIds(userId));
    return projectRepository.findAll().stream()
        .filter(p -> p.isPublicProject() || memberProjectIds.contains(p.getId()))
        .map(Project::getId)
        .toList();
  }

  private boolean isValidYear(int year) {
    return year >= MIN_YEAR && year <= MAX_YEAR;
  }

  private int normalizeLimit(Integer limit) {
    if (limit == null || limit < 1) {
      return DEFAULT_LIMIT;
    }
    return Math.min(limit, MAX_ITEMS);
  }

  private record CalendarPeriod(
      LocalDate baseDate,
      LocalDate periodStart,
      LocalDate periodEnd,
      LocalDate gridStart,
      LocalDate gridEnd) {}
}
