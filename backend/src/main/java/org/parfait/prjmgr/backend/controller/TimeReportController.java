package org.parfait.prjmgr.backend.controller;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.dto.TimeBudgetReportResponse;
import org.parfait.prjmgr.backend.dto.TimeReportSummaryResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.TimeReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 多軸工数集計・期間推移および予実比較レポート API コントローラ。 */
@RestController
@RequestMapping("/api/time-entries/report")
public class TimeReportController {

  private final TimeReportService timeReportService;

  public TimeReportController(TimeReportService timeReportService) {
    this.timeReportService = timeReportService;
  }

  /**
   * 多軸工数集計および期間推移レポートを取得します。
   *
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param userId 絞り込み対象作業者 ID（任意）
   * @param activityName 絞り込み対象作業分類（任意）
   * @param from 集計開始日（任意、未指定時は JST 当月 1 日）
   * @param to 集計終了日（任意、未指定時は JST 当月末日）
   * @param groupBy 集計軸（PROJECT / USER / ACTIVITY / TRACKER）
   * @param granularity 期間粒度（MONTHLY / WEEKLY / DAILY）
   * @param principal 認証済みユーザー情報
   * @return 多軸集計レポートレスポンス
   */
  @GetMapping("/summary")
  public ResponseEntity<TimeReportSummaryResponse> getSummary(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) String activityName,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "PROJECT") String groupBy,
      @RequestParam(defaultValue = "MONTHLY") String granularity,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        timeReportService.getSummary(
            principal.getId(), projectId, userId, activityName, from, to, groupBy, granularity));
  }

  /**
   * 予定工数と累計実績工数の予実比較レポートを取得します。
   *
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param versionId 絞り込み対象バージョン ID（任意）
   * @param overrunOnly 予定工数超過チケットのみ抽出するか
   * @param includeClosed クローズ済みチケットを含むか
   * @param principal 認証済みユーザー情報
   * @return 予実比較レポートレスポンス
   */
  @GetMapping("/budget")
  public ResponseEntity<TimeBudgetReportResponse> getBudgetReport(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long versionId,
      @RequestParam(defaultValue = "false") boolean overrunOnly,
      @RequestParam(defaultValue = "true") boolean includeClosed,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        timeReportService.getBudgetReport(
            principal.getId(), projectId, versionId, overrunOnly, includeClosed));
  }
}
