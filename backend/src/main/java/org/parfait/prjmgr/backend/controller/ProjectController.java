package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.parfait.prjmgr.backend.dto.ProjectMemberRequest;
import org.parfait.prjmgr.backend.dto.ProjectMemberResponse;
import org.parfait.prjmgr.backend.dto.ProjectRequest;
import org.parfait.prjmgr.backend.dto.ProjectResponse;
import org.parfait.prjmgr.backend.dto.VersionRequest;
import org.parfait.prjmgr.backend.dto.VersionResponse;
import org.parfait.prjmgr.backend.service.ProjectService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
  public ResponseEntity<List<ProjectResponse>> listProjects() {
    return ResponseEntity.ok(projectService.findAllProjects());
  }

  @GetMapping("/{id}")
  public ResponseEntity<ProjectResponse> getProject(@PathVariable Long id) {
    return ResponseEntity.ok(projectService.findProject(id));
  }

  @PostMapping
  public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody ProjectRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(projectService.createProject(request));
  }

  @PutMapping("/{id}")
  public ResponseEntity<ProjectResponse> updateProject(
      @PathVariable Long id, @Valid @RequestBody ProjectRequest request) {
    return ResponseEntity.ok(projectService.updateProject(id, request));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteProject(@PathVariable Long id) {
    projectService.deleteProject(id);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{projectId}/members")
  public ResponseEntity<List<ProjectMemberResponse>> listMembers(@PathVariable Long projectId) {
    return ResponseEntity.ok(projectService.findMembers(projectId));
  }

  @PutMapping("/{projectId}/members")
  public ResponseEntity<ProjectMemberResponse> upsertMember(
      @PathVariable Long projectId, @Valid @RequestBody ProjectMemberRequest request) {
    return ResponseEntity.ok(projectService.upsertMember(projectId, request));
  }

  @DeleteMapping("/{projectId}/members/{userId}")
  public ResponseEntity<Void> removeMember(
      @PathVariable Long projectId, @PathVariable Long userId) {
    projectService.removeMember(projectId, userId);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{projectId}/versions")
  public ResponseEntity<List<VersionResponse>> listVersions(@PathVariable Long projectId) {
    return ResponseEntity.ok(projectService.findVersions(projectId));
  }

  @PostMapping("/{projectId}/versions")
  public ResponseEntity<VersionResponse> createVersion(
      @PathVariable Long projectId, @Valid @RequestBody VersionRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(projectService.createVersion(projectId, request));
  }

  @PutMapping("/{projectId}/versions/{versionId}")
  public ResponseEntity<VersionResponse> updateVersion(
      @PathVariable Long projectId,
      @PathVariable Long versionId,
      @Valid @RequestBody VersionRequest request) {
    return ResponseEntity.ok(projectService.updateVersion(projectId, versionId, request));
  }
}
