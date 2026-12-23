package org.parfait.prjmgr.backend.controller;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.dto.CalendarResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.CalendarService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** カレンダー画面描画用データを提供する REST API コントローラ。 */
@RestController
@RequestMapping("/api/calendar")
public class CalendarController {

  private final CalendarService calendarService;

  public CalendarController(CalendarService calendarService) {
    this.calendarService = calendarService;
  }

  /**
   * 指定された期間および検索条件に一致するカレンダー描画データ一式を取得します。
   *
   * @param view 表示モード（"month" または "week"、任意）
   * @param year 表示年（任意）
   * @param month 表示月（任意）
   * @param date 基準日（任意、ISO 日付 YYYY-MM-DD）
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
   * @param limit 表示上限件数（任意、既定・最大 500）
   * @param principal 認証済みユーザー情報
   * @return カレンダー描画データレスポンス
   */
  @GetMapping
  public ResponseEntity<CalendarResponse> getCalendar(
      @RequestParam(required = false) String view,
      @RequestParam(required = false) Integer year,
      @RequestParam(required = false) Integer month,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long statusId,
      @RequestParam(required = false) Boolean openOnly,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) Long assigneeGroupId,
      @RequestParam(required = false) Boolean unassigned,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) Integer limit,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        calendarService.getCalendarData(
            view,
            year,
            month,
            date,
            projectId,
            statusId,
            openOnly,
            trackerId,
            priorityId,
            assigneeId,
            assigneeGroupId,
            unassigned,
            versionId,
            keyword,
            limit,
            principal.getId()));
  }
}
