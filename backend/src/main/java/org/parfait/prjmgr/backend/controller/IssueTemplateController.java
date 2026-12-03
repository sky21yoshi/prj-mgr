package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.parfait.prjmgr.backend.dto.BulkIssueCreateRequest;
import org.parfait.prjmgr.backend.dto.BulkIssueCreateResponse;
import org.parfait.prjmgr.backend.dto.IssueTemplateRequest;
import org.parfait.prjmgr.backend.dto.IssueTemplateResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.IssueTemplateService;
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

/** チケットテンプレート管理およびテンプレートからの一括チケット起票 REST API コントローラ。 */
@RestController
@RequestMapping("/api/issue-templates")
public class IssueTemplateController {

  private final IssueTemplateService templateService;

  public IssueTemplateController(IssueTemplateService templateService) {
    this.templateService = templateService;
  }

  /**
   * 閲覧権限に応じたチケットテンプレート一覧を取得します。
   *
   * @param projectId プロジェクト ID（任意）
   * @param activeOnly 有効なもののみ取得する場合は {@code true}
   * @param principal 認証済みユーザー情報
   * @return テンプレート一覧
   */
  @GetMapping
  public ResponseEntity<List<IssueTemplateResponse>> listTemplates(
      @RequestParam(required = false) Long projectId,
      @RequestParam(defaultValue = "false") boolean activeOnly,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        templateService.listTemplates(projectId, activeOnly, principal.getId()));
  }

  /**
   * 指定 ID のチケットテンプレート詳細を取得します。
   *
   * @param id テンプレート ID
   * @param principal 認証済みユーザー情報
   * @return テンプレート詳細
   */
  @GetMapping("/{id}")
  public ResponseEntity<IssueTemplateResponse> getTemplate(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(templateService.findTemplate(id, principal.getId()));
  }

  /**
   * 新しいチケットテンプレートを登録します。
   *
   * @param request 作成リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成されたテンプレート
   */
  @PostMapping
  public ResponseEntity<IssueTemplateResponse> createTemplate(
      @Valid @RequestBody IssueTemplateRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(templateService.createTemplate(request, principal.getId()));
  }

  /**
   * 既存のチケットテンプレートを更新します。
   *
   * @param id テンプレート ID
   * @param request 更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新後のテンプレート
   */
  @PutMapping("/{id}")
  public ResponseEntity<IssueTemplateResponse> updateTemplate(
      @PathVariable Long id,
      @Valid @RequestBody IssueTemplateRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(templateService.updateTemplate(id, request, principal.getId()));
  }

  /**
   * 指定されたチケットテンプレートを削除します。
   *
   * @param id テンプレート ID
   * @param principal 認証済みユーザー情報
   * @return 204 No Content
   */
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteTemplate(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    templateService.deleteTemplate(id, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * テンプレート内の全明細から複数チケットを一括起票します。
   *
   * @param id テンプレート ID
   * @param request 一括起票リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成されたチケット一覧と件数
   */
  @PostMapping("/{id}/bulk-create")
  public ResponseEntity<BulkIssueCreateResponse> bulkCreate(
      @PathVariable Long id,
      @Valid @RequestBody BulkIssueCreateRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(templateService.bulkCreateIssues(id, request, principal.getId()));
  }
}
