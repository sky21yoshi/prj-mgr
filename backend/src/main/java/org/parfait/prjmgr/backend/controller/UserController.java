package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.parfait.prjmgr.backend.dto.AddProjectRoleRequest;
import org.parfait.prjmgr.backend.dto.ChangePasswordRequest;
import org.parfait.prjmgr.backend.dto.PasswordResetResponse;
import org.parfait.prjmgr.backend.dto.UpdateProfileRequest;
import org.parfait.prjmgr.backend.dto.UserGroupResponse;
import org.parfait.prjmgr.backend.dto.UserProfileResponse;
import org.parfait.prjmgr.backend.dto.UserProfileResponse.ProjectRoleSummary;
import org.parfait.prjmgr.backend.dto.UserResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.UserService;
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

/** ユーザーおよびグループ管理用エンドポイント。 */
@RestController
@RequestMapping("/api")
public class UserController {

  private final UserService userService;

  public UserController(UserService userService) {
    this.userService = userService;
  }

  /**
   * ログイン中ユーザー自身のプロフィールおよび参加プロジェクトのロール情報を取得します。
   *
   * @param principal 認証済みユーザー情報
   * @return プロフィール統合レスポンス
   */
  @GetMapping("/users/me/profile")
  public ResponseEntity<UserProfileResponse> getMyProfile(
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(userService.getUserProfile(principal.getId()));
  }

  /**
   * ログイン中ユーザー自身の基本情報およびシステム権限（降格のみ）を更新します。
   *
   * @param request プロフィール更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新後のユーザー情報
   */
  @PutMapping("/users/me")
  public ResponseEntity<UserResponse> updateMyProfile(
      @Valid @RequestBody UpdateProfileRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(userService.updateProfile(principal.getId(), request));
  }

  /**
   * ログイン中ユーザー自身のパスワードを変更します。
   *
   * @param request パスワード変更リクエスト
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @PutMapping("/users/me/password")
  public ResponseEntity<Void> changeMyPassword(
      @Valid @RequestBody ChangePasswordRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    userService.changePassword(principal.getId(), request);
    return ResponseEntity.noContent().build();
  }

  /**
   * ログイン中ユーザーの参加プロジェクトに対して下位または同等のロールを追加します。
   *
   * @param projectId 対象プロジェクトID
   * @param request ロール追加リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新後のプロジェクトロールサマリ
   */
  @PostMapping("/users/me/projects/{projectId}/roles")
  public ResponseEntity<ProjectRoleSummary> addMyProjectRole(
      @PathVariable Long projectId,
      @Valid @RequestBody AddProjectRoleRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        userService.addProjectRole(principal.getId(), projectId, request.roleId()));
  }

  /**
   * 全ユーザー一覧を取得します。
   *
   * @return ユーザー一覧のレスポンス
   */
  @GetMapping("/users")
  public ResponseEntity<List<UserResponse>> listUsers() {
    return ResponseEntity.ok(userService.findAllUsers());
  }

  /**
   * 指定されたIDのユーザー情報を取得します。
   *
   * @param id ユーザーID
   * @return ユーザー情報のレスポンス
   */
  @GetMapping("/users/{id}")
  public ResponseEntity<UserResponse> getUser(@PathVariable Long id) {
    return ResponseEntity.ok(userService.findUser(id));
  }

  /**
   * システム管理者権限により、他の有効ユーザーのパスワードをランダムな一時パスワードへ初期化します。
   *
   * @param id 初期化対象ユーザーID
   * @param principal 認証済み管理者情報
   * @return 一時パスワードを含む初期化結果レスポンス
   */
  @PostMapping("/users/{id}/reset-password")
  public ResponseEntity<PasswordResetResponse> resetPassword(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(userService.resetPassword(id, principal.getId()));
  }

  /**
   * 全グループ一覧を所属メンバー一覧付きで取得します。
   *
   * @return グループ一覧のレスポンス
   */
  @GetMapping("/groups")
  public ResponseEntity<List<UserGroupResponse>> listGroups() {
    return ResponseEntity.ok(userService.findAllGroups());
  }

  /**
   * 新規グループを作成します。
   *
   * @param request グループ作成リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成されたグループ情報のレスポンス
   */
  @PostMapping("/groups")
  public ResponseEntity<UserGroupResponse> createGroup(
      @Valid @RequestBody GroupCreateRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(userService.createGroup(request.name(), request.description(), principal.getId()));
  }

  /**
   * 既存グループ（名称・説明）を更新します（システム管理者専用）。
   *
   * @param groupId グループ ID
   * @param request グループ更新リクエスト
   * @param principal 認証済み管理者情報
   * @return 更新されたグループ情報のレスポンス
   */
  @PutMapping("/groups/{groupId}")
  public ResponseEntity<UserGroupResponse> updateGroup(
      @PathVariable Long groupId,
      @Valid @RequestBody GroupCreateRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        userService.updateGroup(groupId, request.name(), request.description(), principal.getId()));
  }

  /**
   * 既存グループを削除します（システム管理者専用）。
   *
   * @param groupId グループ ID
   * @param principal 認証済み管理者情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/groups/{groupId}")
  public ResponseEntity<Void> deleteGroup(
      @PathVariable Long groupId, @AuthenticationPrincipal UserPrincipal principal) {
    userService.deleteGroup(groupId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * 指定されたグループにユーザーを追加します（システム管理者専用）。
   *
   * @param groupId グループID
   * @param userId 追加するユーザーID
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @PostMapping("/groups/{groupId}/members/{userId}")
  public ResponseEntity<Void> addGroupMember(
      @PathVariable Long groupId,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    userService.addUserToGroup(groupId, userId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * 指定されたグループからユーザーを除外します（システム管理者専用）。
   *
   * @param groupId グループ ID
   * @param userId 除外するユーザー ID
   * @param principal 認証済み管理者情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/groups/{groupId}/members/{userId}")
  public ResponseEntity<Void> removeGroupMember(
      @PathVariable Long groupId,
      @PathVariable Long userId,
      @AuthenticationPrincipal UserPrincipal principal) {
    userService.removeUserFromGroup(groupId, userId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /** グループ作成・更新リクエスト DTO。 */
  public record GroupCreateRequest(
      @NotBlank(message = "{validation.group.name.required}")
          @Size(max = 128, message = "{validation.group.name.size}")
          String name,
      String description) {}
}
