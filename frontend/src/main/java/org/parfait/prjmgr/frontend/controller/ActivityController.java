package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 活動（アクティビティ）タイムライン画面を担当するコントローラ。 */
@Controller
@RequestMapping("/activities")
public class ActivityController {

  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");
  private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public ActivityController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * 活動タイムライン画面を表示します。
   *
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param types イベント種別一覧（複数指定可）
   * @param from 集計開始日（任意）
   * @param to 集計終了日（任意）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return 活動タイムライン画面テンプレート名
   */
  @GetMapping
  public String index(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) List<String> types,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      HttpSession session,
      Model model) {
    String token = sessionAuthHelper.requireToken(session);
    List<ProjectDto> projects = apiClient.listProjects(token);
    ActivityResponseDto activity = apiClient.getActivities(token, projectId, types, from, to, null);

    // JST 日付ごとにグルーピング
    Map<LocalDate, List<ActivityItemDto>> groupedByDate = new LinkedHashMap<>();
    Map<String, String> formattedTimes = new LinkedHashMap<>();
    if (activity != null && activity.items() != null) {
      for (ActivityItemDto item : activity.items()) {
        groupedByDate.computeIfAbsent(item.occurredDate(), k -> new ArrayList<>()).add(item);
        String key = item.eventType() + ":" + item.sourceId();
        formattedTimes.put(
            key,
            item.occurredAt() != null
                ? item.occurredAt().atZoneSameInstant(JST_ZONE).format(TIME_FMT)
                : "--:--");
      }
    }

    LocalDate fromDate =
        activity != null ? activity.fromDate() : LocalDate.now(JST_ZONE).minusDays(29);
    LocalDate toDate = activity != null ? activity.toDate() : LocalDate.now(JST_ZONE);

    model.addAttribute("projects", projects);
    model.addAttribute("activity", activity);
    model.addAttribute("groupedByDate", groupedByDate);
    model.addAttribute("formattedTimes", formattedTimes);
    model.addAttribute("selectedProjectId", projectId);
    model.addAttribute(
        "selectedTypes",
        activity != null && activity.selectedTypes() != null
            ? activity.selectedTypes()
            : List.of());
    model.addAttribute("fromDate", fromDate);
    model.addAttribute("toDate", toDate);
    model.addAttribute("prevFrom", fromDate.minusDays(30));
    model.addAttribute("prevTo", toDate.minusDays(30));
    model.addAttribute("nextFrom", fromDate.plusDays(30));
    model.addAttribute("nextTo", toDate.plusDays(30));
    return "activities/index";
  }
}
