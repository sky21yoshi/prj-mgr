package org.parfait.prjmgr.backend.controller;

import java.time.LocalDate;
import java.util.List;
import org.parfait.prjmgr.backend.dto.ActivityResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.ActivityService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 活動（アクティビティ）タイムライン集約データを提供する REST API コントローラ。 */
@RestController
@RequestMapping("/api/activities")
public class ActivityController {

  private final ActivityService activityService;

  public ActivityController(ActivityService activityService) {
    this.activityService = activityService;
  }

  /**
   * 閲覧権限のあるプロジェクトの活動タイムラインを取得します。
   *
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param types イベント種別（複数指定可、未指定・空時は全 4 種別）
   * @param from 集計開始日（JST、任意）
   * @param to 集計終了日（JST、任意）
   * @param limit 最大取得件数（既定 100、最大 200）
   * @param principal 認証済みユーザー情報
   * @return 活動タイムライン集約レスポンス
   */
  @GetMapping
  public ResponseEntity<ActivityResponse> getActivities(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) List<String> types,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) Integer limit,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        activityService.getActivities(principal.getId(), projectId, types, from, to, limit));
  }
}
