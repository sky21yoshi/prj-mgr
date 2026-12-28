package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GroupMemberDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GroupRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserGroupDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** システム管理者向けのグループおよびメンバー管理画面を担当するコントローラ。 */
@Controller
@RequestMapping("/admin/groups")
public class AdminGroupController {

  private static String adminRequiredMessage() {
    return MessageResolver.msg("admin.error.required");
  }

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public AdminGroupController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * グループ管理画面を表示します。
   *
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return グループ管理画面テンプレート名、または非管理者時のリダイレクト先
   */
  @GetMapping
  public String list(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
    if (!isAdmin(currentUser)) {
      redirectAttributes.addFlashAttribute("errorMessage", adminRequiredMessage());
      return "redirect:/";
    }

    List<UserGroupDto> groups = apiClient.listGroups(token);
    List<UserDto> activeUsers =
        apiClient.listUsers(token).stream()
            .filter(UserDto::active)
            .sorted(
                Comparator.comparing(
                        UserDto::displayName, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(UserDto::id))
            .toList();

    // グループごとに「有効かつ未所属のユーザー」候補リストを組み立てる
    Map<Long, List<UserDto>> availableUsersByGroupId = new HashMap<>();
    for (UserGroupDto group : groups) {
      Set<Long> memberIds =
          group.members() == null
              ? Set.of()
              : group.members().stream().map(GroupMemberDto::userId).collect(Collectors.toSet());
      List<UserDto> candidates =
          activeUsers.stream().filter(u -> !memberIds.contains(u.id())).toList();
      availableUsersByGroupId.put(group.id(), candidates);
    }

    model.addAttribute("currentUser", currentUser);
    model.addAttribute("groups", groups);
    model.addAttribute("availableUsersByGroupId", availableUsersByGroupId);
    return "admin/groups";
  }

  /**
   * 新規グループを作成します。
   *
   * @param name グループ名
   * @param description 説明
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping
  public String create(
      @RequestParam(required = false) String name,
      @RequestParam(required = false) String description,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (!isAdmin(sessionAuthHelper.getCurrentUser(session))) {
      redirectAttributes.addFlashAttribute("errorMessage", adminRequiredMessage());
      return "redirect:/";
    }
    if (name == null || name.isBlank()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.group.error.nameRequired"));
      return "redirect:/admin/groups";
    }
    try {
      apiClient.createGroup(token, new GroupRequest(name.trim(), description));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("admin.group.msg.created"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/admin/groups";
  }

  /**
   * 既存グループ（名称・説明）を更新します。
   *
   * @param id グループ ID
   * @param name グループ名
   * @param description 説明
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}/update")
  public String update(
      @PathVariable Long id,
      @RequestParam(required = false) String name,
      @RequestParam(required = false) String description,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (!isAdmin(sessionAuthHelper.getCurrentUser(session))) {
      redirectAttributes.addFlashAttribute("errorMessage", adminRequiredMessage());
      return "redirect:/";
    }
    if (name == null || name.isBlank()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.group.error.nameRequired"));
      return "redirect:/admin/groups";
    }
    try {
      apiClient.updateGroup(token, id, new GroupRequest(name.trim(), description));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("admin.group.msg.updated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/admin/groups";
  }

  /**
   * 既存グループを削除します。
   *
   * @param id グループ ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (!isAdmin(sessionAuthHelper.getCurrentUser(session))) {
      redirectAttributes.addFlashAttribute("errorMessage", adminRequiredMessage());
      return "redirect:/";
    }
    try {
      apiClient.deleteGroup(token, id);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("admin.group.msg.deleted"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/admin/groups";
  }

  /**
   * グループへメンバーを追加します。
   *
   * @param id グループ ID
   * @param userId 追加対象ユーザー ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}/members")
  public String addMember(
      @PathVariable Long id,
      @RequestParam(required = false) Long userId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (!isAdmin(sessionAuthHelper.getCurrentUser(session))) {
      redirectAttributes.addFlashAttribute("errorMessage", adminRequiredMessage());
      return "redirect:/";
    }
    if (userId == null) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.group.error.userRequired"));
      return "redirect:/admin/groups";
    }
    try {
      apiClient.addGroupMember(token, id, userId);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("admin.group.msg.memberAdded"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/admin/groups";
  }

  /**
   * グループからメンバーを除外します。
   *
   * @param id グループ ID
   * @param userId 除外対象ユーザー ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}/members/{userId}/delete")
  public String removeMember(
      @PathVariable Long id,
      @PathVariable Long userId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (!isAdmin(sessionAuthHelper.getCurrentUser(session))) {
      redirectAttributes.addFlashAttribute("errorMessage", adminRequiredMessage());
      return "redirect:/";
    }
    try {
      apiClient.removeGroupMember(token, id, userId);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("admin.group.msg.memberRemoved"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/admin/groups";
  }

  private boolean isAdmin(UserDto user) {
    return user != null && user.admin();
  }
}
