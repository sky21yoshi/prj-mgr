package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.parfait.prjmgr.backend.dto.ProjectRepositoryRequest;
import org.parfait.prjmgr.backend.dto.ProjectRepositoryResponse;
import org.parfait.prjmgr.backend.dto.RepositoryCommitResponse;
import org.parfait.prjmgr.backend.dto.RepositoryConnectionTestResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.ProjectRepositoryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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

/** GitHub リポジトリ連携設定・接続確認・コミット一覧参照用 REST API コントローラ。 */
@RestController
@RequestMapping("/api")
public class ProjectRepositoryController {

  private final ProjectRepositoryService projectRepositoryService;

  public ProjectRepositoryController(ProjectRepositoryService projectRepositoryService) {
    this.projectRepositoryService = projectRepositoryService;
  }

  /** 指定プロジェクトの GitHub リポジトリ連携設定を取得します。 */
  @GetMapping("/projects/{projectId}/repository")
  public ResponseEntity<ProjectRepositoryResponse> getRepository(
      @PathVariable Long projectId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectRepositoryService.getRepository(projectId, principal.getId()));
  }

  /** 指定プロジェクトの GitHub リポジトリ連携設定を登録または更新します。 */
  @PutMapping("/projects/{projectId}/repository")
  public ResponseEntity<ProjectRepositoryResponse> upsertRepository(
      @PathVariable Long projectId,
      @Valid @RequestBody ProjectRepositoryRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        projectRepositoryService.upsertRepository(projectId, request, principal.getId()));
  }

  /** 指定プロジェクトの GitHub リポジトリ連携設定を削除します。 */
  @DeleteMapping("/projects/{projectId}/repository")
  public ResponseEntity<Void> deleteRepository(
      @PathVariable Long projectId, @AuthenticationPrincipal UserPrincipal principal) {
    projectRepositoryService.deleteRepository(projectId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /** 登録済み GitHub リポジトリへの接続テストを実行します。 */
  @PostMapping("/projects/{projectId}/repository/test")
  public ResponseEntity<RepositoryConnectionTestResponse> testConnection(
      @PathVariable Long projectId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectRepositoryService.testConnection(projectId, principal.getId()));
  }

  /** 指定プロジェクトに取り込まれた GitHub コミット一覧をページング取得します。 */
  @GetMapping("/projects/{projectId}/repository/commits")
  public ResponseEntity<Page<RepositoryCommitResponse>> listCommits(
      @PathVariable Long projectId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @AuthenticationPrincipal UserPrincipal principal) {
    int safePage = Math.max(page, 0);
    int safeSize = Math.max(1, Math.min(size, 100));
    return ResponseEntity.ok(
        projectRepositoryService.listCommits(
            projectId, principal.getId(), PageRequest.of(safePage, safeSize)));
  }

  /** 指定チケットに紐づく関連コミット一覧を取得します。 */
  @GetMapping("/issues/{issueId}/commits")
  public ResponseEntity<List<RepositoryCommitResponse>> listIssueCommits(
      @PathVariable Long issueId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectRepositoryService.listIssueCommits(issueId, principal.getId()));
  }
}
