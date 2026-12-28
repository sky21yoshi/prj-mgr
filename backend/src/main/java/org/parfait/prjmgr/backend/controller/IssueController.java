package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.IssueBulkEditRequest;
import org.parfait.prjmgr.backend.dto.IssueBulkEditResponse;
import org.parfait.prjmgr.backend.dto.IssueCsvImportRequest;
import org.parfait.prjmgr.backend.dto.IssueCsvImportResponse;
import org.parfait.prjmgr.backend.dto.IssueExportRequest;
import org.parfait.prjmgr.backend.dto.IssueExportRowResponse;
import org.parfait.prjmgr.backend.dto.IssueJournalRequest;
import org.parfait.prjmgr.backend.dto.IssueJournalResponse;
import org.parfait.prjmgr.backend.dto.IssueRelationRequest;
import org.parfait.prjmgr.backend.dto.IssueRelationResponse;
import org.parfait.prjmgr.backend.dto.IssueRequest;
import org.parfait.prjmgr.backend.dto.IssueResponse;
import org.parfait.prjmgr.backend.dto.IssueWatcherResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.IssueBulkCsvService;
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

  private static final Set<String> ALLOWED_SORT_PROPERTIES =
      Set.of(
          "id",
          "subject",
          "createdAt",
          "updatedAt",
          "startDate",
          "dueDate",
          "actualStartDate",
          "actualEndDate",
          "estimatedHours",
          "doneRatio",
          "project.id",
          "project.name",
          "tracker.id",
          "tracker.displayOrder",
          "status.id",
          "status.displayOrder",
          "priority.id",
          "priority.displayOrder",
          "version.id",
          "version.dueDate");

  private final IssueService issueService;
  private final IssueBulkCsvService issueBulkCsvService;

  public IssueController(IssueService issueService, IssueBulkCsvService issueBulkCsvService) {
    this.issueService = issueService;
    this.issueBulkCsvService = issueBulkCsvService;
  }

  /**
   * 指定された検索条件に一致するチケット一覧をページネーション付きで取得します。
   *
   * @param projectId プロジェクトID（任意）
   * @param statusId ステータスID（任意）
   * @param openOnly 未クローズのチケットのみ抽出する場合は true（任意）
   * @param trackerId トラッカーID（任意）
   * @param priorityId 優先度ID（任意）
   * @param assigneeId 担当者ユーザーID（任意）
   * @param assigneeGroupId 担当グループID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param unassigned 個人・グループいずれも未割り当てのみ抽出する場合は true（任意）
   * @param versionId バージョンID（任意）
   * @param keyword 検索キーワード（任意）
   * @param hierarchical 親子階層順で並べ替える場合は true（任意、既定 false）
   * @param pageable ページネーション情報
   * @param principal 認証済みユーザー情報
   * @return チケット一覧ページのレスポンス
   */
  @GetMapping
  public ResponseEntity<Page<IssueResponse>> listIssues(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long statusId,
      @RequestParam(required = false) Boolean openOnly,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) Long assigneeGroupId,
      @RequestParam(required = false) Boolean unassignedGroup,
      @RequestParam(required = false) Boolean unassigned,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) Boolean hierarchical,
      @PageableDefault(size = 20) Pageable pageable,
      @AuthenticationPrincipal UserPrincipal principal) {
    Pageable safePageable =
        PageableUtils.clampAndValidateSort(pageable, 20, 500, ALLOWED_SORT_PROPERTIES);
    return ResponseEntity.ok(
        issueService.searchIssues(
            projectId,
            statusId,
            openOnly,
            trackerId,
            priorityId,
            assigneeId,
            assigneeGroupId,
            unassignedGroup,
            unassigned,
            versionId,
            keyword,
            hierarchical,
            principal.getId(),
            safePageable));
  }

  /**
   * 複数チケット ID を一括取得します（一括編集画面向け、最大 500 件）。
   *
   * @param ids 取得対象のチケット ID リスト
   * @param principal 認証済みユーザー情報
   * @return 閲覧権限のあるチケット一覧
   */
  @PostMapping("/batch-get")
  public ResponseEntity<List<IssueResponse>> batchGetIssues(
      @RequestBody List<Long> ids, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.getIssuesByIds(ids, principal.getId()));
  }

  /**
   * 選択された複数チケットを一括更新します。
   *
   * @param request 一括編集リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新件数および更新後チケット一覧のレスポンス
   */
  @PostMapping("/bulk-edit")
  public ResponseEntity<IssueBulkEditResponse> bulkEditIssues(
      @Valid @RequestBody IssueBulkEditRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueBulkCsvService.bulkEditIssues(request, principal.getId()));
  }

  /**
   * 選択された複数チケットの CSV エクスポート用データを取得します。
   *
   * @param request エクスポートリクエスト
   * @param principal 認証済みユーザー情報
   * @return エクスポート用行データ一覧のレスポンス
   */
  @PostMapping("/export")
  public ResponseEntity<List<IssueExportRowResponse>> exportIssues(
      @Valid @RequestBody IssueExportRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueBulkCsvService.exportIssues(request, principal.getId()));
  }

  /**
   * CSV インポートデータからチケットを一括作成・更新します。
   *
   * @param request CSV インポートリクエスト
   * @param principal 認証済みユーザー情報
   * @return 取り込み結果のレスポンス
   */
  @PostMapping("/import")
  public ResponseEntity<IssueCsvImportResponse> importIssues(
      @Valid @RequestBody IssueCsvImportRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueBulkCsvService.importIssues(request, principal.getId()));
  }

  /**
   * 指定されたIDのチケット詳細を取得します。
   *
   * @param id チケットID
   * @param principal 認証済みユーザー情報
   * @return チケット詳細情報のレスポンス
   */
  @GetMapping("/{id}")
  public ResponseEntity<IssueResponse> getIssue(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.findIssue(id, principal.getId()));
  }

  /**
   * 新規チケットを作成します。
   *
   * @param request チケット作成リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成されたチケット情報のレスポンス
   */
  @PostMapping
  public ResponseEntity<IssueResponse> createIssue(
      @Valid @RequestBody IssueRequest request, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(issueService.createIssue(request, principal.getId()));
  }

  /**
   * 指定されたチケットを更新します。
   *
   * @param id チケットID
   * @param request チケット更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新されたチケット情報のレスポンス
   */
  @PutMapping("/{id}")
  public ResponseEntity<IssueResponse> updateIssue(
      @PathVariable Long id,
      @Valid @RequestBody IssueRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.updateIssue(id, request, principal.getId()));
  }

  /**
   * 指定されたチケットを削除します。
   *
   * @param id チケットID
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteIssue(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    issueService.deleteIssue(id, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * 指定されたチケットの変更履歴およびコメント一覧を取得します。
   *
   * @param id チケットID
   * @param principal 認証済みユーザー情報
   * @return 履歴・コメント一覧のレスポンス
   */
  @GetMapping("/{id}/journals")
  public ResponseEntity<List<IssueJournalResponse>> listJournals(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.findJournals(id, principal.getId()));
  }

  /**
   * 指定されたチケットにコメントを追加します。
   *
   * @param id チケットID
   * @param request コメント追加リクエスト
   * @param principal 認証済みユーザー情報
   * @return 追加されたコメント情報のレスポンス
   */
  @PostMapping("/{id}/journals")
  public ResponseEntity<IssueJournalResponse> addComment(
      @PathVariable Long id,
      @Valid @RequestBody IssueJournalRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(issueService.addComment(id, request, principal.getId()));
  }

  /**
   * 指定されたチケットの投稿済みコメントを編集します。
   *
   * @param id チケットID
   * @param journalId 履歴（コメント）ID
   * @param request コメント更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新されたコメント情報のレスポンス
   */
  @PutMapping("/{id}/journals/{journalId}")
  public ResponseEntity<IssueJournalResponse> updateJournal(
      @PathVariable Long id,
      @PathVariable Long journalId,
      @Valid @RequestBody IssueJournalRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.updateJournal(id, journalId, request, principal.getId()));
  }

  /**
   * 指定されたチケットの投稿済みコメントを削除します。
   *
   * @param id チケットID
   * @param journalId 履歴（コメント）ID
   * @param principal 認証済みユーザー情報
   * @return コンテンツなしの成功レスポンス
   */
  @DeleteMapping("/{id}/journals/{journalId}")
  public ResponseEntity<Void> deleteJournal(
      @PathVariable Long id,
      @PathVariable Long journalId,
      @AuthenticationPrincipal UserPrincipal principal) {
    issueService.deleteJournal(id, journalId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * 指定されたチケットの関連チケット一覧を取得します。
   *
   * @param id チケットID
   * @param principal 認証済みユーザー情報
   * @return 関連チケット一覧のレスポンス
   */
  @GetMapping("/{id}/relations")
  public ResponseEntity<List<IssueRelationResponse>> listRelations(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.findRelations(id, principal.getId()));
  }

  /**
   * 指定されたチケットに関連チケットを追加します。
   *
   * @param id チケットID
   * @param request チケット関連付けリクエスト
   * @param principal 認証済みユーザー情報
   * @return 登録された関連情報のレスポンス
   */
  @PostMapping("/{id}/relations")
  public ResponseEntity<IssueRelationResponse> addRelation(
      @PathVariable Long id,
      @Valid @RequestBody IssueRelationRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(issueService.addRelation(id, request, principal.getId()));
  }

  /**
   * 指定されたチケット関連を削除します。
   *
   * @param id チケットID
   * @param relationId 関連ID
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/{id}/relations/{relationId}")
  public ResponseEntity<Void> deleteRelation(
      @PathVariable Long id,
      @PathVariable Long relationId,
      @AuthenticationPrincipal UserPrincipal principal) {
    issueService.deleteRelation(id, relationId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * 指定されたチケットのウォッチャー一覧を取得します。
   *
   * @param id チケットID
   * @param principal 認証済みユーザー情報
   * @return ウォッチャー一覧のレスポンス
   */
  @GetMapping("/{id}/watchers")
  public ResponseEntity<List<IssueWatcherResponse>> listWatchers(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueService.findWatchers(id, principal.getId()));
  }

  /**
   * 指定されたチケットにウォッチャーを追加します。
   *
   * @param id チケットID
   * @param userId 追加するユーザーID
   * @param principal 認証済みユーザー情報
   * @return 登録されたウォッチャー情報のレスポンス
   */
  @PostMapping("/{id}/watchers/{userId}")
  public ResponseEntity<IssueWatcherResponse> addWatcher(
      @PathVariable Long id,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(issueService.addWatcher(id, userId, principal.getId()));
  }

  /**
   * 指定されたチケットからウォッチャーを削除します。
   *
   * @param id チケットID
   * @param userId 削除するユーザーID
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/{id}/watchers/{userId}")
  public ResponseEntity<Void> removeWatcher(
      @PathVariable Long id,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    issueService.removeWatcher(id, userId, principal.getId());
    return ResponseEntity.noContent().build();
  }
}
