package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.parfait.prjmgr.backend.dto.UserResponse;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ユーザーおよびグループ管理用エンドポイント。 */
@RestController
@RequestMapping("/api")
public class UserController {

  private final UserService userService;

  public UserController(UserService userService) {
    this.userService = userService;
  }

  @GetMapping("/users")
  public ResponseEntity<List<UserResponse>> listUsers() {
    return ResponseEntity.ok(userService.findAllUsers());
  }

  @GetMapping("/users/{id}")
  public ResponseEntity<UserResponse> getUser(@PathVariable Long id) {
    return ResponseEntity.ok(userService.findUser(id));
  }

  @GetMapping("/groups")
  public ResponseEntity<List<UserGroup>> listGroups() {
    return ResponseEntity.ok(userService.findAllGroups());
  }

  @PostMapping("/groups")
  public ResponseEntity<UserGroup> createGroup(
      @Valid @RequestBody GroupCreateRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(userService.createGroup(request.name(), request.description(), principal.getId()));
  }

  @PostMapping("/groups/{groupId}/members/{userId}")
  public ResponseEntity<Void> addGroupMember(
      @PathVariable Long groupId,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    userService.addUserToGroup(groupId, userId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /** グループ作成リクエスト DTO。 */
  public record GroupCreateRequest(
      @NotBlank(message = "グループ名は必須です") String name, String description) {}
}
