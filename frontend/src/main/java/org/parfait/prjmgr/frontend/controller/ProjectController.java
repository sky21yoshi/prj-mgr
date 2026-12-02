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

  public ProjectController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  @GetMapping
  public String list(HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    return "projects/list";
  }

  @GetMapping("/new")
  public String createForm(HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("isEdit", false);
    return "projects/form";
  }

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
      redirectAttributes.addFlashAttribute("successMessage", "プロジェクトを作成しました。");
      return "redirect:/projects/" + created.id();
    } catch (BackendApiException ex) {
      model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
      model.addAttribute("projects", apiClient.listProjects(token));
      model.addAttribute("isEdit", false);
      model.addAttribute("errorMessage", ex.getMessage());
      return "projects/form";
    }
  }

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

  @GetMapping("/{id}/edit")
  public String editForm(@PathVariable Long id, HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("project", apiClient.getProject(token, id));
    model.addAttribute("projects", apiClient.listProjects(token));
    model.addAttribute("isEdit", true);
    return "projects/form";
  }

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
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.updateProject(
          token,
          id,
          new ProjectRequest(parentId, identifier, name, description, status, publicProject));
      redirectAttributes.addFlashAttribute("successMessage", "プロジェクトを更新しました。");
      return "redirect:/projects/" + id;
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
      return "redirect:/projects/" + id + "/edit";
    }
  }

  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.deleteProject(token, id);
    redirectAttributes.addFlashAttribute("successMessage", "プロジェクトを削除しました。");
    return "redirect:/projects";
  }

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
      redirectAttributes.addFlashAttribute("successMessage", "バージョンを追加しました。");
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + id;
  }

  @PostMapping("/{id}/members")
  public String upsertMember(
      @PathVariable Long id,
      @RequestParam Long userId,
      @RequestParam(required = false) List<Long> roleIds,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    if (roleIds == null || roleIds.isEmpty()) {
      redirectAttributes.addFlashAttribute("errorMessage", "ロールを1つ以上選択してください。");
      return "redirect:/projects/" + id;
    }
    try {
      apiClient.upsertProjectMember(token, id, new ProjectMemberRequest(userId, roleIds));
      redirectAttributes.addFlashAttribute("successMessage", "メンバーを更新しました。");
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/projects/" + id;
  }

  @PostMapping("/{id}/members/{userId}/delete")
  public String removeMember(
      @PathVariable Long id,
      @PathVariable Long userId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    apiClient.removeProjectMember(token, id, userId);
    redirectAttributes.addFlashAttribute("successMessage", "メンバーを削除しました。");
    return "redirect:/projects/" + id;
  }
}
