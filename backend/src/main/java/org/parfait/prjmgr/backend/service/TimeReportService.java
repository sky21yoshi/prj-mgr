package org.parfait.prjmgr.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.parfait.prjmgr.backend.dto.TimeBudgetIssueRow;
import org.parfait.prjmgr.backend.dto.TimeBudgetProjectRow;
import org.parfait.prjmgr.backend.dto.TimeBudgetReportResponse;
import org.parfait.prjmgr.backend.dto.TimeReportBreakdownRow;
import org.parfait.prjmgr.backend.dto.TimeReportPeriodRow;
import org.parfait.prjmgr.backend.dto.TimeReportSummaryResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.TimeEntry;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.TimeEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 多軸工数集計・期間推移および予実比較レポートを算出するサービス。 */
@Service
public class TimeReportService {

  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");
  private static final BigDecimal HUNDRED = new BigDecimal("100");
  private static final BigDecimal ZERO_HOURS = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
  private static final BigDecimal ZERO_RATE = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

  private static final String GROUP_PROJECT = "PROJECT";
  private static final String GROUP_USER = "USER";
  private static final String GROUP_ACTIVITY = "ACTIVITY";
  private static final String GROUP_TRACKER = "TRACKER";

  private static final String GRAN_MONTHLY = "MONTHLY";
  private static final String GRAN_WEEKLY = "WEEKLY";
  private static final String GRAN_DAILY = "DAILY";

  private final ProjectRepository projectRepository;
  private final TimeEntryRepository timeEntryRepository;
  private final IssueRepository issueRepository;
  private final AuthorizationService authorizationService;

  public TimeReportService(
      ProjectRepository projectRepository,
      TimeEntryRepository timeEntryRepository,
      IssueRepository issueRepository,
      AuthorizationService authorizationService) {
    this.projectRepository = projectRepository;
    this.timeEntryRepository = timeEntryRepository;
    this.issueRepository = issueRepository;
    this.authorizationService = authorizationService;
  }

  /**
   * 多軸工数集計および期間粒度別の推移レポートを生成します。
   *
   * @param viewerUserId 実行ユーザー ID
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param targetUserId 絞り込み対象作業者 ID（任意）
   * @param activityName 絞り込み対象作業分類（任意）
   * @param from 開始日（任意）
   * @param to 終了日（任意）
   * @param rawGroupBy 集計軸（PROJECT / USER / ACTIVITY / TRACKER）
   * @param rawGranularity 期間粒度（MONTHLY / WEEKLY / DAILY）
   * @return 多軸集計レポートレスポンス
   */
  @Transactional(readOnly = true)
  public TimeReportSummaryResponse getSummary(
      Long viewerUserId,
      Long projectId,
      Long targetUserId,
      String activityName,
      LocalDate from,
      LocalDate to,
      String rawGroupBy,
      String rawGranularity) {
    YearMonth currentMonth = YearMonth.now(JST_ZONE);
    LocalDate effectiveFrom = from != null ? from : currentMonth.atDay(1);
    LocalDate effectiveTo = to != null ? to : currentMonth.atEndOfMonth();
    if (effectiveFrom.isAfter(effectiveTo)) {
      LocalDate tmp = effectiveFrom;
      effectiveFrom = effectiveTo;
      effectiveTo = tmp;
    }

    String groupBy = normalizeGroupBy(rawGroupBy);
    String granularity = normalizeGranularity(rawGranularity);
    Map<Long, Project> accessibleProjects = resolveAccessibleProjects(viewerUserId, projectId);
    if (accessibleProjects.isEmpty()) {
      return new TimeReportSummaryResponse(
          effectiveFrom, effectiveTo, groupBy, granularity, ZERO_HOURS, 0L, List.of(), List.of());
    }

    List<TimeEntry> rawEntries =
        timeEntryRepository.findForSummaryReport(
            accessibleProjects.keySet(), effectiveFrom, effectiveTo);

    String normalizedActivity =
        activityName != null && !activityName.isBlank() ? activityName.trim() : null;

    Map<String, Bucket> breakdownBuckets = new LinkedHashMap<>();
    Map<String, Bucket> periodBuckets = new TreeMap<>();
    BigDecimal totalHours = BigDecimal.ZERO;
    long totalEntries = 0L;

    for (TimeEntry entry : rawEntries) {
      if (targetUserId != null && !entry.getUser().getId().equals(targetUserId)) {
        continue;
      }
      if (normalizedActivity != null && !normalizedActivity.equals(entry.getActivityName())) {
        continue;
      }
      BigDecimal hours = entry.getHours() != null ? entry.getHours() : BigDecimal.ZERO;
      totalHours = totalHours.add(hours);
      totalEntries++;

      GroupKey gk = extractGroupKey(entry, groupBy);
      breakdownBuckets.computeIfAbsent(gk.key(), k -> new Bucket(gk.key(), gk.label())).add(hours);

      GroupKey pk = extractPeriodKey(entry.getSpentOn(), granularity);
      periodBuckets.computeIfAbsent(pk.key(), k -> new Bucket(pk.key(), pk.label())).add(hours);
    }

    final BigDecimal finalTotalHours = totalHours;
    BigDecimal scaledTotal = scaleHours(finalTotalHours);
    List<TimeReportBreakdownRow> breakdowns =
        breakdownBuckets.values().stream()
            .map(
                b ->
                    new TimeReportBreakdownRow(
                        b.key,
                        b.label,
                        scaleHours(b.hours),
                        b.count,
                        computeRatio(b.hours, finalTotalHours)))
            .sorted(
                Comparator.comparing(TimeReportBreakdownRow::hours, Comparator.reverseOrder())
                    .thenComparing(TimeReportBreakdownRow::label))
            .toList();

    List<TimeReportPeriodRow> periods =
        periodBuckets.values().stream()
            .map(b -> new TimeReportPeriodRow(b.key, b.label, scaleHours(b.hours), b.count))
            .toList();

    return new TimeReportSummaryResponse(
        effectiveFrom,
        effectiveTo,
        groupBy,
        granularity,
        scaledTotal,
        totalEntries,
        breakdowns,
        periods);
  }

  /**
   * 予定工数と累計実績工数の予実比較レポートを生成します（親子チケット二重計上防止対応）。
   *
   * @param viewerUserId 実行ユーザー ID
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param versionId 絞り込み対象バージョン ID（任意）
   * @param overrunOnly 予定工数超過チケットのみ抽出するか
   * @param includeClosed クローズ済みチケットを含むか
   * @return 予実比較レポートレスポンス
   */
  @Transactional(readOnly = true)
  public TimeBudgetReportResponse getBudgetReport(
      Long viewerUserId,
      Long projectId,
      Long versionId,
      boolean overrunOnly,
      boolean includeClosed) {
    Map<Long, Project> accessibleProjects = resolveAccessibleProjects(viewerUserId, projectId);
    if (accessibleProjects.isEmpty()) {
      return new TimeBudgetReportResponse(
          ZERO_HOURS, ZERO_HOURS, ZERO_HOURS, ZERO_HOURS, null, 0, List.of(), List.of());
    }

    Set<Long> projectIds = accessibleProjects.keySet();
    List<Issue> projectIssues =
        issueRepository.findAll().stream()
            .filter(i -> projectIds.contains(i.getProject().getId()))
            .toList();

    // 親子チケットの二重計上防止のため、子を持つ親チケット ID 集合を事前構築する
    Set<Long> parentIdsWithChildren = new HashSet<>();
    for (Issue issue : projectIssues) {
      if (issue.getParent() != null) {
        parentIdsWithChildren.add(issue.getParent().getId());
      }
    }

    List<TimeEntry> allEntries = timeEntryRepository.findForBudgetReport(projectIds);
    Map<Long, BigDecimal> actualByIssue = new HashMap<>();
    Map<Long, BigDecimal> unassignedActualByProject = new HashMap<>();
    for (TimeEntry entry : allEntries) {
      BigDecimal hours = entry.getHours() != null ? entry.getHours() : BigDecimal.ZERO;
      if (entry.getIssue() != null) {
        actualByIssue.merge(entry.getIssue().getId(), hours, BigDecimal::add);
      } else {
        unassignedActualByProject.merge(entry.getProject().getId(), hours, BigDecimal::add);
      }
    }

    Map<Long, ProjectAccumulator> projectAccMap = new LinkedHashMap<>();
    for (Project project : accessibleProjects.values()) {
      projectAccMap.put(project.getId(), new ProjectAccumulator(project));
    }

    List<TimeBudgetIssueRow> issueRows = new ArrayList<>();
    int overrunIssueCount = 0;

    for (Issue issue : projectIssues) {
      if (versionId != null
          && (issue.getVersion() == null || !versionId.equals(issue.getVersion().getId()))) {
        continue;
      }
      if (!includeClosed && issue.getStatus().isClosed()) {
        continue;
      }

      boolean hasChildren = parentIdsWithChildren.contains(issue.getId());
      BigDecimal est = issue.getEstimatedHours();
      BigDecimal act = actualByIssue.getOrDefault(issue.getId(), BigDecimal.ZERO);
      BigDecimal scaledEst = est != null ? scaleHours(est) : null;
      BigDecimal scaledAct = scaleHours(act);
      BigDecimal variance = scaledEst != null ? scaleHours(act.subtract(est)) : null;
      BigDecimal rate = computeConsumptionRate(act, est);
      boolean overrun = est != null && est.compareTo(BigDecimal.ZERO) > 0 && act.compareTo(est) > 0;
      if (overrun) {
        overrunIssueCount++;
      }

      ProjectAccumulator acc = projectAccMap.get(issue.getProject().getId());
      if (acc != null) {
        // 予定工数はリーフチケットのみ加算して親子二重計上を防止する
        if (!hasChildren && est != null) {
          acc.estimated = acc.estimated.add(est);
        }
        acc.actual = acc.actual.add(act);
      }

      if (!overrunOnly || overrun) {
        issueRows.add(
            new TimeBudgetIssueRow(
                issue.getId(),
                issue.getProject().getId(),
                issue.getProject().getName(),
                issue.getTracker().getName(),
                issue.getStatus().getName(),
                issue.getVersion() != null ? issue.getVersion().getName() : null,
                issue.getSubject(),
                scaledEst,
                scaledAct,
                variance,
                rate,
                overrun,
                hasChildren));
      }
    }

    // バージョン未指定時はチケット未紐付け工数もプロジェクト実績へ計上する
    BigDecimal totalEstimated = BigDecimal.ZERO;
    BigDecimal totalActual = BigDecimal.ZERO;
    BigDecimal totalUnassigned = BigDecimal.ZERO;
    List<TimeBudgetProjectRow> projectRows = new ArrayList<>();

    for (ProjectAccumulator acc : projectAccMap.values()) {
      BigDecimal unassigned =
          versionId == null
              ? unassignedActualByProject.getOrDefault(acc.project.getId(), BigDecimal.ZERO)
              : BigDecimal.ZERO;
      BigDecimal pjActual = acc.actual.add(unassigned);
      BigDecimal pjEstimated = acc.estimated;

      totalEstimated = totalEstimated.add(pjEstimated);
      totalActual = totalActual.add(pjActual);
      totalUnassigned = totalUnassigned.add(unassigned);

      if (pjEstimated.compareTo(BigDecimal.ZERO) == 0 && pjActual.compareTo(BigDecimal.ZERO) == 0) {
        continue;
      }
      boolean pjOverrun =
          pjEstimated.compareTo(BigDecimal.ZERO) > 0 && pjActual.compareTo(pjEstimated) > 0;
      projectRows.add(
          new TimeBudgetProjectRow(
              acc.project.getId(),
              acc.project.getName(),
              scaleHours(pjEstimated),
              scaleHours(pjActual),
              scaleHours(unassigned),
              scaleHours(pjActual.subtract(pjEstimated)),
              computeConsumptionRate(pjActual, pjEstimated),
              pjOverrun));
    }

    issueRows.sort(
        Comparator.comparing(TimeBudgetIssueRow::overrun, Comparator.reverseOrder())
            .thenComparing(
                row ->
                    row.varianceHours() != null ? row.varianceHours() : new BigDecimal("-999999"),
                Comparator.reverseOrder())
            .thenComparing(TimeBudgetIssueRow::actualHours, Comparator.reverseOrder())
            .thenComparing(TimeBudgetIssueRow::issueId));

    return new TimeBudgetReportResponse(
        scaleHours(totalEstimated),
        scaleHours(totalActual),
        scaleHours(totalUnassigned),
        scaleHours(totalActual.subtract(totalEstimated)),
        computeConsumptionRate(totalActual, totalEstimated),
        overrunIssueCount,
        projectRows,
        issueRows);
  }

  private Map<Long, Project> resolveAccessibleProjects(Long userId, Long projectId) {
    if (projectId != null) {
      Project project =
          projectRepository
              .findById(projectId)
              .orElseThrow(() -> new ResourceNotFoundException("プロジェクトが見つかりません: " + projectId));
      authorizationService.requireProjectView(project, userId);
      Map<Long, Project> single = new LinkedHashMap<>();
      single.put(project.getId(), project);
      return single;
    }
    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    Set<Long> memberIds =
        isAdmin ? Set.of() : new LinkedHashSet<>(authorizationService.findMemberProjectIds(userId));
    Map<Long, Project> map = new LinkedHashMap<>();
    for (Project p : projectRepository.findAll()) {
      if (isAdmin || p.isPublicProject() || memberIds.contains(p.getId())) {
        map.put(p.getId(), p);
      }
    }
    return map;
  }

  private GroupKey extractGroupKey(TimeEntry entry, String groupBy) {
    return switch (groupBy) {
      case GROUP_USER ->
          new GroupKey(String.valueOf(entry.getUser().getId()), entry.getUser().getDisplayName());
      case GROUP_ACTIVITY -> new GroupKey(entry.getActivityName(), entry.getActivityName());
      case GROUP_TRACKER -> {
        if (entry.getIssue() == null || entry.getIssue().getTracker() == null) {
          yield new GroupKey("UNASSIGNED", "チケット未指定");
        }
        yield new GroupKey(
            String.valueOf(entry.getIssue().getTracker().getId()),
            entry.getIssue().getTracker().getName());
      }
      default ->
          new GroupKey(String.valueOf(entry.getProject().getId()), entry.getProject().getName());
    };
  }

  private GroupKey extractPeriodKey(LocalDate spentOn, String granularity) {
    return switch (granularity) {
      case GRAN_WEEKLY -> {
        LocalDate weekStart = spentOn.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        yield new GroupKey(weekStart.toString(), weekStart + "〜");
      }
      case GRAN_DAILY -> new GroupKey(spentOn.toString(), spentOn.toString());
      default -> {
        String ym = YearMonth.from(spentOn).toString();
        yield new GroupKey(ym, ym);
      }
    };
  }

  private String normalizeGroupBy(String raw) {
    if (raw == null) {
      return GROUP_PROJECT;
    }
    String upper = raw.trim().toUpperCase(Locale.ROOT);
    return switch (upper) {
      case GROUP_USER, GROUP_ACTIVITY, GROUP_TRACKER -> upper;
      default -> GROUP_PROJECT;
    };
  }

  private String normalizeGranularity(String raw) {
    if (raw == null) {
      return GRAN_MONTHLY;
    }
    String upper = raw.trim().toUpperCase(Locale.ROOT);
    return switch (upper) {
      case GRAN_WEEKLY, GRAN_DAILY -> upper;
      default -> GRAN_MONTHLY;
    };
  }

  private BigDecimal scaleHours(BigDecimal value) {
    return value.setScale(2, RoundingMode.HALF_UP);
  }

  private BigDecimal computeRatio(BigDecimal part, BigDecimal total) {
    if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
      return ZERO_RATE;
    }
    return part.multiply(HUNDRED).divide(total, 1, RoundingMode.HALF_UP);
  }

  private BigDecimal computeConsumptionRate(BigDecimal actual, BigDecimal estimated) {
    if (estimated == null || estimated.compareTo(BigDecimal.ZERO) <= 0) {
      return null;
    }
    return actual.multiply(HUNDRED).divide(estimated, 1, RoundingMode.HALF_UP);
  }

  private record GroupKey(String key, String label) {}

  private static final class Bucket {
    private final String key;
    private final String label;
    private BigDecimal hours = BigDecimal.ZERO;
    private long count = 0L;

    private Bucket(String key, String label) {
      this.key = key;
      this.label = label;
    }

    private void add(BigDecimal h) {
      this.hours = this.hours.add(h);
      this.count++;
    }
  }

  private static final class ProjectAccumulator {
    private final Project project;
    private BigDecimal estimated = BigDecimal.ZERO;
    private BigDecimal actual = BigDecimal.ZERO;

    private ProjectAccumulator(Project project) {
      this.project = project;
    }
  }
}
