package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.List;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectMemberRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionRequest;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** プロジェクト・メンバー・バージョン管理画面を担当するコントローラ。 */
@Controller
@RequestMapping("/projects")
public class ProjectController {

  private static final Logger log = LoggerFactory.getLogger(ProjectController.class);

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public ProjectController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * プロジェクト一覧画面を表示します。
   *
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return プロジェクト一覧画面テンプレート名
   */
  @GetMapping
  public String list(HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    return "projects/list";
  }

  /**
   * プロジェクト新規作成フォームを表示します。
   *
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return プロジェクトフォーム画面テンプレート名
   */
  @GetMapping("/new")
  public String createForm(HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("isEdit", false);
    return "projects/form";
  }

  /**
   * 新しいプロジェクトを作成し、作成されたプロジェクトの詳細画面へリダイレクトします。
   *
   * @param parentId 親プロジェクト ID（任意）
   * @param identifier プロジェクト識別子
   * @param name プロジェクト名
   * @param description プロジェクト説明（任意）
   * @param status ステータス（既定値: {@code ACTIVE}）
   * @param publicProject 公開プロジェクトフラグ
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return 遷移先ビューまたはリダイレクト先
   */
  @PostMapping
  public String create(
      @RequestParam(required = false) Long parentId,
      @RequestParam String identifier,
      @RequestParam String name,
      @RequestParam(required = false) String description,
      @RequestParam(defaultValue = "ACTIVE") String status,
      @RequestParam(defaultValue = "false") boolean publicProject,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      ProjectDto created =
          apiClient.createProject(
              token,
              new ProjectRequest(parentId, identifier, name, description, status, publicProject));
      log.info("プロジェクト作成画面から作成しました: projectId={}, identifier={}", created.id(), identifier);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("project.msg.created"));
      return "redirect:/projects/" + created.id();
    } catch (BackendApiException ex) {
      // バリデーションエラー等を画面上に即時表示し、送信済み入力値を保持したままフォームを再描画する
      model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
      model.addAttribute("projects", apiClient.listProjects(token));
      model.addAttribute(
          "project",
          new ProjectDto(
              null, parentId, identifier, name, description, status, publicProject, null, null));
      model.addAttribute("isEdit", false);
      model.addAttribute("errorMessage", ex.getMessage());
      return "projects/form";
    }
  }

  /**
   * 指定プロジェクトの詳細画面（バージョン・メンバー管理を含む）を表示します。
   *
   * @param id プロジェクト ID
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return プロジェクト詳細画面テンプレート名
   */
  @GetMapping("/{id}")
  public String detail(@PathVariable Long id, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    MasterResponse masters = apiClient.getMasters(token);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("project", apiClient.getProject(token, id));
    model.addAttribute("versions", apiClient.listVersions(token, id));
    model.addAttribute("members", apiClient.listProjectMembers(token, id));
    model.addAttribute("users", apiClient.listUsers(token));
    model.addAttribute("roles", masters.roles());
    return "projects/detail";
  }

  /**
   * プロジェクト編集フォームを表示します。
   *
   * @param id プロジェクト ID
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return プロジェクトフォーム画面テンプレート名
   */
  @GetMapping("/{id}/edit")
  public String editForm(@PathVariable Long id, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("project", apiClient.getProject(token, id));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("isEdit", true);
    return "projects/form";
  }

  /**
   * 指定プロジェクトの情報を更新します。
   *
   * @param id プロジェクト ID
   * @param parentId 親プロジェクト ID（任意）
   * @param identifier プロジェクト識別子
   * @param name プロジェクト名
   * @param description プロジェクト説明（任意）
   * @param status ステータス（既定値: {@code ACTIVE}）
   * @param publicProject 公開プロジェクトフラグ
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}")
  public String update(
      @PathVariable Long id,
      @RequestParam(required = false) Long parentId,
      @RequestParam String identifier,
      @RequestParam String name,
      @RequestParam(required = false) String description,
      @RequestParam(defaultValue = "ACTIVE") String status,
      @RequestParam(defaultValue = "false") boolean publicProject,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateProject(
          token,
          id,
          new ProjectRequest(parentId, identifier, name, description, status, publicProject));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("project.msg.updated"));
      return "redirect:/projects/" + id;
    } catch (BackendApiException ex) {
      // BUG-M4: エラー時にリダイレクトすると入力内容が失われるため、送信値を保持してフォームを再描画する
      model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
      model.addAttribute("projects", apiClient.listProjects(token));
      model.addAttribute(
          "project",
          new ProjectDto(
              id, parentId, identifier, name, description, status, publicProject, null, null));
      model.addAttribute("isEdit", true);
      model.addAttribute("errorMessage", ex.getMessage());
      return "projects/form";
    }
  }

  /**
   * 指定プロジェクトを削除し、プロジェクト一覧画面へリダイレクトします。
   *
   * @param id プロジェクト ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return プロジェクト一覧画面へのリダイレクト先
   */
  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.deleteProject(token, id);
    redirectAttributes.addFlashAttribute(
        "successMessage", MessageResolver.msg("project.msg.deleted"));
    return "redirect:/projects";
  }

  /**
   * 指定プロジェクトに新しいバージョンを追加します。
   *
   * @param id プロジェクト ID
   * @param name バージョン名
   * @param description バージョン説明（任意）
   * @param dueDate 期日（任意）
   * @param status バージョンステータス（既定値: {@code OPEN}）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return プロジェクト詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/versions")
  public String createVersion(
      @PathVariable Long id,
      @RequestParam String name,
      @RequestParam(required = false) String description,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dueDate,
      @RequestParam(defaultValue = "OPEN") String status,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.createVersion(token, id, new VersionRequest(name, description, dueDate, status));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("project.version.msg.created"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + id;
  }

  /**
   * 指定プロジェクトの既存バージョン（マイルストーン）を更新します（名称・期日・説明・状態変更）。
   *
   * @param id プロジェクト ID
   * @param versionId バージョン ID
   * @param name バージョン名
   * @param description バージョン説明（任意）
   * @param dueDate 期日（任意）
   * @param status バージョンステータス（OPEN / LOCKED / CLOSED）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return プロジェクト詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/versions/{versionId}/edit")
  public String updateVersion(
      @PathVariable Long id,
      @PathVariable Long versionId,
      @RequestParam String name,
      @RequestParam(required = false) String description,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dueDate,
      @RequestParam(defaultValue = "OPEN") String status,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateVersion(
          token, id, versionId, new VersionRequest(name, description, dueDate, status));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("project.version.msg.updated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + id;
  }

  /**
   * 指定プロジェクトの既存バージョン（マイルストーン）のステータスのみを変更します。
   *
   * @param id プロジェクト ID
   * @param versionId バージョン ID
   * @param status 変更後ステータス（OPEN / LOCKED / CLOSED）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return プロジェクト詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/versions/{versionId}/status")
  public String updateVersionStatus(
      @PathVariable Long id,
      @PathVariable Long versionId,
      @RequestParam String status,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateVersionStatus(token, id, versionId, status);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("project.milestone.msg.statusUpdated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + id;
  }

  /**
   * 指定プロジェクトにメンバーを追加またはロールを更新します。
   *
   * @param id プロジェクト ID
   * @param userId 対象ユーザー ID
   * @param roleIds 付与するロール ID 一覧
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return プロジェクト詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/members")
  public String upsertMember(
      @PathVariable Long id,
      @RequestParam Long userId,
      @RequestParam(required = false) List<Long> roleIds,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    // チェックボックス未選択時はバックエンド呼び出し前にフロントエンド側でエラーを返す
    if (roleIds == null || roleIds.isEmpty()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("project.member.error.roleRequired"));
      return "redirect:/projects/" + id;
    }
    try {
      apiClient.upsertProjectMember(token, id, new ProjectMemberRequest(userId, roleIds));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("project.member.msg.updated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + id;
  }

  /**
   * 指定プロジェクトからメンバーを削除します。
   *
   * @param id プロジェクト ID
   * @param userId 削除対象ユーザー ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return プロジェクト詳細画面へのリダイレクト先
   */
  @PostMapping("/{id}/members/{userId}/delete")
  public String removeMember(
      @PathVariable Long id,
      @PathVariable Long userId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.removeProjectMember(token, id, userId);
    redirectAttributes.addFlashAttribute(
        "successMessage", MessageResolver.msg("project.member.msg.deleted"));
    return "redirect:/projects/" + id;
  }
}
