package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.News;
import org.parfait.prjmgr.backend.entity.NewsComment;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.WikiPage;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.NewsCommentRepository;
import org.parfait.prjmgr.backend.repository.NewsRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepositoryRepository;
import org.parfait.prjmgr.backend.repository.RepositoryCommitRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.repository.WikiPageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** 横断検索 API（6 種別・AND・titleOnly・ファセット件数・特殊文字・権限保護）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class GlobalSearchIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private ProjectRepository projectRepository;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository statusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private IssueRepository issueRepository;
  @Autowired private IssueJournalRepository issueJournalRepository;
  @Autowired private WikiPageRepository wikiPageRepository;
  @Autowired private ProjectRepositoryRepository repoConfigRepository;
  @Autowired private RepositoryCommitRepository commitRepository;
  @Autowired private NewsRepository newsRepository;
  @Autowired private NewsCommentRepository newsCommentRepository;

  @Test
  void searchesAcrossAllSixTypesWithAndTitleOnlyFacetsAndWildcardSafety() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String kw = "gsearch_" + suffix;
    AuthInfo admin = registerAdmin("gs_adm_" + suffix, "検索管理者");
    User author = userRepository.findById(admin.userId()).orElseThrow();
    Project publicPj = saveProject("gs-pub-" + suffix, "公開PJ_" + suffix, true);

    seedSixTypes(publicPj, author, kw, "secondword");

    // 1. 6 種別一括検索（大文字小文字非区別・AND 検索）
    MvcResult allRes =
        mockMvc
            .perform(
                get("/api/search")
                    .param("q", kw.toUpperCase() + " secondword")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode allJson = objectMapper.readTree(allRes.getResponse().getContentAsString());
    assertThat(allJson.get("executed").asBoolean()).isTrue();
    assertThat(allJson.get("totalCount").asLong()).isEqualTo(6L);
    assertThat(allJson.get("facetCounts").get("ISSUE").asLong()).isEqualTo(1L);
    assertThat(allJson.get("facetCounts").get("WIKI").asLong()).isEqualTo(1L);
    assertThat(allJson.get("facetCounts").get("COMMENT").asLong()).isEqualTo(1L);
    assertThat(allJson.get("facetCounts").get("COMMIT").asLong()).isEqualTo(1L);
    assertThat(allJson.get("facetCounts").get("NEWS").asLong()).isEqualTo(1L);
    assertThat(allJson.get("facetCounts").get("NEWS_COMMENT").asLong()).isEqualTo(1L);

    // 2. titleOnly=true のときはタイトル系 3 種別のみ対象（COMMENT/COMMIT/NEWS_COMMENT は 0 件）
    MvcResult titleOnlyRes =
        mockMvc
            .perform(
                get("/api/search")
                    .param("q", kw)
                    .param("titleOnly", "true")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode titleOnlyJson = objectMapper.readTree(titleOnlyRes.getResponse().getContentAsString());
    assertThat(titleOnlyJson.get("totalCount").asLong()).isEqualTo(3L);
    assertThat(titleOnlyJson.get("facetCounts").get("COMMENT").asLong()).isZero();
    assertThat(titleOnlyJson.get("facetCounts").get("COMMIT").asLong()).isZero();
    assertThat(titleOnlyJson.get("facetCounts").get("NEWS_COMMENT").asLong()).isZero();

    // 3. 種別絞り込み（WIKI と NEWS のみ）
    MvcResult filteredRes =
        mockMvc
            .perform(
                get("/api/search")
                    .param("q", kw)
                    .param("types", "WIKI", "NEWS")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode filteredJson = objectMapper.readTree(filteredRes.getResponse().getContentAsString());
    assertThat(filteredJson.get("totalCount").asLong()).isEqualTo(2L);
    assertThat(filteredJson.get("items").size()).isEqualTo(2);

    // 4. 空キーワード時は executed=false
    MvcResult emptyRes =
        mockMvc
            .perform(
                get("/api/search")
                    .param("q", "   ")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(emptyRes.getResponse().getContentAsString())
                .get("executed")
                .asBoolean())
        .isFalse();

    // 5. 200 文字超過は 400 Bad Request
    mockMvc
        .perform(
            get("/api/search")
                .param("q", "a".repeat(201))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
        .andExpect(status().isBadRequest());

    // 6. LIKE ワイルドカード文字（%）が全件誤一致しないこと
    MvcResult wildcardRes =
        mockMvc
            .perform(
                get("/api/search")
                    .param("q", "%_not_exist_" + suffix)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(wildcardRes.getResponse().getContentAsString())
                .get("totalCount")
                .asLong())
        .isZero();
  }

  @Test
  void protectsPrivateProjectDataAndAllowsGlobalNewsForOutsider() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String secretKw = "secret_gs_" + suffix;
    String globalKw = "global_gs_" + suffix;

    AuthInfo admin = registerAdmin("gs_sec_adm_" + suffix, "管理者");
    AuthInfo outsider = register("gs_sec_out_" + suffix, "部外者");
    User author = userRepository.findById(admin.userId()).orElseThrow();

    Project privatePj = saveProject("gs-priv-" + suffix, "非公開PJ_" + suffix, false);
    seedSixTypes(privatePj, author, secretKw, "confidential");

    // システム全体のお知らせ＋コメント（部外者でも閲覧可）
    News globalNews = new News();
    globalNews.setProject(null);
    globalNews.setTitle("全体告知 " + globalKw);
    globalNews.setSummary("全体要約");
    globalNews.setContent("全体本文");
    globalNews.setPinned(false);
    globalNews.setAuthor(author);
    News savedGlobalNews = newsRepository.save(globalNews);

    NewsComment globalComment = new NewsComment();
    globalComment.setNews(savedGlobalNews);
    globalComment.setUser(author);
    globalComment.setContent("全体コメント " + globalKw);
    newsCommentRepository.save(globalComment);

    // 部外者が非公開プロジェクト固有キーワードを検索しても結果・ファセットともに 0 件
    MvcResult secretRes =
        mockMvc
            .perform(
                get("/api/search")
                    .param("q", secretKw)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode secretJson = objectMapper.readTree(secretRes.getResponse().getContentAsString());
    assertThat(secretJson.get("totalCount").asLong()).isZero();
    assertThat(secretJson.get("items").size()).isZero();
    for (String type : List.of("ISSUE", "WIKI", "COMMENT", "COMMIT", "NEWS", "NEWS_COMMENT")) {
      assertThat(secretJson.get("facetCounts").get(type).asLong()).isZero();
    }

    // 部外者が非公開プロジェクト ID を直接指定すると 403
    mockMvc
        .perform(
            get("/api/search")
                .param("q", secretKw)
                .param("projectId", String.valueOf(privatePj.getId()))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());

    // 部外者でもシステム全体のお知らせおよびコメントは検索ヒットする
    MvcResult globalRes =
        mockMvc
            .perform(
                get("/api/search")
                    .param("q", globalKw)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode globalJson = objectMapper.readTree(globalRes.getResponse().getContentAsString());
    assertThat(globalJson.get("totalCount").asLong()).isEqualTo(2L);

    // 未認証は 401
    mockMvc.perform(get("/api/search").param("q", globalKw)).andExpect(status().isUnauthorized());
  }

  private void seedSixTypes(Project project, User author, String kw1, String kw2) {
    ensureMastersExist();
    Tracker tracker = trackerRepository.findAll().get(0);
    IssueStatus status = statusRepository.findAll().get(0);
    Priority priority = priorityRepository.findAll().get(0);

    Issue issue = new Issue();
    issue.setProject(project);
    issue.setTracker(tracker);
    issue.setStatus(status);
    issue.setPriority(priority);
    issue.setSubject("チケット題名 " + kw1);
    issue.setDescription("チケット説明 " + kw2);
    issue.setAuthor(author);
    Issue savedIssue = issueRepository.save(issue);

    IssueJournal journal = new IssueJournal();
    journal.setIssue(savedIssue);
    journal.setUser(author);
    journal.setNotes("チケットコメント " + kw1 + " " + kw2);
    issueJournalRepository.save(journal);

    WikiPage wiki = new WikiPage();
    wiki.setProject(project);
    wiki.setTitle("Wiki見出し " + kw1);
    wiki.setContent("Wiki本文 " + kw2);
    wiki.setVersion(1);
    wiki.setAuthor(author);
    wiki.setUpdatedBy(author);
    wikiPageRepository.save(wiki);

    org.parfait.prjmgr.backend.entity.ProjectRepository repo =
        new org.parfait.prjmgr.backend.entity.ProjectRepository();
    repo.setProject(project);
    repo.setOwner("org");
    repo.setRepoName("repo-" + project.getIdentifier());
    repo.setTargetBranch("main");
    repo.setEncryptedWebhookSecret("enc-secret");
    repo.setWebhookToken(UUID.randomUUID().toString());
    repo.setCreatedBy(author);
    org.parfait.prjmgr.backend.entity.ProjectRepository savedRepo = repoConfigRepository.save(repo);

    RepositoryCommit commit = new RepositoryCommit();
    commit.setRepository(savedRepo);
    String sha = UUID.randomUUID().toString().replace("-", "") + "12345678";
    commit.setCommitSha(sha);
    commit.setMessage("feat: コミット " + kw1 + " " + kw2);
    commit.setAuthorName("Committer");
    commit.setCommittedAt(OffsetDateTime.now());
    commit.setHtmlUrl("https://github.com/org/repo/commit/" + sha);
    commitRepository.save(commit);

    News news = new News();
    news.setProject(project);
    news.setTitle("お知らせ題名 " + kw1);
    news.setSummary("お知らせ要約 " + kw2);
    news.setContent("お知らせ本文");
    news.setPinned(false);
    news.setAuthor(author);
    News savedNews = newsRepository.save(news);

    NewsComment newsComment = new NewsComment();
    newsComment.setNews(savedNews);
    newsComment.setUser(author);
    newsComment.setContent("お知らせコメント " + kw1 + " " + kw2);
    newsCommentRepository.save(newsComment);
  }

  private Project saveProject(String identifier, String name, boolean isPublic) {
    Project p = new Project();
    p.setIdentifier(identifier);
    p.setName(name);
    p.setDescription("desc");
    p.setStatus("ACTIVE");
    p.setPublicProject(isPublic);
    return projectRepository.save(p);
  }

  private AuthInfo register(String username, String displayName) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("username", username);
    body.put("email", username + "@example.com");
    body.put("password", "Password123!");
    body.put("displayName", displayName);
    body.put("language", "ja");
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(json.get("user").get("id").asLong(), json.get("accessToken").asText());
  }

  private AuthInfo registerAdmin(String username, String displayName) throws Exception {
    AuthInfo info = register(username, displayName);
    User user = userRepository.findById(info.userId()).orElseThrow();
    user.setAdmin(true);
    userRepository.save(user);
    return info;
  }

  private void ensureMastersExist() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      trackerRepository.save(t);
    }
    if (statusRepository.count() == 0) {
      IssueStatus s = new IssueStatus();
      s.setName("新規");
      statusRepository.save(s);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      priorityRepository.save(p);
    }
  }

  private record AuthInfo(Long userId, String token) {}
}
