package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.parfait.prjmgr.backend.dto.ProjectMemberRequest;
import org.parfait.prjmgr.backend.dto.ProjectMemberResponse;
import org.parfait.prjmgr.backend.dto.ProjectRequest;
import org.parfait.prjmgr.backend.dto.ProjectResponse;
import org.parfait.prjmgr.backend.dto.VersionRequest;
import org.parfait.prjmgr.backend.dto.VersionResponse;
import org.parfait.prjmgr.backend.dto.VersionStatusUpdateRequest;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.ProjectService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** プロジェクト・メンバー・バージョン管理用エンドポイント。 */
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

  private final ProjectService projectService;

  public ProjectController(ProjectService projectService) {
    this.projectService = projectService;
  }

  /**
   * 認証済みユーザーが閲覧可能なプロジェクト一覧を取得します。
   *
   * @param principal 認証済みユーザー情報
   * @return プロジェクト一覧のレスポンス
   */
  @GetMapping
  public ResponseEntity<List<ProjectResponse>> listProjects(
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.findAllProjects(principal.getId()));
  }

  /**
   * 指定されたIDのプロジェクト詳細を取得します。
   *
   * @param id プロジェクトID
   * @param principal 認証済みユーザー情報
   * @return プロジェクト詳細情報のレスポンス
   */
  @GetMapping("/{id}")
  public ResponseEntity<ProjectResponse> getProject(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.findProject(id, principal.getId()));
  }

  /**
   * 新規プロジェクトを作成します。
   *
   * @param request プロジェクト作成リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成されたプロジェクト情報のレスポンス
   */
  @PostMapping
  public ResponseEntity<ProjectResponse> createProject(
      @Valid @RequestBody ProjectRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(projectService.createProject(request, principal.getId()));
  }

  /**
   * 指定されたプロジェクトを更新します。
   *
   * @param id プロジェクトID
   * @param request プロジェクト更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新されたプロジェクト情報のレスポンス
   */
  @PutMapping("/{id}")
  public ResponseEntity<ProjectResponse> updateProject(
      @PathVariable Long id,
      @Valid @RequestBody ProjectRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.updateProject(id, request, principal.getId()));
  }

  /**
   * 指定されたプロジェクトを削除します。
   *
   * @param id プロジェクトID
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteProject(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    projectService.deleteProject(id, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * 指定されたプロジェクトのメンバー一覧を取得します。
   *
   * @param projectId プロジェクトID
   * @param principal 認証済みユーザー情報
   * @return プロジェクトメンバー一覧のレスポンス
   */
  @GetMapping("/{projectId}/members")
  public ResponseEntity<List<ProjectMemberResponse>> listMembers(
      @PathVariable Long projectId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.findMembers(projectId, principal.getId()));
  }

  /**
   * 指定されたプロジェクトにメンバーを追加またはロールを更新します。
   *
   * @param projectId プロジェクトID
   * @param request プロジェクトメンバー登録・更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 登録または更新されたメンバー情報のレスポンス
   */
  @PutMapping("/{projectId}/members")
  public ResponseEntity<ProjectMemberResponse> upsertMember(
      @PathVariable Long projectId,
      @Valid @RequestBody ProjectMemberRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.upsertMember(projectId, request, principal.getId()));
  }

  /**
   * 指定されたプロジェクトからメンバーを削除します。
   *
   * @param projectId プロジェクトID
   * @param userId 削除するユーザーID
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/{projectId}/members/{userId}")
  public ResponseEntity<Void> removeMember(
      @PathVariable Long projectId,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    projectService.removeMember(projectId, userId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * 指定されたプロジェクトのバージョン一覧を取得します。
   *
   * @param projectId プロジェクトID
   * @param principal 認証済みユーザー情報
   * @return バージョン一覧のレスポンス
   */
  @GetMapping("/{projectId}/versions")
  public ResponseEntity<List<VersionResponse>> listVersions(
      @PathVariable Long projectId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.findVersions(projectId, principal.getId()));
  }

  /**
   * 指定されたプロジェクトに新規バージョンを作成します。
   *
   * @param projectId プロジェクトID
   * @param request バージョン作成リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成されたバージョン情報のレスポンス
   */
  @PostMapping("/{projectId}/versions")
  public ResponseEntity<VersionResponse> createVersion(
      @PathVariable Long projectId,
      @Valid @RequestBody VersionRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(projectService.createVersion(projectId, request, principal.getId()));
  }

  /**
   * 指定されたバージョンを更新します。
   *
   * @param projectId プロジェクトID
   * @param versionId バージョンID
   * @param request バージョン更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新されたバージョン情報のレスポンス
   */
  @PutMapping("/{projectId}/versions/{versionId}")
  public ResponseEntity<VersionResponse> updateVersion(
      @PathVariable Long projectId,
      @PathVariable Long versionId,
      @Valid @RequestBody VersionRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        projectService.updateVersion(projectId, versionId, request, principal.getId()));
  }

  /**
   * 指定されたバージョンのステータスのみを更新します。
   *
   * @param projectId プロジェクトID
   * @param versionId バージョンID
   * @param request ステータス更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新されたバージョン情報のレスポンス
   */
  @PatchMapping("/{projectId}/versions/{versionId}/status")
  public ResponseEntity<VersionResponse> updateVersionStatus(
      @PathVariable Long projectId,
      @PathVariable Long versionId,
      @Valid @RequestBody VersionStatusUpdateRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        projectService.updateVersionStatus(
            projectId, versionId, request.status(), principal.getId()));
  }
}
