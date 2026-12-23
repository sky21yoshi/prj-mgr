package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import org.parfait.prjmgr.backend.dto.KanbanMoveRequest;
import org.parfait.prjmgr.backend.dto.KanbanMoveResponse;
import org.parfait.prjmgr.backend.dto.KanbanResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.KanbanService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** カンバンボード描画用データ取得およびカード移動によるステータス更新を提供する REST API コントローラ。 */
@RestController
@RequestMapping("/api/kanban")
public class KanbanController {

  private final KanbanService kanbanService;

  public KanbanController(KanbanService kanbanService) {
    this.kanbanService = kanbanService;
  }

  /**
   * 指定された検索条件に一致するカンバンボードデータ一式を取得します。
   *
   * @param projectId プロジェクト ID（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassigned 個人・グループとも未割り当てのみ抽出する場合は true（任意）
   * @param versionId 対象バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param includeClosed クローズ済みステータス列を含める場合は true（既定 true）
   * @param limit 表示上限件数（任意、既定・最大 500）
   * @param principal 認証済みユーザー情報
   * @return カンバンボード描画データレスポンス
   */
  @GetMapping
  public ResponseEntity<KanbanResponse> getKanban(
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) Long trackerId,
      @RequestParam(required = false) Long priorityId,
      @RequestParam(required = false) Long assigneeId,
      @RequestParam(required = false) Long assigneeGroupId,
      @RequestParam(required = false) Boolean unassigned,
      @RequestParam(required = false) Long versionId,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) Boolean includeClosed,
      @RequestParam(required = false) Integer limit,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        kanbanService.getKanbanBoard(
            projectId,
            trackerId,
            priorityId,
            assigneeId,
            assigneeGroupId,
            unassigned,
            versionId,
            keyword,
            includeClosed,
            limit,
            principal.getId()));
  }

  /**
   * カンバンボードから指定チケットのステータスを移動（更新）します。
   *
   * @param issueId 対象チケット ID
   * @param request 移動先ステータス ID リクエスト
   * @param principal 認証済みユーザー情報
   * @return ステータス移動結果レスポンス
   */
  @PatchMapping("/issues/{issueId}/status")
  public ResponseEntity<KanbanMoveResponse> moveIssueStatus(
      @PathVariable Long issueId,
      @Valid @RequestBody KanbanMoveRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        kanbanService.moveIssueStatus(issueId, request.statusId(), principal.getId()));
  }
}
