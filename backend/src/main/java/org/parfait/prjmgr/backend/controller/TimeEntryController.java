package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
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

  private final TimeEntryService timeEntryService;

  public TimeEntryController(TimeEntryService timeEntryService) {
    this.timeEntryService = timeEntryService;
  }

  @GetMapping
  public ResponseEntity<Page<TimeEntryResponse>> listTimeEntries(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long issueId,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @PageableDefault(size = 20) Pageable pageable,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        timeEntryService.searchTimeEntries(
            projectId, issueId, userId, from, to, principal.getId(), pageable));
  }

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

  @PostMapping
  public ResponseEntity<TimeEntryResponse> createTimeEntry(
      @Valid @RequestBody TimeEntryRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(timeEntryService.createTimeEntry(request, principal.getId()));
  }

  @PutMapping("/{id}")
  public ResponseEntity<TimeEntryResponse> updateTimeEntry(
      @PathVariable Long id,
      @Valid @RequestBody TimeEntryRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(timeEntryService.updateTimeEntry(id, request, principal.getId()));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteTimeEntry(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    timeEntryService.deleteTimeEntry(id, principal.getId());
    return ResponseEntity.noContent().build();
  }
}
