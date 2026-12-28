package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetReportDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.service.TimeReportCsvExporter;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 工数集計・予実レポート画面（{@code /time-entries/report}）および CSV 出力を担当するコントローラ。 */
@Controller
@RequestMapping("/time-entries/report")
public class TimeReportController {

  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");
  private static final MediaType CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);
  private static final List<String> SUMMARY_FILTER_PARAMS =
      List.of("projectId", "userId", "activityName", "from", "to", "groupBy", "granularity");
  private static final List<String> BUDGET_FILTER_PARAMS =
      List.of("projectId", "versionId", "overrunOnly", "includeClosed");
  private static final List<String> ACTIVITIES = List.of("開発", "設計", "調査", "レビュー", "テスト");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;
  private final TimeReportCsvExporter csvExporter;

  public TimeReportController(
      BackendApiClient apiClient,
      SessionAuthHelper sessionAuthHelper,
      TimeReportCsvExporter csvExporter) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
    this.csvExporter = csvExporter;
  }

  /** 工数集計・予実レポート画面を表示します。 */
  @GetMapping
  public String report(
      @RequestParam(required = false) String tab,
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) String activityName,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) String groupBy,
      @RequestParam(required = false) String granularity,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) Boolean overrunOnly,
      @RequestParam(required = false) Boolean includeClosed,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_TIME_REPORT);
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_TIME_REPORT_SUMMARY);
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_TIME_REPORT_BUDGET);
      return "redirect:/time-entries/report";
    }

    // タブ未指定時は直前のアクティブタブをセッションから復元する
    boolean hasExplicitTab = tab != null && !tab.isBlank();
    if (!hasExplicitTab) {
      Map<String, List<String>> savedTab =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_TIME_REPORT);
      if (!savedTab.isEmpty()) {
        tab = SearchFilterSessionStore.getString(savedTab, "tab");
      }
    }

    String activeTab = "budget".equalsIgnoreCase(tab) ? "budget" : "summary";
    boolean isBudgetTab = "budget".equals(activeTab);
    String tabScreenKey =
        isBudgetTab
            ? SearchFilterSessionStore.SCREEN_TIME_REPORT_BUDGET
            : SearchFilterSessionStore.SCREEN_TIME_REPORT_SUMMARY;
    boolean hasExplicitTabFilters =
        SearchFilterSessionStore.hasAnyParam(
            request, isBudgetTab ? BUDGET_FILTER_PARAMS : SUMMARY_FILTER_PARAMS);
    boolean restored = false;
    if (!hasExplicitTabFilters) {
      Map<String, List<String>> saved = SearchFilterSessionStore.load(session, tabScreenKey);
      if (!saved.isEmpty()) {
        restored = true;
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
        if (isBudgetTab) {
          versionId = SearchFilterSessionStore.getLong(saved, "versionId");
          overrunOnly = SearchFilterSessionStore.getBoolean(saved, "overrunOnly");
          includeClosed = SearchFilterSessionStore.getBoolean(saved, "includeClosed");
        } else {
          userId = SearchFilterSessionStore.getLong(saved, "userId");
          activityName = SearchFilterSessionStore.getString(saved, "activityName");
          from = SearchFilterSessionStore.getLocalDate(saved, "from");
          to = SearchFilterSessionStore.getLocalDate(saved, "to");
          groupBy = SearchFilterSessionStore.getString(saved, "groupBy");
          granularity = SearchFilterSessionStore.getString(saved, "granularity");
        }
      }
    }

    String effectiveGroupBy = groupBy != null && !groupBy.isBlank() ? groupBy : "PROJECT";
    String effectiveGranularity =
        granularity != null && !granularity.isBlank() ? granularity : "MONTHLY";
    boolean effectiveOverrunOnly = Boolean.TRUE.equals(overrunOnly);
    boolean effectiveIncludeClosed = includeClosed == null || includeClosed;

    List<ProjectDto> projects = apiClient.listProjects(token);
    // PERF-M1: budget タブでは作業者フィルタを使わないため listUsers の不要呼び出しを省略する
    List<UserDto> users = isBudgetTab ? List.of() : apiClient.listUsers(token);
    List<VersionDto> versions =
        projectId != null ? apiClient.listVersions(token, projectId) : List.of();

    TimeReportSummaryDto summary = null;
    TimeBudgetReportDto budget = null;
    try {
      // 非アクティブなタブの重い集計 API 呼び出しを回避し、表示中タブのみ取得する
      if (isBudgetTab) {
        budget =
            apiClient.getTimeBudgetReport(
                token, projectId, versionId, effectiveOverrunOnly, effectiveIncludeClosed);
      } else {
        summary =
            apiClient.getTimeReportSummary(
                token,
                projectId,
                userId,
                activityName,
                from,
                to,
                effectiveGroupBy,
                effectiveGranularity);
      }
      if (hasExplicitTab || hasExplicitTabFilters) {
        Map<String, List<String>> tabState = new LinkedHashMap<>();
        SearchFilterSessionStore.putSingle(tabState, "tab", activeTab);
        SearchFilterSessionStore.save(
            session, SearchFilterSessionStore.SCREEN_TIME_REPORT, tabState);
      }
      if (hasExplicitTabFilters) {
        Map<String, List<String>> toSave = new LinkedHashMap<>();
        SearchFilterSessionStore.putSingle(toSave, "projectId", projectId);
        if (isBudgetTab) {
          SearchFilterSessionStore.putSingle(toSave, "versionId", versionId);
          SearchFilterSessionStore.putSingle(toSave, "overrunOnly", effectiveOverrunOnly);
          SearchFilterSessionStore.putSingle(toSave, "includeClosed", effectiveIncludeClosed);
        } else {
          SearchFilterSessionStore.putSingle(toSave, "userId", userId);
          SearchFilterSessionStore.putSingle(toSave, "activityName", activityName);
          SearchFilterSessionStore.putSingle(toSave, "from", from);
          SearchFilterSessionStore.putSingle(toSave, "to", to);
          SearchFilterSessionStore.putSingle(toSave, "groupBy", effectiveGroupBy);
          SearchFilterSessionStore.putSingle(toSave, "granularity", effectiveGranularity);
        }
        SearchFilterSessionStore.save(session, tabScreenKey, toSave);
      }
    } catch (BackendApiException ex) {
      if (restored) {
        SearchFilterSessionStore.clear(session, tabScreenKey);
      }
      model.addAttribute("errorMessage", ex.getMessage());
    }

    YearMonth nowYm = YearMonth.now(JST_ZONE);
    LocalDate today = LocalDate.now(JST_ZONE);
    YearMonth prevYm = nowYm.minusMonths(1);

    model.addAttribute("activeTab", activeTab);
    model.addAttribute("projects", projects);
    model.addAttribute("users", users);
    model.addAttribute("versions", versions);
    model.addAttribute("activities", ACTIVITIES);
    model.addAttribute("summary", summary);
    model.addAttribute("budget", budget);

    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute("selectedUserId", userId);
    model.addAttribute("selectedActivityName", activityName != null ? activityName : "");
    model.addAttribute(
        "fromDate", summary != null ? summary.fromDate() : (from != null ? from : nowYm.atDay(1)));
    model.addAttribute(
        "toDate", summary != null ? summary.toDate() : (to != null ? to : nowYm.atEndOfMonth()));
    model.addAttribute("selectedGroupBy", summary != null ? summary.groupBy() : effectiveGroupBy);
    model.addAttribute(
        "selectedGranularity", summary != null ? summary.granularity() : effectiveGranularity);
    model.addAttribute("selectedVersionId", versionId);
    model.addAttribute("overrunOnly", effectiveOverrunOnly);
    model.addAttribute("includeClosed", effectiveIncludeClosed);

    // クイック期間リンク用日付
    model.addAttribute("thisMonthFrom", nowYm.atDay(1));
    model.addAttribute("thisMonthTo", nowYm.atEndOfMonth());
    model.addAttribute("lastMonthFrom", prevYm.atDay(1));
    model.addAttribute("lastMonthTo", prevYm.atEndOfMonth());
    model.addAttribute("last30From", today.minusDays(29));
    model.addAttribute("last30To", today);
    model.addAttribute("thisYearFrom", LocalDate.of(today.getYear(), 1, 1));
    model.addAttribute("thisYearTo", LocalDate.of(today.getYear(), 12, 31));

    return "time-entries/report";
  }

  /** 多軸集計・期間推移レポートを UTF-8 BOM 付き CSV でダウンロードします。 */
  @GetMapping("/export-summary")
  public ResponseEntity<byte[]> exportSummary(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) String activityName,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "PROJECT") String groupBy,
      @RequestParam(defaultValue = "MONTHLY") String granularity,
      HttpSession session) {
    String token = sessionAuthHelper.requireToken(session);
    TimeReportSummaryDto summary =
        apiClient.getTimeReportSummary(
            token, projectId, userId, activityName, from, to, groupBy, granularity);
    byte[] bytes = csvExporter.exportSummaryCsv(summary);
    String fileName = "time-report-summary-" + summary.fromDate() + "_" + summary.toDate() + ".csv";
    return csvResponse(fileName, bytes);
  }

  /** 予実比較レポートを UTF-8 BOM 付き CSV でダウンロードします。 */
  @GetMapping("/export-budget")
  public ResponseEntity<byte[]> exportBudget(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long versionId,
      @RequestParam(defaultValue = "false") boolean overrunOnly,
      @RequestParam(defaultValue = "true") boolean includeClosed,
      HttpSession session) {
    String token = sessionAuthHelper.requireToken(session);
    TimeBudgetReportDto budget =
        apiClient.getTimeBudgetReport(token, projectId, versionId, overrunOnly, includeClosed);
    byte[] bytes = csvExporter.exportBudgetCsv(budget);
    String fileName = "time-report-budget-" + LocalDate.now(JST_ZONE) + ".csv";
    return csvResponse(fileName, bytes);
  }

  private ResponseEntity<byte[]> csvResponse(String fileName, byte[] bytes) {
    ContentDisposition disposition =
        ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build();
    return ResponseEntity.ok()
        .contentType(CSV_UTF8)
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .body(bytes);
  }
}
