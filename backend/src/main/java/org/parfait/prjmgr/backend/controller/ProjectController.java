package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.parfait.prjmgr.backend.dto.ProjectMemberRequest;
import org.parfait.prjmgr.backend.dto.ProjectMemberResponse;
import org.parfait.prjmgr.backend.dto.ProjectRequest;
import org.parfait.prjmgr.backend.dto.ProjectResponse;
import org.parfait.prjmgr.backend.dto.VersionRequest;
import org.parfait.prjmgr.backend.dto.VersionResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.ProjectService;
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
import org.springframework.web.bind.annotation.RestController;

/** プロジェクト・メンバー・バージョン管理用エンドポイント。 */
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

  private final ProjectService projectService;

  public ProjectController(ProjectService projectService) {
    this.projectService = projectService;
  }

  @GetMapping
  public ResponseEntity<List<ProjectResponse>> listProjects(
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.findAllProjects(principal.getId()));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ProjectResponse> getProject(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.findProject(id, principal.getId()));
  }

  @PostMapping
  public ResponseEntity<ProjectResponse> createProject(
      @Valid @RequestBody ProjectRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(projectService.createProject(request, principal.getId()));
  }

  @PutMapping("/{id}")
  public ResponseEntity<ProjectResponse> updateProject(
      @PathVariable Long id,
      @Valid @RequestBody ProjectRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.updateProject(id, request, principal.getId()));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteProject(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    projectService.deleteProject(id, principal.getId());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{projectId}/members")
  public ResponseEntity<List<ProjectMemberResponse>> listMembers(
      @PathVariable Long projectId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.findMembers(projectId, principal.getId()));
  }

  @PutMapping("/{projectId}/members")
  public ResponseEntity<ProjectMemberResponse> upsertMember(
      @PathVariable Long projectId,
      @Valid @RequestBody ProjectMemberRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.upsertMember(projectId, request, principal.getId()));
  }

  @DeleteMapping("/{projectId}/members/{userId}")
  public ResponseEntity<Void> removeMember(
      @PathVariable Long projectId,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    projectService.removeMember(projectId, userId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{projectId}/versions")
  public ResponseEntity<List<VersionResponse>> listVersions(
      @PathVariable Long projectId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(projectService.findVersions(projectId, principal.getId()));
  }

  @PostMapping("/{projectId}/versions")
  public ResponseEntity<VersionResponse> createVersion(
      @PathVariable Long projectId,
      @Valid @RequestBody VersionRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(projectService.createVersion(projectId, request, principal.getId()));
  }

  @PutMapping("/{projectId}/versions/{versionId}")
  public ResponseEntity<VersionResponse> updateVersion(
      @PathVariable Long projectId,
      @PathVariable Long versionId,
      @Valid @RequestBody VersionRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        projectService.updateVersion(projectId, versionId, request, principal.getId()));
  }
}
