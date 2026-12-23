package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.repository.IssueAttachmentRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** {@link IssueAttachmentController} の MockMvc 統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueAttachmentControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private RoleRepository roleRepository;
  @Autowired private IssueAttachmentRepository issueAttachmentRepository;

  private Long trackerId;
  private Long openStatusId;
  private Long priorityId;
  private Long viewerRoleId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    if (issueStatusRepository.count() == 0) {
      IssueStatus s = new IssueStatus();
      s.setName("進行中");
      s.setClosed(false);
      s.setDisplayOrder(1);
      issueStatusRepository.save(s);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      p.setDisplayOrder(1);
      priorityRepository.save(p);
    }
    List<Role> roles = roleRepository.findAllByOrderByDisplayOrderAsc();
    Role viewer =
        roles.stream()
            .filter(r -> !r.getPermissions().contains("ISSUE_EDIT"))
            .findFirst()
            .orElseGet(
                () -> {
                  Role r = new Role();
                  r.setName("閲覧者_" + UUID.randomUUID().toString().substring(0, 6));
                  r.setPermissions(List.of("ISSUE_VIEW"));
                  r.setDisplayOrder(99);
                  return roleRepository.save(r);
                });
    viewerRoleId = viewer.getId();
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    List<IssueStatus> statuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    openStatusId = statuses.stream().filter(s -> !s.isClosed()).findFirst().orElseThrow().getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
  }

  @Test
  void supportsFullAttachmentLifecycleAuthzHeadersJournalsAndCascadeDelete() throws Exception {
    mockMvc.perform(get("/api/issues/1/attachments")).andExpect(status().isUnauthorized());

    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("att_own_" + suffix);
    AuthInfo viewer = register("att_view_" + suffix);
    AuthInfo outsider = register("att_out_" + suffix);

    Long privProjectId = createProject(owner.token(), "att-priv-" + suffix, false);
    addProjectMember(owner.token(), privProjectId, viewer.userId(), viewerRoleId);
    Long issueId = createIssue(owner.token(), privProjectId, "添付テスト_" + suffix);

    byte[] pngBytes = new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    MockMultipartFile pngFile = new MockMultipartFile("file", "日本語画面.png", "image/png", pngBytes);
    byte[] pdfBytes = "%PDF-1.4 sample".getBytes(StandardCharsets.UTF_8);
    MockMultipartFile pdfFile =
        new MockMultipartFile("file", "仕様書.pdf", "application/pdf", pdfBytes);

    // 非公開非メンバーおよび閲覧専用メンバーはアップロード 403
    mockMvc
        .perform(
            multipart("/api/issues/{issueId}/attachments", issueId)
                .file(pngFile)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            multipart("/api/issues/{issueId}/attachments", issueId)
                .file(pngFile)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token()))
        .andExpect(status().isForbidden());

    // オーナーが PNG と PDF をアップロード
    MvcResult pngRes =
        mockMvc
            .perform(
                multipart("/api/issues/{issueId}/attachments", issueId)
                    .file(pngFile)
                    .param("description", "スクショ")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.fileName").value("日本語画面.png"))
            .andExpect(jsonPath("$.imagePreviewable").value(true))
            .andReturn();
    Long pngId =
        objectMapper.readTree(pngRes.getResponse().getContentAsString()).get("id").asLong();

    MvcResult pdfRes =
        mockMvc
            .perform(
                multipart("/api/issues/{issueId}/attachments", issueId)
                    .file(pdfFile)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.imagePreviewable").value(false))
            .andReturn();
    Long pdfId =
        objectMapper.readTree(pdfRes.getResponse().getContentAsString()).get("id").asLong();

    // 非公開非メンバーは一覧・ダウンロード・削除すべて 403
    mockMvc
        .perform(
            get("/api/issues/{issueId}/attachments", issueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/issues/{issueId}/attachments/{attId}/download", issueId, pngId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());

    // 閲覧専用メンバーは一覧・画像インラインプレビュー・ダウンロード可（非画像は inline=true でも強制 attachment）
    mockMvc
        .perform(
            get("/api/issues/{issueId}/attachments", issueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2));

    mockMvc
        .perform(
            get("/api/issues/{issueId}/attachments/{attId}/download", issueId, pngId)
                .param("inline", "true")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token()))
        .andExpect(status().isOk())
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(
            header()
                .string(
                    HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.startsWith("inline")))
        .andExpect(content().bytes(pngBytes));

    mockMvc
        .perform(
            get("/api/issues/{issueId}/attachments/{attId}/download", issueId, pdfId)
                .param("inline", "true")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token()))
        .andExpect(status().isOk())
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(
            header()
                .string(
                    HttpHeaders.CONTENT_DISPOSITION,
                    org.hamcrest.Matchers.startsWith("attachment")))
        .andExpect(content().bytes(pdfBytes));

    // 閲覧専用メンバーは削除 403、オーナーは削除 204
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/attachments/{attId}", issueId, pngId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token()))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/attachments/{attId}", issueId, pngId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isNoContent());

    // 変更履歴に追加・削除が自動記録されていること
    MvcResult journalsRes =
        mockMvc
            .perform(
                get("/api/issues/{issueId}/journals", issueId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    String journalsBody = journalsRes.getResponse().getContentAsString(StandardCharsets.UTF_8);
    assertThat(journalsBody).contains("添付ファイルを追加しました: 日本語画面.png");
    assertThat(journalsBody).contains("添付ファイルを削除しました: 日本語画面.png");

    // チケット削除時に残存添付ファイル（pdfId）も連動削除されること
    assertThat(issueAttachmentRepository.countByIssueId(issueId)).isEqualTo(1L);
    mockMvc
        .perform(
            delete("/api/issues/{issueId}", issueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isNoContent());
    assertThat(issueAttachmentRepository.countByIssueId(issueId)).isZero();
  }

  private record AuthInfo(String token, Long userId) {}

  private AuthInfo register(String username) throws Exception {
    Map<String, Object> req =
        Map.of(
            "username",
            username,
            "email",
            username + "@example.com",
            "password",
            "Password123!",
            "displayName",
            username);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(json.get("accessToken").asText(), json.get("user").get("id").asLong());
  }

  private Long createProject(String token, String identifier, boolean publicProject)
      throws Exception {
    Map<String, Object> req =
        Map.of(
            "identifier", identifier, "name", "PJ " + identifier, "publicProject", publicProject);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private void addProjectMember(String token, Long projectId, Long userId, Long roleId)
      throws Exception {
    Map<String, Object> req = Map.of("userId", userId, "roleIds", List.of(roleId));
    mockMvc
        .perform(
            put("/api/projects/{projectId}/members", projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(status().isOk());
  }

  private Long createIssue(String token, Long projectId, String subject) throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", openStatusId);
    req.put("priorityId", priorityId);
    req.put("subject", subject);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }
}
