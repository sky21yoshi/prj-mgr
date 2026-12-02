package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.parfait.prjmgr.backend.dto.IssueJournalRequest;
import org.parfait.prjmgr.backend.dto.IssueJournalResponse;
import org.parfait.prjmgr.backend.dto.IssueRelationRequest;
import org.parfait.prjmgr.backend.dto.IssueRelationResponse;
import org.parfait.prjmgr.backend.dto.IssueRequest;
import org.parfait.prjmgr.backend.dto.IssueResponse;
import org.parfait.prjmgr.backend.dto.IssueWatcherResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.IssueService;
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

/** チケット・履歴・関連・ウォッチャー管理用エンドポイント。 */
@RestController
@RequestMapping("/api/issues")
public class IssueController {

  private final IssueService issueService;

  public IssueController(IssueService issueService) {
    this.issueService = issueService;
  }

  @GetMapping
  public ResponseEntity<Page<IssueResponse>> listIssues(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long statusId,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) String keyword,
      @PageableDefault(size = 20) Pageable pageable,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        issueService.searchIssues(
            projectId,
            statusId,
            trackerId,
            priorityId,
            assigneeId,
            versionId,
            keyword,
            principal.getId(),
            pageable));
  }

  @GetMapping("/{id}")
  public ResponseEntity<IssueResponse> getIssue(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.findIssue(id, principal.getId()));
  }

  @PostMapping
  public ResponseEntity<IssueResponse> createIssue(
      @Valid @RequestBody IssueRequest request, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(issueService.createIssue(request, principal.getId()));
  }

  @PutMapping("/{id}")
  public ResponseEntity<IssueResponse> updateIssue(
      @PathVariable Long id,
      @Valid @RequestBody IssueRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.updateIssue(id, request, principal.getId()));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteIssue(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    issueService.deleteIssue(id, principal.getId());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{id}/journals")
  public ResponseEntity<List<IssueJournalResponse>> listJournals(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.findJournals(id, principal.getId()));
  }

  @PostMapping("/{id}/journals")
  public ResponseEntity<IssueJournalResponse> addComment(
      @PathVariable Long id,
      @Valid @RequestBody IssueJournalRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(issueService.addComment(id, request, principal.getId()));
  }

  @GetMapping("/{id}/relations")
  public ResponseEntity<List<IssueRelationResponse>> listRelations(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.findRelations(id, principal.getId()));
  }

  @PostMapping("/{id}/relations")
  public ResponseEntity<IssueRelationResponse> addRelation(
      @PathVariable Long id,
      @Valid @RequestBody IssueRelationRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(issueService.addRelation(id, request, principal.getId()));
  }

  @DeleteMapping("/{id}/relations/{relationId}")
  public ResponseEntity<Void> deleteRelation(
      @PathVariable Long id,
      @PathVariable Long relationId,
      @AuthenticationPrincipal UserPrincipal principal) {
    issueService.deleteRelation(id, relationId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{id}/watchers")
  public ResponseEntity<List<IssueWatcherResponse>> listWatchers(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.findWatchers(id, principal.getId()));
  }

  @PostMapping("/{id}/watchers/{userId}")
  public ResponseEntity<IssueWatcherResponse> addWatcher(
      @PathVariable Long id,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(issueService.addWatcher(id, userId, principal.getId()));
  }

  @DeleteMapping("/{id}/watchers/{userId}")
  public ResponseEntity<Void> removeWatcher(
      @PathVariable Long id,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    issueService.removeWatcher(id, userId, principal.getId());
    return ResponseEntity.noContent().build();
  }
}
