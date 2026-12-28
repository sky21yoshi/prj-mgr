package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.TimeEntryRequest;
import org.parfait.prjmgr.backend.dto.TimeEntryResponse;
import org.parfait.prjmgr.backend.dto.TimeSummaryResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.TimeEntryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 作業時間（工数）記録・集計用エンドポイント。 */
@RestController
@RequestMapping("/api/time-entries")
public class TimeEntryController {

  private static final Set<String> ALLOWED_SORT_PROPERTIES =
      Set.of(
          "id",
          "spentOn",
          "hours",
          "activityName",
          "createdAt",
          "updatedAt",
          "project.id",
          "issue.id");

  private final TimeEntryService timeEntryService;

  public TimeEntryController(TimeEntryService timeEntryService) {
    this.timeEntryService = timeEntryService;
  }

  /**
   * 指定された条件で作業時間（工数）記録一覧をページネーション付きで取得します。
   *
   * @param projectId プロジェクトID（任意）
   * @param issueId チケットID（任意）
   * @param userId ユーザーID（任意）
   * @param from 検索対象期間の開始日（任意）
   * @param to 検索対象期間の終了日（任意）
   * @param pageable ページネーション情報
   * @param principal 認証済みユーザー情報
   * @return 作業時間記録ページのレスポンス
   */
  @GetMapping
  public ResponseEntity<Page<TimeEntryResponse>> listTimeEntries(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long issueId,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @PageableDefault(size = 20) Pageable pageable,
      @AuthenticationPrincipal UserPrincipal principal) {
    Pageable safePageable =
        PageableUtils.clampAndValidateSort(pageable, 20, 500, ALLOWED_SORT_PROPERTIES);
    return ResponseEntity.ok(
        timeEntryService.searchTimeEntries(
            projectId, issueId, userId, from, to, principal.getId(), safePageable));
  }

  /**
   * 指定された条件で作業時間（工数）の集計結果を取得します。
   *
   * @param projectId プロジェクトID（任意）
   * @param issueId チケットID（任意）
   * @param userId ユーザーID（任意）
   * @param from 集計対象期間の開始日（任意）
   * @param to 集計対象期間の終了日（任意）
   * @param principal 認証済みユーザー情報
   * @return 作業時間集計結果のレスポンス
   */
  @GetMapping("/summary")
  public ResponseEntity<TimeSummaryResponse> summarizeTimeEntries(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long issueId,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        timeEntryService.summarizeTimeEntries(
            projectId, issueId, userId, from, to, principal.getId()));
  }

  /**
   * 新規作業時間（工数）記録を登録します。
   *
   * @param request 作業時間登録リクエスト
   * @param principal 認証済みユーザー情報
   * @return 登録された作業時間記録のレスポンス
   */
  @PostMapping
  public ResponseEntity<TimeEntryResponse> createTimeEntry(
      @Valid @RequestBody TimeEntryRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(timeEntryService.createTimeEntry(request, principal.getId()));
  }

  /**
   * 指定された作業時間（工数）記録を更新します。
   *
   * @param id 作業時間記録ID
   * @param request 作業時間更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新された作業時間記録のレスポンス
   */
  @PutMapping("/{id}")
  public ResponseEntity<TimeEntryResponse> updateTimeEntry(
      @PathVariable Long id,
      @Valid @RequestBody TimeEntryRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(timeEntryService.updateTimeEntry(id, request, principal.getId()));
  }

  /**
   * 指定された作業時間（工数）記録を削除します。
   *
   * @param id 作業時間記録ID
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteTimeEntry(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    timeEntryService.deleteTimeEntry(id, principal.getId());
    return ResponseEntity.noContent().build();
  }
}
