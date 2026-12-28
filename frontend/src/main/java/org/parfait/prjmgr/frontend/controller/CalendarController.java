package org.parfait.prjmgr.frontend.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarHolidayItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarIssueItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarMilestoneItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** カレンダー画面（月表示・週表示）を担当するフロントエンドコントローラ。 */
@Controller
@RequestMapping("/calendar")
public class CalendarController {

  private static final Logger log = LoggerFactory.getLogger(CalendarController.class);
  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");
  private static final int MAX_MONTH_VISIBLE_ENTRIES = 4;
  private static final int MIN_YEAR = 1900;
  private static final int MAX_YEAR = 2100;

  private static List<String> weekdayLabels() {
    return List.of(
        MessageResolver.msg("calendar.weekday.sun"),
        MessageResolver.msg("calendar.weekday.mon"),
        MessageResolver.msg("calendar.weekday.tue"),
        MessageResolver.msg("calendar.weekday.wed"),
        MessageResolver.msg("calendar.weekday.thu"),
        MessageResolver.msg("calendar.weekday.fri"),
        MessageResolver.msg("calendar.weekday.sat"));
  }

  private static final List<String> FILTER_PARAMS =
      List.of(
          "view",
          "year",
          "month",
          "date",
          "projectId",
          "statusId",
          "trackerId",
          "priorityId",
          "assignee",
          "versionId",
          "keyword");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;
  private final ObjectMapper objectMapper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   * @param objectMapper JSON シリアライズ用マッパー
   */
  public CalendarController(
      BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper, ObjectMapper objectMapper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
    this.objectMapper = objectMapper;
  }

  /**
   * 指定された期間・表示モード・絞り込み条件でカレンダー画面を表示します。
   *
   * @param view 表示モード（"month" 既定 / "week"）
   * @param year 表示年（任意、不正時は安全フォールバック）
   * @param month 表示月（任意、不正時は安全フォールバック）
   * @param date 基準日（任意、YYYY-MM-DD、不正時は安全フォールバック）
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス条件（"open" 既定 / "all" / ステータス ID）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assignee 統合担当者条件（"" / "unassigned" / "user:{id}" / "group:{id}"）
   * @param versionId 対象バージョン ID（プロジェクト選択時のみ有効）
   * @param keyword 検索キーワード（任意）
   * @param session HTTP セッション
   * @param model テンプレートモデル
   * @return カレンダー画面テンプレート名
   */
  @GetMapping
  public String index(
      @RequestParam(required = false) String view,
      @RequestParam(required = false) String year,
      @RequestParam(required = false) String month,
      @RequestParam(required = false) String date,
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) String statusId,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) String assignee,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) String keyword,
      HttpServletRequest request,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_CALENDAR);
      if ("week".equalsIgnoreCase(view)) {
        return "redirect:/calendar?view=week";
      }
      return "redirect:/calendar";
    }
    boolean hasExplicitParams = SearchFilterSessionStore.hasAnyParam(request, FILTER_PARAMS);
    boolean restoredFromSession = false;
    if (!hasExplicitParams) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_CALENDAR);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        view = SearchFilterSessionStore.getString(saved, "view");
        year = SearchFilterSessionStore.getString(saved, "year");
        month = SearchFilterSessionStore.getString(saved, "month");
        date = SearchFilterSessionStore.getString(saved, "date");
        projectId = SearchFilterSessionStore.getLong(saved, "projectId");
        statusId = SearchFilterSessionStore.getString(saved, "statusId");
        trackerId = SearchFilterSessionStore.getLong(saved, "trackerId");
        priorityId = SearchFilterSessionStore.getLong(saved, "priorityId");
        assignee = SearchFilterSessionStore.getString(saved, "assignee");
        versionId = SearchFilterSessionStore.getLong(saved, "versionId");
        keyword = SearchFilterSessionStore.getString(saved, "keyword");
      }
    }
    MasterResponse masters = apiClient.getMasters(token);
    List<ProjectDto> projects = apiClient.listProjects(token);

    String normalizedView = "week".equalsIgnoreCase(view) ? "week" : "month";
    Integer parsedYear = parseIntInRange(year, MIN_YEAR, MAX_YEAR);
    Integer parsedMonth = parseIntInRange(month, 1, 12);
    LocalDate parsedDate = parseLocalDate(date);

    // ステータス条件解析（初期表示・リセット時は未クローズを既定とする）
    Long statusIdFilter = null;
    Boolean openOnly = null;
    boolean invalidFilter = false;
    String effectiveStatusId;
    if (statusId == null || statusId.isBlank()) {
      effectiveStatusId = "open";
      openOnly = Boolean.TRUE;
    } else {
      String trimmedStatus = statusId.trim();
      effectiveStatusId = trimmedStatus;
      if ("open".equals(trimmedStatus)) {
        openOnly = Boolean.TRUE;
      } else if ("all".equals(trimmedStatus)) {
        openOnly = null;
      } else {
        Long parsedStatusId = parsePositiveLong(trimmedStatus);
        if (parsedStatusId == null) {
          invalidFilter = true;
        } else {
          statusIdFilter = parsedStatusId;
        }
      }
    }

    // 統合「担当者」条件解析（"" / "unassigned" / "user:{id}" / "group:{id}"）
    Long assigneeIdFilter = null;
    Long groupIdFilter = null;
    Boolean unassignedFilter = null;
    String effectiveAssignee = "";
    if (assignee != null && !assignee.isBlank()) {
      effectiveAssignee = assignee.trim();
      if ("unassigned".equals(effectiveAssignee)) {
        unassignedFilter = Boolean.TRUE;
      } else if (effectiveAssignee.startsWith("user:")) {
        Long parsedId = parsePositiveLong(effectiveAssignee.substring("user:".length()));
        if (parsedId == null) {
          invalidFilter = true;
        } else {
          assigneeIdFilter = parsedId;
        }
      } else if (effectiveAssignee.startsWith("group:")) {
        Long parsedId = parsePositiveLong(effectiveAssignee.substring("group:".length()));
        if (parsedId == null) {
          invalidFilter = true;
        } else {
          groupIdFilter = parsedId;
        }
      } else {
        invalidFilter = true;
      }
    }

    Long effectiveVersionId = (projectId != null) ? versionId : null;
    List<VersionDto> versions = List.of();
    CalendarResponseDto calendarData = emptyCalendarResponse(normalizedView);

    if (invalidFilter) {
      model.addAttribute("errorMessage", MessageResolver.msg("common.error.invalidFilter"));
    } else {
      try {
        calendarData =
            apiClient.getCalendar(
                token,
                normalizedView,
                parsedYear,
                parsedMonth,
                parsedDate,
                projectId,
                statusIdFilter,
                openOnly,
                trackerId,
                priorityId,
                assigneeIdFilter,
                groupIdFilter,
                unassignedFilter,
                effectiveVersionId,
                keyword,
                null);
        if (projectId != null) {
          versions = apiClient.listVersions(token, projectId);
        }
        if (hasExplicitParams) {
          Map<String, List<String>> toSave = new LinkedHashMap<>();
          SearchFilterSessionStore.putSingle(toSave, "view", normalizedView);
          SearchFilterSessionStore.putSingle(toSave, "year", parsedYear);
          SearchFilterSessionStore.putSingle(toSave, "month", parsedMonth);
          SearchFilterSessionStore.putSingle(toSave, "date", parsedDate);
          SearchFilterSessionStore.putSingle(toSave, "projectId", projectId);
          SearchFilterSessionStore.putSingle(toSave, "statusId", effectiveStatusId);
          SearchFilterSessionStore.putSingle(toSave, "trackerId", trackerId);
          SearchFilterSessionStore.putSingle(toSave, "priorityId", priorityId);
          SearchFilterSessionStore.putSingle(toSave, "assignee", effectiveAssignee);
          SearchFilterSessionStore.putSingle(toSave, "versionId", effectiveVersionId);
          SearchFilterSessionStore.putSingle(toSave, "keyword", keyword);
          SearchFilterSessionStore.save(session, SearchFilterSessionStore.SCREEN_CALENDAR, toSave);
        }
      } catch (BackendApiException ex) {
        log.warn("カレンダーデータの取得に失敗しました: status={}, message={}", ex.getStatusCode(), ex.getMessage());
        if (restoredFromSession) {
          SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_CALENDAR);
        }
        model.addAttribute("errorMessage", ex.getMessage());
      }
    }

    List<List<CalendarDayCell>> weeks = buildCalendarWeeks(calendarData);
    Map<String, CalendarDayModalPayload> dayDetailMap = buildDayModalPayloads(weeks);

    LocalDate baseDate = calendarData.baseDate();
    LocalDate today = calendarData.today();
    LocalDate prevMonth = baseDate.minusMonths(1);
    LocalDate nextMonth = baseDate.plusMonths(1);
    LocalDate prevWeek = baseDate.minusWeeks(1);
    LocalDate nextWeek = baseDate.plusWeeks(1);
    LocalDate switchToWeekDate =
        (baseDate.getYear() == today.getYear() && baseDate.getMonthValue() == today.getMonthValue())
            ? today
            : baseDate;

    String periodLabel =
        "week".equals(calendarData.view())
            ? MessageResolver.msg(
                "calendar.period.week",
                calendarData.periodStart().getYear(),
                calendarData.periodStart().getMonthValue(),
                calendarData.periodStart().getDayOfMonth(),
                calendarData.periodEnd().getYear(),
                calendarData.periodEnd().getMonthValue(),
                calendarData.periodEnd().getDayOfMonth())
            : MessageResolver.msg(
                "calendar.period.month", calendarData.year(), calendarData.month());

    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("calendarData", calendarData);
    model.addAttribute("weeks", weeks);
    model.addAttribute("weekdayLabels", weekdayLabels());
    model.addAttribute("periodLabel", periodLabel);
    model.addAttribute("isWeekView", "week".equals(calendarData.view()));
    model.addAttribute("prevYear", prevMonth.getYear());
    model.addAttribute("prevMonth", prevMonth.getMonthValue());
    model.addAttribute("nextYear", nextMonth.getYear());
    model.addAttribute("nextMonth", nextMonth.getMonthValue());
    model.addAttribute("todayYear", today.getYear());
    model.addAttribute("todayMonth", today.getMonthValue());
    model.addAttribute("prevWeekDate", prevWeek.toString());
    model.addAttribute("nextWeekDate", nextWeek.toString());
    model.addAttribute("todayDate", today.toString());
    model.addAttribute("switchToWeekDate", switchToWeekDate.toString());
    model.addAttribute("dayDetailsJson", toSafeJson(dayDetailMap));
    model.addAttribute("masters", masters);
    model.addAttribute("projects", projects);
    model.addAttribute("users", apiClient.listUsers(token));
    model.addAttribute("groups", apiClient.listGroups(token));
    model.addAttribute("versions", versions);
    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute("selectedStatusId", effectiveStatusId);
    model.addAttribute("selectedTrackerId", trackerId);
    model.addAttribute("selectedPriorityId", priorityId);
    model.addAttribute("selectedAssignee", effectiveAssignee);
    model.addAttribute("selectedVersionId", effectiveVersionId);
    model.addAttribute("keyword", keyword);
    return "calendar/index";
  }

  /**
   * カレンダー API レスポンスから日曜日始まり 7 列の週行リストを構築します。
   *
   * @param data カレンダー API レスポンス
   * @return 週ごとの日付セル一覧
   */
  private List<List<CalendarDayCell>> buildCalendarWeeks(CalendarResponseDto data) {
    Map<LocalDate, List<CalendarHolidayItemDto>> holidaysByDate = new HashMap<>();
    if (data.holidays() != null) {
      for (CalendarHolidayItemDto holiday : data.holidays()) {
        holidaysByDate.computeIfAbsent(holiday.holidayDate(), k -> new ArrayList<>()).add(holiday);
      }
    }

    Map<LocalDate, List<CalendarCellEntry>> entriesByDate = new HashMap<>();
    if (data.milestones() != null) {
      for (CalendarMilestoneItemDto milestone : data.milestones()) {
        if (milestone.dueDate() != null) {
          entriesByDate
              .computeIfAbsent(milestone.dueDate(), k -> new ArrayList<>())
              .add(
                  new CalendarCellEntry(
                      "MILESTONE",
                      MessageResolver.msg("calendar.entry.milestone"),
                      milestone.name(),
                      "/projects/" + milestone.projectId() + "/roadmap",
                      false,
                      "CLOSED".equalsIgnoreCase(milestone.status()),
                      milestone.projectName(),
                      milestone.status(),
                      null,
                      milestone.id()));
        }
      }
    }

    if (data.items() != null) {
      for (CalendarIssueItemDto issue : data.items()) {
        LocalDate start = issue.startDate();
        LocalDate due = issue.dueDate();
        String title = "#" + issue.id() + " " + issue.subject();
        String url = "/issues/" + issue.id();

        if (start != null && start.equals(due)) {
          entriesByDate
              .computeIfAbsent(start, k -> new ArrayList<>())
              .add(
                  new CalendarCellEntry(
                      "SINGLE",
                      MessageResolver.msg("calendar.entry.single"),
                      title,
                      url,
                      issue.overdue(),
                      issue.closed(),
                      issue.projectName(),
                      issue.statusName(),
                      issue.assigneeName(),
                      issue.id()));
        } else {
          if (due != null) {
            entriesByDate
                .computeIfAbsent(due, k -> new ArrayList<>())
                .add(
                    new CalendarCellEntry(
                        "DUE",
                        MessageResolver.msg("calendar.entry.due"),
                        title,
                        url,
                        issue.overdue(),
                        issue.closed(),
                        issue.projectName(),
                        issue.statusName(),
                        issue.assigneeName(),
                        issue.id()));
          }
          if (start != null) {
            entriesByDate
                .computeIfAbsent(start, k -> new ArrayList<>())
                .add(
                    new CalendarCellEntry(
                        "START",
                        MessageResolver.msg("calendar.entry.start"),
                        title,
                        url,
                        false,
                        issue.closed(),
                        issue.projectName(),
                        issue.statusName(),
                        issue.assigneeName(),
                        issue.id()));
          }
        }
      }
    }

    boolean isWeekView = "week".equals(data.view());
    Comparator<CalendarCellEntry> entryComparator =
        Comparator.comparingInt(CalendarController::entrySortRank)
            .thenComparing(CalendarCellEntry::sourceId, Comparator.nullsLast(Long::compareTo));

    List<List<CalendarDayCell>> weeks = new ArrayList<>();
    List<CalendarDayCell> currentWeek = new ArrayList<>(7);
    LocalDate cursor = data.gridStart();
    while (!cursor.isAfter(data.gridEnd())) {
      List<CalendarCellEntry> dayEntries =
          new ArrayList<>(entriesByDate.getOrDefault(cursor, List.of()));
      dayEntries.sort(entryComparator);

      List<CalendarCellEntry> visibleEntries;
      int overflowCount;
      if (!isWeekView && dayEntries.size() > MAX_MONTH_VISIBLE_ENTRIES) {
        visibleEntries = List.copyOf(dayEntries.subList(0, MAX_MONTH_VISIBLE_ENTRIES));
        overflowCount = dayEntries.size() - MAX_MONTH_VISIBLE_ENTRIES;
      } else {
        visibleEntries = List.copyOf(dayEntries);
        overflowCount = 0;
      }

      boolean inCurrentMonth =
          isWeekView || (cursor.getYear() == data.year() && cursor.getMonthValue() == data.month());
      List<CalendarHolidayItemDto> dayHolidays =
          List.copyOf(holidaysByDate.getOrDefault(cursor, List.of()));

      currentWeek.add(
          new CalendarDayCell(
              cursor,
              inCurrentMonth,
              cursor.equals(data.today()),
              cursor.getDayOfWeek() == DayOfWeek.SUNDAY,
              cursor.getDayOfWeek() == DayOfWeek.SATURDAY,
              dayHolidays,
              List.copyOf(dayEntries),
              visibleEntries,
              overflowCount));

      if (currentWeek.size() == 7) {
        weeks.add(List.copyOf(currentWeek));
        currentWeek = new ArrayList<>(7);
      }
      cursor = cursor.plusDays(1);
    }
    if (!currentWeek.isEmpty()) {
      weeks.add(List.copyOf(currentWeek));
    }
    return weeks;
  }

  private Map<String, CalendarDayModalPayload> buildDayModalPayloads(
      List<List<CalendarDayCell>> weeks) {
    Map<String, CalendarDayModalPayload> payloads = new LinkedHashMap<>();
    for (List<CalendarDayCell> week : weeks) {
      for (CalendarDayCell cell : week) {
        if (!cell.entries().isEmpty() || !cell.holidays().isEmpty()) {
          List<String> holidayNames =
              cell.holidays().stream().map(CalendarHolidayItemDto::name).toList();
          payloads.put(
              cell.date().toString(),
              new CalendarDayModalPayload(cell.date().toString(), holidayNames, cell.entries()));
        }
      }
    }
    return payloads;
  }

  private static int entrySortRank(CalendarCellEntry entry) {
    if ("MILESTONE".equals(entry.entryType())) {
      return 0;
    }
    if (entry.overdue()) {
      return 1;
    }
    if ("DUE".equals(entry.entryType()) || "SINGLE".equals(entry.entryType())) {
      return 2;
    }
    return 3;
  }

  private CalendarResponseDto emptyCalendarResponse(String view) {
    LocalDate today = LocalDate.now(JST_ZONE);
    if ("week".equals(view)) {
      LocalDate start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
      LocalDate end = start.plusDays(6);
      return new CalendarResponseDto(
          "week",
          today,
          start,
          start.getYear(),
          start.getMonthValue(),
          start,
          end,
          start,
          end,
          0,
          500,
          false,
          List.of(),
          List.of(),
          List.of());
    }
    LocalDate first = today.withDayOfMonth(1);
    LocalDate last = first.with(TemporalAdjusters.lastDayOfMonth());
    LocalDate gridStart = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
    LocalDate gridEnd = last.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
    return new CalendarResponseDto(
        "month",
        today,
        first,
        first.getYear(),
        first.getMonthValue(),
        first,
        last,
        gridStart,
        gridEnd,
        0,
        500,
        false,
        List.of(),
        List.of(),
        List.of());
  }

  private Integer parseIntInRange(String raw, int min, int max) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      int value = Integer.parseInt(raw.trim());
      return (value >= min && value <= max) ? value : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private LocalDate parseLocalDate(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      LocalDate parsed = LocalDate.parse(raw.trim());
      return (parsed.getYear() >= MIN_YEAR && parsed.getYear() <= MAX_YEAR) ? parsed : null;
    } catch (DateTimeParseException ex) {
      return null;
    }
  }

  private Long parsePositiveLong(String raw) {
    try {
      long value = Long.parseLong(raw);
      return value > 0 ? value : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private String toSafeJson(Object data) {
    try {
      // HTML 内の <script type="application/json"> 埋め込み時の終了タグ誤解釈を防ぐ
      return objectMapper.writeValueAsString(data).replace("</", "<\\/");
    } catch (JsonProcessingException ex) {
      log.error("カレンダー詳細データの JSON シリアライズに失敗しました", ex);
      return "{}";
    }
  }

  /** カレンダー 1 日分セルの画面表示用ビューモデル。 */
  public record CalendarDayCell(
      LocalDate date,
      boolean inCurrentMonth,
      boolean today,
      boolean sunday,
      boolean saturday,
      List<CalendarHolidayItemDto> holidays,
      List<CalendarCellEntry> entries,
      List<CalendarCellEntry> visibleEntries,
      int overflowCount) {}

  /** カレンダー日付セル内に表示する 1 項目（チケットマーカーまたはマイルストーン）のビューモデル。 */
  public record CalendarCellEntry(
      String entryType,
      String label,
      String title,
      String url,
      boolean overdue,
      boolean closed,
      String projectName,
      String statusName,
      String assigneeName,
      Long sourceId) {}

  /** 密集日モーダル表示用の 1 日分詳細ペイロード。 */
  public record CalendarDayModalPayload(
      String date, List<String> holidays, List<CalendarCellEntry> entries) {}
}
