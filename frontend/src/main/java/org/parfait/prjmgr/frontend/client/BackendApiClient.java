package org.parfait.prjmgr.frontend.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AddProjectRoleRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ChangePasswordRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GanttResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GlobalSearchResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GroupRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HolidayDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HolidayRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueAttachmentDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueCsvImportRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueCsvImportResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueExportRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueExportRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueJournalDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueRelationDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueWatcherDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanMoveRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanMoveResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.LoginRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MyPageResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsCommentDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsCommentRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsDetailDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsPermissionDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PasswordResetResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectMemberDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectMemberRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRepositoryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRepositoryRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRoleSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RegisterRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RepositoryCommitDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RepositoryConnectionTestDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetReportDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UpdateProfileRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserGroupDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserProfileResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionStatusUpdateRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiDiffDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPageListItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPageRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPermissionsDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiRevisionDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriBuilder;

/** バックエンド REST API を呼び出すクライアント。 */
@Component
public class BackendApiClient {

  private static final long MASTERS_CACHE_TTL_MILLIS = 60_000L;

  private final RestClient restClient;
  private final RestClientExecutor executor;
  private volatile CachedMasters cachedMasters;

  /**
   * コンストラクタ。
   *
   * @param objectMapper エラーレスポンス解析用の JSON マッパー
   * @param backendBaseUrl バックエンド API のベース URL
   */
  public BackendApiClient(
      ObjectMapper objectMapper,
      @Value("${backend.api.base-url:http://localhost:8080}") String backendBaseUrl) {
    HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(Duration.ofSeconds(30));
    this.restClient =
        RestClient.builder()
            .baseUrl(backendBaseUrl)
            // RestClientLoggingInterceptor がレスポンスボディをログ出力用に先読みしても
            // 後続の JSON デシリアライズでストリームを再読込できるよう BufferingClientHttpRequestFactory を使用する
            .requestFactory(new BufferingClientHttpRequestFactory(requestFactory))
            // HTTP リクエスト上のロケール（en のみ "en"、未設定・非 Web スレッド・その他は "ja"）をバックエンドへ伝播する
            .requestInterceptor(
                (request, body, execution) -> {
                  String lang = MessageResolver.currentRequestLocale().getLanguage();
                  request.getHeaders().set(HttpHeaders.ACCEPT_LANGUAGE, lang);
                  return execution.execute(request, body);
                })
            .requestInterceptor(new RestClientLoggingInterceptor())
            .build();
    this.executor = new RestClientExecutor(objectMapper);
  }

  /**
   * バックエンドの死活状態を取得します。
   *
   * @return ステータス文字列（取得失敗時は {@code "DOWN"}、フィールド欠損時は {@code "UNKNOWN"}）
   */
  public String checkHealth() {
    return getHealthStatus().status();
  }

  /**
   * バックエンドの稼働状態および登録済みユーザー有無を取得します。
   *
   * <p>取得に失敗した場合はトップページやログイン画面を安全に継続表示するため、ステータス {@code "DOWN"}・登録済みユーザーあり（{@code
   * true}）のフェイルセーフ値を返します。
   *
   * @return 稼働状態および登録済みユーザー有無
   */
  public HealthStatusDto getHealthStatus() {
    try {
      Map<String, Object> response =
          restClient
              .get()
              .uri("/api/health")
              .retrieve()
              .body(new ParameterizedTypeReference<Map<String, Object>>() {});
      String status =
          (response != null && response.get("status") != null)
              ? String.valueOf(response.get("status"))
              : "UNKNOWN";
      // フィールド欠損時は安全側（新規登録ボタン非表示）として true 扱いにする
      boolean hasUsers = true;
      if (response != null && response.get("hasUsers") instanceof Boolean flag) {
        hasUsers = flag;
      }
      return new HealthStatusDto(status, hasUsers);
    } catch (Exception ex) {
      // 画面表示自体は継続させるため、ヘルスチェック失敗時は例外を送出せず安全側フェイルセーフを返す
      return new HealthStatusDto("DOWN", true);
    }
  }

  /**
   * ユーザー名とパスワードでバックエンドへログインします。
   *
   * @param request ログインリクエスト
   * @return 発行された JWT とユーザー情報を含む認証レスポンス
   */
  public AuthResponse login(LoginRequest request) {
    return executeAllowing401(
        () ->
            restClient
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AuthResponse.class));
  }

  /**
   * 新規ユーザーを登録します。
   *
   * @param request ユーザー登録リクエスト
   * @return 発行された JWT とユーザー情報を含む認証レスポンス
   */
  public AuthResponse register(RegisterRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AuthResponse.class));
  }

  /**
   * 認証中ユーザー自身の情報を取得します。
   *
   * @param token JWT アクセストークン
   * @return ユーザー情報
   */
  public UserDto getMe(String token) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(UserDto.class));
  }

  /**
   * 登録済みユーザー一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @return ユーザー一覧
   */
  public List<UserDto> listUsers(String token) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/users")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<UserDto>>() {}));
  }

  /**
   * 管理者権限により、指定ユーザーのパスワードを一時パスワードへ初期化します。
   *
   * @param token JWT アクセストークン
   * @param userId 初期化対象ユーザー ID
   * @return 初期化結果（一時パスワードを含む）
   */
  public PasswordResetResponseDto resetUserPassword(String token, Long userId) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/users/{id}/reset-password", userId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(PasswordResetResponseDto.class));
  }

  /**
   * 閲覧可能なチケットテンプレート一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId 対象プロジェクト ID（任意）
   * @param activeOnly 有効なもののみ取得する場合は {@code true}
   * @return テンプレート一覧
   */
  public List<IssueTemplateDto> listIssueTemplates(
      String token, Long projectId, boolean activeOnly) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder =
                          uriBuilder
                              .path("/api/issue-templates")
                              .queryParam("activeOnly", activeOnly);
                      Optional.ofNullable(projectId)
                          .ifPresent(v -> builder.queryParam("projectId", v));
                      return builder.build();
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<IssueTemplateDto>>() {}));
  }

  /**
   * 指定 ID のチケットテンプレート詳細を取得します。
   *
   * @param token JWT アクセストークン
   * @param id テンプレート ID
   * @return テンプレート詳細
   */
  public IssueTemplateDto getIssueTemplate(String token, Long id) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/issue-templates/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(IssueTemplateDto.class));
  }

  /**
   * 新しいチケットテンプレートを作成します。
   *
   * @param token JWT アクセストークン
   * @param request 作成リクエスト
   * @return 作成されたテンプレート
   */
  public IssueTemplateDto createIssueTemplate(String token, IssueTemplateRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issue-templates")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(IssueTemplateDto.class));
  }

  /**
   * 既存のチケットテンプレートを更新します。
   *
   * @param token JWT アクセストークン
   * @param id テンプレート ID
   * @param request 更新リクエスト
   * @return 更新後のテンプレート
   */
  public IssueTemplateDto updateIssueTemplate(String token, Long id, IssueTemplateRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/issue-templates/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(IssueTemplateDto.class));
  }

  /**
   * 指定されたチケットテンプレートを削除します。
   *
   * @param token JWT アクセストークン
   * @param id テンプレート ID
   */
  public void deleteIssueTemplate(String token, Long id) {
    execute(
        () -> {
          restClient
              .delete()
              .uri("/api/issue-templates/{id}", id)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .toBodilessEntity();
          return null;
        });
  }

  /**
   * テンプレートから複数チケットを一括起票します。
   *
   * @param token JWT アクセストークン
   * @param templateId テンプレート ID
   * @param request 一括起票リクエスト
   * @return 作成結果
   */
  public BulkIssueCreateResponseDto bulkCreateIssues(
      String token, Long templateId, BulkIssueCreateRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issue-templates/{id}/bulk-create", templateId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(BulkIssueCreateResponseDto.class));
  }

  /**
   * 登録済みユーザーグループ一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @return ユーザーグループ一覧
   */
  public List<UserGroupDto> listGroups(String token) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/groups")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<UserGroupDto>>() {}));
  }

  /**
   * 新規ユーザーグループを作成します（システム管理者専用）。
   *
   * @param token JWT アクセストークン
   * @param request グループ作成リクエスト
   * @return 作成されたグループ情報
   */
  public UserGroupDto createGroup(String token, GroupRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/groups")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(UserGroupDto.class));
  }

  /**
   * 既存のユーザーグループを更新します（システム管理者専用）。
   *
   * @param token JWT アクセストークン
   * @param groupId グループ ID
   * @param request グループ更新リクエスト
   * @return 更新されたグループ情報
   */
  public UserGroupDto updateGroup(String token, Long groupId, GroupRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/groups/{groupId}", groupId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(UserGroupDto.class));
  }

  /**
   * 既存のユーザーグループを削除します（システム管理者専用）。
   *
   * @param token JWT アクセストークン
   * @param groupId グループ ID
   */
  public void deleteGroup(String token, Long groupId) {
    execute(
        () -> {
          restClient
              .delete()
              .uri("/api/groups/{groupId}", groupId)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .toBodilessEntity();
          return null;
        });
  }

  /**
   * グループへメンバーを追加します（システム管理者専用）。
   *
   * @param token JWT アクセストークン
   * @param groupId グループ ID
   * @param userId 追加対象ユーザー ID
   */
  public void addGroupMember(String token, Long groupId, Long userId) {
    execute(
        () -> {
          restClient
              .post()
              .uri("/api/groups/{groupId}/members/{userId}", groupId, userId)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .toBodilessEntity();
          return null;
        });
  }

  /**
   * グループからメンバーを除外します（システム管理者専用）。
   *
   * @param token JWT アクセストークン
   * @param groupId グループ ID
   * @param userId 除外対象ユーザー ID
   */
  public void removeGroupMember(String token, Long groupId, Long userId) {
    execute(
        () -> {
          restClient
              .delete()
              .uri("/api/groups/{groupId}/members/{userId}", groupId, userId)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .toBodilessEntity();
          return null;
        });
  }

  /**
   * 画面選択項目用のマスタデータ（トラッカー・ステータス・優先度・ロール）を取得します。
   *
   * @param token JWT アクセストークン
   * @return マスタデータ一覧
   */
  public MasterResponse getMasters(String token) {
    // PERF-M1: 変更頻度の低いマスタデータに短期 TTL（60秒）キャッシュを適用して直列 API 呼び出しを削減する
    long now = System.currentTimeMillis();
    CachedMasters current = this.cachedMasters;
    if (current != null && now < current.expiresAtMillis()) {
      return current.value();
    }
    MasterResponse fetched =
        execute(
            () ->
                restClient
                    .get()
                    .uri("/api/masters")
                    .header(HttpHeaders.AUTHORIZATION, bearer(token))
                    .retrieve()
                    .body(MasterResponse.class));
    if (fetched != null) {
      this.cachedMasters = new CachedMasters(fetched, now + MASTERS_CACHE_TTL_MILLIS);
    }
    return fetched;
  }

  /**
   * 参照可能なプロジェクト一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @return プロジェクト一覧
   */
  public List<ProjectDto> listProjects(String token) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<ProjectDto>>() {}));
  }

  /**
   * 指定 ID のプロジェクト詳細を取得します。
   *
   * @param token JWT アクセストークン
   * @param id プロジェクト ID
   * @return プロジェクト詳細
   */
  public ProjectDto getProject(String token, Long id) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(ProjectDto.class));
  }

  /**
   * 新しいプロジェクトを作成します。
   *
   * @param token JWT アクセストークン
   * @param request プロジェクト作成リクエスト
   * @return 作成されたプロジェクト情報
   */
  public ProjectDto createProject(String token, ProjectRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ProjectDto.class));
  }

  /**
   * 指定 ID のプロジェクトを更新します。
   *
   * @param token JWT アクセストークン
   * @param id プロジェクト ID
   * @param request プロジェクト更新リクエスト
   * @return 更新後のプロジェクト情報
   */
  public ProjectDto updateProject(String token, Long id, ProjectRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/projects/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ProjectDto.class));
  }

  /**
   * 指定 ID のプロジェクトを削除します。
   *
   * @param token JWT アクセストークン
   * @param id プロジェクト ID
   */
  public void deleteProject(String token, Long id) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/projects/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * 指定プロジェクトに所属するメンバー一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @return プロジェクトメンバー一覧
   */
  public List<ProjectMemberDto> listProjectMembers(String token, Long projectId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects/{projectId}/members", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<ProjectMemberDto>>() {}));
  }

  /**
   * プロジェクトメンバーの登録またはロール更新を行います。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param request メンバーおよびロール設定リクエスト
   * @return 更新後のプロジェクトメンバー情報
   */
  public ProjectMemberDto upsertProjectMember(
      String token, Long projectId, ProjectMemberRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/projects/{projectId}/members", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ProjectMemberDto.class));
  }

  /**
   * 指定プロジェクトからメンバーを削除します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param userId 削除対象ユーザー ID
   */
  public void removeProjectMember(String token, Long projectId, Long userId) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/projects/{projectId}/members/{userId}", projectId, userId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * 指定プロジェクトのバージョン一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @return バージョン一覧
   */
  public List<VersionDto> listVersions(String token, Long projectId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects/{projectId}/versions", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<VersionDto>>() {}));
  }

  /**
   * 指定プロジェクトに新しいバージョンを作成します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param request バージョン作成リクエスト
   * @return 作成されたバージョン情報
   */
  public VersionDto createVersion(String token, Long projectId, VersionRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/projects/{projectId}/versions", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(VersionDto.class));
  }

  /**
   * 指定プロジェクトの既存バージョンを更新します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param versionId バージョン ID
   * @param request バージョン更新リクエスト
   * @return 更新後のバージョン情報
   */
  public VersionDto updateVersion(
      String token, Long projectId, Long versionId, VersionRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/projects/{projectId}/versions/{versionId}", projectId, versionId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(VersionDto.class));
  }

  /**
   * 指定プロジェクトの既存バージョン（マイルストーン）のステータスのみを更新します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param versionId バージョン ID
   * @param status 変更後ステータス（OPEN / LOCKED / CLOSED）
   * @return 更新後のバージョン情報
   */
  public VersionDto updateVersionStatus(
      String token, Long projectId, Long versionId, String status) {
    return execute(
        () ->
            restClient
                .patch()
                .uri("/api/projects/{projectId}/versions/{versionId}/status", projectId, versionId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(new VersionStatusUpdateRequest(status))
                .retrieve()
                .body(VersionDto.class));
  }

  /**
   * 指定条件でチケットをページング検索します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param size 1 ページあたりの件数
   * @return チケット検索結果ページ
   */
  public PageDto<IssueDto> searchIssues(
      String token,
      Long projectId,
      Long statusId,
      Long trackerId,
      Long priorityId,
      String keyword,
      int page,
      int size) {
    return searchIssues(
        token, projectId, statusId, trackerId, priorityId, null, null, keyword, page, size);
  }

  /**
   * 指定条件（担当グループ・未設定条件を含む）でチケットをページング検索します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param keyword 検索キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param size 1 ページあたりの件数
   * @return チケット検索結果ページ
   */
  public PageDto<IssueDto> searchIssues(
      String token,
      Long projectId,
      Long statusId,
      Long trackerId,
      Long priorityId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      String keyword,
      int page,
      int size) {
    return searchIssues(
        token,
        projectId,
        statusId,
        null,
        trackerId,
        priorityId,
        assigneeGroupId,
        unassignedGroup,
        keyword,
        page,
        size);
  }

  /**
   * 指定条件（未クローズ条件・担当グループ条件を含む）でチケットをページング検索します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param openOnly 未クローズのチケットのみ抽出する場合は true（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param keyword 検索キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param size 1 ページあたりの件数
   * @return チケット検索結果ページ
   */
  public PageDto<IssueDto> searchIssues(
      String token,
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      String keyword,
      int page,
      int size) {
    return searchIssues(
        token,
        projectId,
        statusId,
        openOnly,
        trackerId,
        priorityId,
        null,
        assigneeGroupId,
        unassignedGroup,
        null,
        keyword,
        page,
        size);
  }

  /**
   * 指定条件（未クローズ条件・統合担当者／未割り当て条件を含む）でチケットをページング検索します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param openOnly 未クローズのチケットのみ抽出する場合は true（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当者ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param unassigned 個人ユーザー・担当グループのいずれも未設定のチケットのみ抽出する場合は true（任意）
   * @param keyword 検索キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param size 1 ページあたりの件数
   * @return チケット検索結果ページ
   */
  public PageDto<IssueDto> searchIssues(
      String token,
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      Boolean unassigned,
      String keyword,
      int page,
      int size) {
    return searchIssues(
        token,
        projectId,
        statusId,
        openOnly,
        trackerId,
        priorityId,
        assigneeId,
        assigneeGroupId,
        unassignedGroup,
        unassigned,
        keyword,
        null,
        page,
        size);
  }

  /**
   * 指定条件（未クローズ・個人担当者・担当グループ・未割り当て・親子階層並べ替え条件を含む）でチケットをページング検索します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param openOnly 未クローズのチケットのみ抽出する場合は {@code true}（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当者ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は {@code true}（任意）
   * @param unassigned 個人ユーザー・担当グループのいずれも未設定のチケットのみ抽出する場合は {@code true}（任意）
   * @param keyword 検索キーワード（任意）
   * @param hierarchical 親子階層順で並べ替える場合は {@code true}（任意）
   * @param page ページ番号（0 始まり）
   * @param size 1 ページあたりの件数
   * @return チケット検索結果ページ
   */
  public PageDto<IssueDto> searchIssues(
      String token,
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      Boolean unassigned,
      String keyword,
      Boolean hierarchical,
      int page,
      int size) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder =
                          uriBuilder
                              .path("/api/issues")
                              .queryParam("page", page)
                              .queryParam("size", size)
                              .queryParam("sort", "updatedAt,desc");
                      Optional.ofNullable(projectId)
                          .ifPresent(v -> builder.queryParam("projectId", v));
                      Optional.ofNullable(statusId)
                          .ifPresent(v -> builder.queryParam("statusId", v));
                      if (Boolean.TRUE.equals(openOnly)) {
                        builder.queryParam("openOnly", true);
                      }
                      Optional.ofNullable(trackerId)
                          .ifPresent(v -> builder.queryParam("trackerId", v));
                      Optional.ofNullable(priorityId)
                          .ifPresent(v -> builder.queryParam("priorityId", v));
                      Optional.ofNullable(assigneeId)
                          .ifPresent(v -> builder.queryParam("assigneeId", v));
                      Optional.ofNullable(assigneeGroupId)
                          .ifPresent(v -> builder.queryParam("assigneeGroupId", v));
                      if (Boolean.TRUE.equals(unassignedGroup)) {
                        builder.queryParam("unassignedGroup", true);
                      }
                      if (Boolean.TRUE.equals(unassigned)) {
                        builder.queryParam("unassigned", true);
                      }
                      if (Boolean.TRUE.equals(hierarchical)) {
                        builder.queryParam("hierarchical", true);
                      }
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      if (keyword != null && !keyword.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "keyword", keyword);
                      }
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<PageDto<IssueDto>>() {}));
  }

  /**
   * 指定条件に一致するガントチャート描画データ一式を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param openOnly 未クローズのみ抽出する場合は {@code true}（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当者ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は {@code true}（任意）
   * @param unassigned 個人ユーザー・担当グループのいずれも未設定のみ抽出する場合は {@code true}（任意）
   * @param versionId バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @return ガントチャート描画データ一式
   */
  /** 指定条件に一致するガントチャート描画データ一式を取得します（既定表示件数）。 */
  public GanttResponseDto getGantt(
      String token,
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      Boolean unassigned,
      Long versionId,
      String keyword) {
    return getGantt(
        token,
        projectId,
        statusId,
        openOnly,
        trackerId,
        priorityId,
        assigneeId,
        assigneeGroupId,
        unassignedGroup,
        unassigned,
        versionId,
        keyword,
        null);
  }

  /**
   * 指定条件および表示件数上限に一致するガントチャート描画データ一式を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param openOnly 未クローズのみ抽出する場合は {@code true}（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当者ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は {@code true}（任意）
   * @param unassigned 個人ユーザー・担当グループのいずれも未設定のチケットのみ抽出する場合は {@code true}（任意）
   * @param versionId バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param limit 表示件数上限（任意）
   * @return ガントチャート描画データ一式
   */
  public GanttResponseDto getGantt(
      String token,
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      Boolean unassigned,
      Long versionId,
      String keyword,
      Integer limit) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/gantt");
                      Optional.ofNullable(projectId)
                          .ifPresent(v -> builder.queryParam("projectId", v));
                      Optional.ofNullable(statusId)
                          .ifPresent(v -> builder.queryParam("statusId", v));
                      if (Boolean.TRUE.equals(openOnly)) {
                        builder.queryParam("openOnly", true);
                      }
                      Optional.ofNullable(trackerId)
                          .ifPresent(v -> builder.queryParam("trackerId", v));
                      Optional.ofNullable(priorityId)
                          .ifPresent(v -> builder.queryParam("priorityId", v));
                      Optional.ofNullable(assigneeId)
                          .ifPresent(v -> builder.queryParam("assigneeId", v));
                      Optional.ofNullable(assigneeGroupId)
                          .ifPresent(v -> builder.queryParam("assigneeGroupId", v));
                      if (Boolean.TRUE.equals(unassignedGroup)) {
                        builder.queryParam("unassignedGroup", true);
                      }
                      if (Boolean.TRUE.equals(unassigned)) {
                        builder.queryParam("unassigned", true);
                      }
                      Optional.ofNullable(versionId)
                          .ifPresent(v -> builder.queryParam("versionId", v));
                      Optional.ofNullable(limit).ifPresent(v -> builder.queryParam("limit", v));
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      if (keyword != null && !keyword.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "keyword", keyword);
                      }
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(GanttResponseDto.class));
  }

  /**
   * ログインユーザー向けのマイページ集約データ（サマリー件数および担当・期限間近・ウォッチ中チケット）を取得します。
   *
   * @param token JWT アクセストークン
   * @return マイページ集約データ
   */
  public MyPageResponseDto getMyPage(String token) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/mypage")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(MyPageResponseDto.class));
  }

  /**
   * 指定プロジェクトのロードマップ集約データ（バージョン別進捗・達成状況・工数予実・配下チケット）を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param includeClosed 完了済みバージョンを含めるか
   * @param trackerId 絞り込み対象トラッカー ID（任意）
   * @return ロードマップ集約データ
   */
  public RoadmapResponseDto getProjectRoadmap(
      String token, Long projectId, boolean includeClosed, Long trackerId) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder =
                          uriBuilder
                              .path("/api/projects/{projectId}/roadmap")
                              .queryParam("includeClosed", includeClosed);
                      Optional.ofNullable(trackerId)
                          .ifPresent(v -> builder.queryParam("trackerId", v));
                      return builder.build(projectId);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(RoadmapResponseDto.class));
  }

  /**
   * 閲覧権限のあるプロジェクトの活動（アクティビティ）タイムラインを取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param types イベント種別一覧（任意）
   * @param from 集計開始日（任意）
   * @param to 集計終了日（任意）
   * @param limit 最大取得件数（任意）
   * @return 活動タイムライン集約データ
   */
  public ActivityResponseDto getActivities(
      String token,
      Long projectId,
      List<String> types,
      LocalDate from,
      LocalDate to,
      Integer limit) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/activities");
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      Optional.ofNullable(projectId)
                          .ifPresent(v -> builder.queryParam("projectId", v));
                      if (types != null) {
                        for (String t : types) {
                          if (t != null && !t.isBlank()) {
                            addEncodedQueryParam(builder, uriVars, "types", t.trim());
                          }
                        }
                      }
                      Optional.ofNullable(from).ifPresent(v -> builder.queryParam("from", v));
                      Optional.ofNullable(to).ifPresent(v -> builder.queryParam("to", v));
                      Optional.ofNullable(limit).ifPresent(v -> builder.queryParam("limit", v));
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(ActivityResponseDto.class));
  }

  /**
   * 指定チケットの添付ファイルメタデータ一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @return 添付ファイルメタデータ一覧
   */
  public List<IssueAttachmentDto> listIssueAttachments(String token, Long issueId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/issues/{issueId}/attachments", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<IssueAttachmentDto>>() {}));
  }

  /**
   * 指定チケットへファイルを添付します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param file アップロードファイル
   * @param description 任意の説明文
   * @return 登録された添付ファイルメタデータ
   */
  public IssueAttachmentDto uploadIssueAttachment(
      String token, Long issueId, MultipartFile file, String description) {
    byte[] bytes;
    try {
      bytes = file.getBytes();
    } catch (java.io.IOException ex) {
      throw new BackendApiException(400, MessageResolver.msg("attachment.error.readFailed"));
    }
    String originalName =
        file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.bin";
    ByteArrayResource resource =
        new ByteArrayResource(bytes) {
          @Override
          public String getFilename() {
            return originalName;
          }
        };
    HttpHeaders fileHeaders = new HttpHeaders();
    String contentType = file.getContentType();
    if (contentType != null && !contentType.isBlank()) {
      fileHeaders.setContentType(MediaType.parseMediaType(contentType));
    }
    MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
    body.add("file", new HttpEntity<>(resource, fileHeaders));
    if (description != null && !description.isBlank()) {
      body.add("description", description.trim());
    }
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues/{issueId}/attachments", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(IssueAttachmentDto.class));
  }

  /**
   * 添付ファイルのバイナリ本体とヘッダーを取得します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param attachmentId 添付ファイル ID
   * @param inline インラインプレビュー要求か
   * @return バイナリレスポンス
   */
  public ResponseEntity<byte[]> downloadIssueAttachment(
      String token, Long issueId, Long attachmentId, boolean inline) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder ->
                        uriBuilder
                            .path("/api/issues/{issueId}/attachments/{attachmentId}/download")
                            .queryParam("inline", inline)
                            .build(issueId, attachmentId))
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toEntity(byte[].class));
  }

  /**
   * 添付ファイルを削除します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param attachmentId 添付ファイル ID
   */
  public void deleteIssueAttachment(String token, Long issueId, Long attachmentId) {
    execute(
        () -> {
          restClient
              .delete()
              .uri("/api/issues/{issueId}/attachments/{attachmentId}", issueId, attachmentId)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .toBodilessEntity();
          return null;
        });
  }

  /**
   * 祝日・休日一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param year 絞り込み対象年（任意）
   * @return 祝日・休日一覧
   */
  public List<HolidayDto> listHolidays(String token, Integer year) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/holidays");
                      Optional.ofNullable(year).ifPresent(v -> builder.queryParam("year", v));
                      return builder.build();
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<HolidayDto>>() {}));
  }

  /**
   * 祝日・休日を新規登録します（システム管理者専用）。
   *
   * @param token JWT アクセストークン
   * @param request 登録リクエスト
   * @return 登録された祝日・休日
   */
  public HolidayDto createHoliday(String token, HolidayRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/holidays")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(HolidayDto.class));
  }

  /**
   * 祝日・休日を更新します（システム管理者専用）。
   *
   * @param token JWT アクセストークン
   * @param id 祝日 ID
   * @param request 更新リクエスト
   * @return 更新後の祝日・休日
   */
  public HolidayDto updateHoliday(String token, Long id, HolidayRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/holidays/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(HolidayDto.class));
  }

  /**
   * 祝日・休日を削除します（システム管理者専用）。
   *
   * @param token JWT アクセストークン
   * @param id 祝日 ID
   */
  public void deleteHoliday(String token, Long id) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/holidays/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * 指定 ID のチケット詳細を取得します。
   *
   * @param token JWT アクセストークン
   * @param id チケット ID
   * @return チケット詳細
   */
  public IssueDto getIssue(String token, Long id) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/issues/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(IssueDto.class));
  }

  /**
   * 新しいチケットを作成します。
   *
   * @param token JWT アクセストークン
   * @param request チケット作成リクエスト
   * @return 作成されたチケット情報
   */
  public IssueDto createIssue(String token, IssueRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(IssueDto.class));
  }

  /**
   * 指定 ID のチケットを更新します。
   *
   * @param token JWT アクセストークン
   * @param id チケット ID
   * @param request チケット更新リクエスト
   * @return 更新後のチケット情報
   */
  public IssueDto updateIssue(String token, Long id, IssueRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/issues/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(IssueDto.class));
  }

  /**
   * 指定 ID のチケットを削除します。
   *
   * @param token JWT アクセストークン
   * @param id チケット ID
   */
  public void deleteIssue(String token, Long id) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/issues/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * 指定チケットの更新履歴（コメント・変更差分）一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @return 更新履歴一覧
   */
  public List<IssueJournalDto> listJournals(String token, Long issueId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/issues/{id}/journals", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<IssueJournalDto>>() {}));
  }

  /**
   * 指定チケットにコメントを追加します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param notes コメント本文
   * @return 登録された更新履歴情報
   */
  public IssueJournalDto addComment(String token, Long issueId, String notes) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues/{id}/journals", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("notes", notes))
                .retrieve()
                .body(IssueJournalDto.class));
  }

  /**
   * 指定チケットの投稿済みコメントを編集します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param journalId 履歴（コメント）ID
   * @param notes 更新後のコメント本文
   * @return 更新後の更新履歴情報
   */
  public IssueJournalDto updateJournal(String token, Long issueId, Long journalId, String notes) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/issues/{issueId}/journals/{journalId}", issueId, journalId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("notes", notes))
                .retrieve()
                .body(IssueJournalDto.class));
  }

  /**
   * 指定チケットの投稿済みコメントを削除します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param journalId 履歴（コメント）ID
   */
  public void deleteJournal(String token, Long issueId, Long journalId) {
    execute(
        () -> {
          restClient
              .delete()
              .uri("/api/issues/{issueId}/journals/{journalId}", issueId, journalId)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .toBodilessEntity();
          return null;
        });
  }

  /**
   * 指定チケットに紐づく関連チケット一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @return 関連チケット一覧
   */
  public List<IssueRelationDto> listRelations(String token, Long issueId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/issues/{id}/relations", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<IssueRelationDto>>() {}));
  }

  /**
   * 指定チケットへ関連チケットを追加します。
   *
   * @param token JWT アクセストークン
   * @param issueId 関連元チケット ID
   * @param issueToId 関連先チケット ID
   * @param relationType 関連種別
   * @return 登録された関連チケット情報
   */
  public IssueRelationDto addRelation(
      String token, Long issueId, Long issueToId, String relationType) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues/{id}/relations", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("issueToId", issueToId, "relationType", relationType))
                .retrieve()
                .body(IssueRelationDto.class));
  }

  /**
   * 指定チケットから関連チケットを削除します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param relationId 関連 ID
   */
  public void deleteRelation(String token, Long issueId, Long relationId) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/issues/{id}/relations/{relationId}", issueId, relationId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * 指定チケットのウォッチャー一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @return ウォッチャー一覧
   */
  public List<IssueWatcherDto> listWatchers(String token, Long issueId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/issues/{id}/watchers", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<IssueWatcherDto>>() {}));
  }

  /**
   * 指定チケットにウォッチャーを追加します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param userId 追加対象ユーザー ID
   * @return 追加されたウォッチャー情報
   */
  public IssueWatcherDto addWatcher(String token, Long issueId, Long userId) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues/{id}/watchers/{userId}", issueId, userId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(IssueWatcherDto.class));
  }

  /**
   * 指定チケットからウォッチャーを削除します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @param userId 削除対象ユーザー ID
   */
  public void removeWatcher(String token, Long issueId, Long userId) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/issues/{id}/watchers/{userId}", issueId, userId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * 指定条件で作業時間記録をページング検索します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param from 検索開始日（任意）
   * @param to 検索終了日（任意）
   * @param page ページ番号（0 始まり）
   * @param size 1 ページあたりの件数
   * @return 作業時間記録検索結果ページ
   */
  public PageDto<TimeEntryDto> searchTimeEntries(
      String token, Long projectId, LocalDate from, LocalDate to, int page, int size) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder =
                          uriBuilder
                              .path("/api/time-entries")
                              .queryParam("page", page)
                              .queryParam("size", size)
                              .queryParam("sort", "spentOn,desc");
                      Optional.ofNullable(projectId)
                          .ifPresent(v -> builder.queryParam("projectId", v));
                      Optional.ofNullable(from).ifPresent(v -> builder.queryParam("from", v));
                      Optional.ofNullable(to).ifPresent(v -> builder.queryParam("to", v));
                      return builder.build();
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<PageDto<TimeEntryDto>>() {}));
  }

  /**
   * 指定条件の作業時間合計および件数を集計します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param from 集計開始日（任意）
   * @param to 集計終了日（任意）
   * @return 作業時間集計結果
   */
  public TimeSummaryDto summarizeTimeEntries(
      String token, Long projectId, LocalDate from, LocalDate to) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/time-entries/summary");
                      Optional.ofNullable(projectId)
                          .ifPresent(v -> builder.queryParam("projectId", v));
                      Optional.ofNullable(from).ifPresent(v -> builder.queryParam("from", v));
                      Optional.ofNullable(to).ifPresent(v -> builder.queryParam("to", v));
                      return builder.build();
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(TimeSummaryDto.class));
  }

  /**
   * 新しい作業時間記録を作成します。
   *
   * @param token JWT アクセストークン
   * @param request 作業時間記録リクエスト
   * @return 作成された作業時間記録
   */
  public TimeEntryDto createTimeEntry(String token, TimeEntryRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/time-entries")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(TimeEntryDto.class));
  }

  /**
   * 指定 ID の作業時間記録を更新します。
   *
   * @param token JWT アクセストークン
   * @param id 作業時間記録 ID
   * @param request 作業時間記録更新リクエスト
   * @return 更新後の作業時間記録
   */
  public TimeEntryDto updateTimeEntry(String token, Long id, TimeEntryRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/time-entries/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(TimeEntryDto.class));
  }

  /**
   * 指定 ID の作業時間記録を削除します。
   *
   * @param token JWT アクセストークン
   * @param id 作業時間記録 ID
   */
  public void deleteTimeEntry(String token, Long id) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/time-entries/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * ログイン中ユーザー自身のプロフィールおよび参加プロジェクトのロール情報を取得します。
   *
   * @param token JWT アクセストークン
   * @return プロフィール統合レスポンス
   */
  public UserProfileResponseDto getUserProfile(String token) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/users/me/profile")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(UserProfileResponseDto.class));
  }

  /**
   * ログイン中ユーザー自身の基本情報およびシステム権限（降格のみ）を更新します。
   *
   * @param token JWT アクセストークン
   * @param request プロフィール更新リクエスト
   * @return 更新後のユーザー情報
   */
  public UserDto updateProfile(String token, UpdateProfileRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(UserDto.class));
  }

  /**
   * ログイン中ユーザー自身のパスワードを変更します。
   *
   * @param token JWT アクセストークン
   * @param request パスワード変更リクエスト
   */
  public void changePassword(String token, ChangePasswordRequest request) {
    executeVoid(
        () ->
            restClient
                .put()
                .uri("/api/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * ログイン中ユーザーの参加プロジェクトに対して下位または同等のロールを追加します。
   *
   * @param token JWT アクセストークン
   * @param projectId 対象プロジェクトID
   * @param request ロール追加リクエスト
   * @return 更新後のプロジェクトロールサマリ
   */
  public ProjectRoleSummaryDto addMyProjectRole(
      String token, Long projectId, AddProjectRoleRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/users/me/projects/{projectId}/roles", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ProjectRoleSummaryDto.class));
  }

  /**
   * 選択された複数チケットを一括更新します。
   *
   * @param token JWT 認証トークン
   * @param request 一括編集リクエスト
   * @return 一括編集結果 DTO
   */
  public IssueBulkEditResponseDto bulkEditIssues(String token, IssueBulkEditRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues/bulk-edit")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(IssueBulkEditResponseDto.class));
  }

  /**
   * 選択された複数チケットの CSV エクスポート用データを取得します。
   *
   * @param token JWT 認証トークン
   * @param issueIds 対象チケット ID 一覧
   * @return エクスポート用行 DTO 一覧
   */
  public List<IssueExportRowDto> exportIssues(String token, List<Long> issueIds) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues/export")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(new IssueExportRequest(issueIds))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {}));
  }

  /**
   * CSV 解析済みのチケットデータを一括インポートします。
   *
   * @param token JWT 認証トークン
   * @param request CSV インポートリクエスト
   * @return インポート結果 DTO
   */
  public IssueCsvImportResponseDto importIssuesCsv(String token, IssueCsvImportRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(IssueCsvImportResponseDto.class));
  }

  /** Bearer 認証ヘッダ値を生成します。 */
  private String bearer(String token) {
    return "Bearer " + token;
  }

  /**
   * 指定プロジェクトの GitHub リポジトリ連携設定を取得します。未登録（404）の場合は {@code null} を返します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @return 連携リポジトリ設定（未登録時は {@code null}）
   */
  public ProjectRepositoryDto getProjectRepository(String token, Long projectId) {
    try {
      return execute(
          () ->
              restClient
                  .get()
                  .uri("/api/projects/{projectId}/repository", projectId)
                  .header(HttpHeaders.AUTHORIZATION, bearer(token))
                  .retrieve()
                  .body(ProjectRepositoryDto.class));
    } catch (BackendApiException ex) {
      if (ex.getStatusCode() == 404) {
        return null;
      }
      throw ex;
    }
  }

  /**
   * 指定プロジェクトの GitHub リポジトリ連携設定を登録または更新します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param request 連携設定リクエスト
   * @return 保存後の連携リポジトリ設定
   */
  public ProjectRepositoryDto upsertProjectRepository(
      String token, Long projectId, ProjectRepositoryRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/projects/{projectId}/repository", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ProjectRepositoryDto.class));
  }

  /**
   * 指定プロジェクトの GitHub リポジトリ連携設定を削除します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   */
  public void deleteProjectRepository(String token, Long projectId) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/projects/{projectId}/repository", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * 登録済み GitHub リポジトリへの接続テストを実行します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @return 接続テスト結果
   */
  public RepositoryConnectionTestDto testProjectRepository(String token, Long projectId) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/projects/{projectId}/repository/test", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(RepositoryConnectionTestDto.class));
  }

  /**
   * 指定プロジェクトの連携リポジトリに取り込まれたコミット一覧をページング取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param page ページ番号（0 始まり）
   * @param size 1 ページあたりの件数
   * @return コミット一覧ページ
   */
  public PageDto<RepositoryCommitDto> listProjectCommits(
      String token, Long projectId, int page, int size) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    "/api/projects/{projectId}/repository/commits?page={page}&size={size}",
                    projectId,
                    page,
                    size)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<PageDto<RepositoryCommitDto>>() {}));
  }

  /**
   * 指定チケットに紐づく関連コミット一覧を取得します。
   *
   * @param token JWT アクセストークン
   * @param issueId チケット ID
   * @return 関連コミット一覧
   */
  public List<RepositoryCommitDto> listIssueCommits(String token, Long issueId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/issues/{issueId}/commits", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<RepositoryCommitDto>>() {}));
  }

  /**
   * 指定条件でカレンダー描画用データ一式を取得します。
   *
   * @param token JWT アクセストークン
   * @param view 表示モード（"month" または "week"、任意）
   * @param year 表示年（任意）
   * @param month 表示月（任意）
   * @param date 基準日（任意）
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param openOnly 未クローズのみ抽出する場合は true（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassigned 未割り当てのみ抽出する場合は true（任意）
   * @param versionId バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param limit 表示上限件数（任意）
   * @return カレンダー描画データレスポンス
   */
  public CalendarResponseDto getCalendar(
      String token,
      String view,
      Integer year,
      Integer month,
      LocalDate date,
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassigned,
      Long versionId,
      String keyword,
      Integer limit) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/calendar");
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      if (view != null && !view.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "view", view.trim());
                      }
                      if (year != null) {
                        builder.queryParam("year", year);
                      }
                      if (month != null) {
                        builder.queryParam("month", month);
                      }
                      if (date != null) {
                        builder.queryParam("date", date.toString());
                      }
                      if (projectId != null) {
                        builder.queryParam("projectId", projectId);
                      }
                      if (statusId != null) {
                        builder.queryParam("statusId", statusId);
                      }
                      if (openOnly != null) {
                        builder.queryParam("openOnly", openOnly);
                      }
                      if (trackerId != null) {
                        builder.queryParam("trackerId", trackerId);
                      }
                      if (priorityId != null) {
                        builder.queryParam("priorityId", priorityId);
                      }
                      if (assigneeId != null) {
                        builder.queryParam("assigneeId", assigneeId);
                      }
                      if (assigneeGroupId != null) {
                        builder.queryParam("assigneeGroupId", assigneeGroupId);
                      }
                      if (unassigned != null) {
                        builder.queryParam("unassigned", unassigned);
                      }
                      if (versionId != null) {
                        builder.queryParam("versionId", versionId);
                      }
                      if (keyword != null && !keyword.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "keyword", keyword.trim());
                      }
                      if (limit != null) {
                        builder.queryParam("limit", limit);
                      }
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(CalendarResponseDto.class));
  }

  /**
   * 指定条件でカンバンボード描画用データ一式を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassigned 未割り当てのみ抽出する場合は true（任意）
   * @param versionId バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param includeClosed クローズ済みステータス列を含める場合は true（任意）
   * @param limit 表示上限件数（任意）
   * @return カンバンボード描画データレスポンス
   */
  public KanbanResponseDto getKanban(
      String token,
      Long projectId,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassigned,
      Long versionId,
      String keyword,
      Boolean includeClosed,
      Integer limit) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/kanban");
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      if (projectId != null) {
                        builder.queryParam("projectId", projectId);
                      }
                      if (trackerId != null) {
                        builder.queryParam("trackerId", trackerId);
                      }
                      if (priorityId != null) {
                        builder.queryParam("priorityId", priorityId);
                      }
                      if (assigneeId != null) {
                        builder.queryParam("assigneeId", assigneeId);
                      }
                      if (assigneeGroupId != null) {
                        builder.queryParam("assigneeGroupId", assigneeGroupId);
                      }
                      if (unassigned != null) {
                        builder.queryParam("unassigned", unassigned);
                      }
                      if (versionId != null) {
                        builder.queryParam("versionId", versionId);
                      }
                      if (keyword != null && !keyword.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "keyword", keyword.trim());
                      }
                      if (includeClosed != null) {
                        builder.queryParam("includeClosed", includeClosed);
                      }
                      if (limit != null) {
                        builder.queryParam("limit", limit);
                      }
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(KanbanResponseDto.class));
  }

  /**
   * カンバンボードから対象チケットのステータスを移動（更新）します。
   *
   * @param token JWT アクセストークン
   * @param issueId 対象チケット ID
   * @param statusId 移動先ステータス ID
   * @return ステータス移動結果
   */
  public KanbanMoveResponseDto moveKanbanIssueStatus(String token, Long issueId, Long statusId) {
    return execute(
        () ->
            restClient
                .patch()
                .uri("/api/kanban/issues/{issueId}/status", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(new KanbanMoveRequest(statusId))
                .retrieve()
                .body(KanbanMoveResponseDto.class));
  }

  /**
   * 指定プロジェクトにおける実行ユーザーの Wiki 操作権限を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @return Wiki 操作権限
   */
  public WikiPermissionsDto getWikiPermissions(String token, Long projectId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects/{projectId}/wiki/permissions", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(WikiPermissionsDto.class));
  }

  /**
   * プロジェクトの Wiki ページ一覧（階層ツリー順）を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param q キーワード検索文字列（任意）
   * @return Wiki ページ一覧
   */
  public List<WikiPageListItemDto> listWikiPages(String token, Long projectId, String q) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/projects/{projectId}/wiki");
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      uriVars.put("projectId", projectId);
                      if (q != null && !q.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "q", q);
                      }
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<WikiPageListItemDto>>() {}));
  }

  /**
   * Wiki ページ詳細を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @return Wiki ページ詳細
   */
  public WikiPageDto getWikiPage(String token, Long projectId, Long pageId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects/{projectId}/wiki/{pageId}", projectId, pageId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(WikiPageDto.class));
  }

  /**
   * 新しい Wiki ページを作成します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param request 作成リクエスト
   * @return 作成された Wiki ページ詳細
   */
  public WikiPageDto createWikiPage(String token, Long projectId, WikiPageRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/projects/{projectId}/wiki", projectId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(WikiPageDto.class));
  }

  /**
   * 既存の Wiki ページを更新します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param request 更新リクエスト
   * @return 更新後の Wiki ページ詳細
   */
  public WikiPageDto updateWikiPage(
      String token, Long projectId, Long pageId, WikiPageRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/projects/{projectId}/wiki/{pageId}", projectId, pageId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(WikiPageDto.class));
  }

  /**
   * Wiki ページを削除します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   */
  public void deleteWikiPage(String token, Long projectId, Long pageId) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/projects/{projectId}/wiki/{pageId}", projectId, pageId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * Wiki ページの版履歴一覧を版番号降順で取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @return 版履歴一覧
   */
  public List<WikiRevisionDto> listWikiRevisions(String token, Long projectId, Long pageId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects/{projectId}/wiki/{pageId}/revisions", projectId, pageId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<List<WikiRevisionDto>>() {}));
  }

  /**
   * Wiki ページの指定過去版を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param version 版番号
   * @return 版履歴詳細
   */
  public WikiRevisionDto getWikiRevision(String token, Long projectId, Long pageId, int version) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    "/api/projects/{projectId}/wiki/{pageId}/revisions/{version}",
                    projectId,
                    pageId,
                    version)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(WikiRevisionDto.class));
  }

  /**
   * Wiki ページの 2 版間差分を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param fromVersion 比較元版番号
   * @param toVersion 比較先版番号
   * @return 差分レスポンス
   */
  public WikiDiffDto diffWikiRevisions(
      String token, Long projectId, Long pageId, int fromVersion, int toVersion) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder ->
                        uriBuilder
                            .path("/api/projects/{projectId}/wiki/{pageId}/diff")
                            .queryParam("fromVersion", fromVersion)
                            .queryParam("toVersion", toVersion)
                            .build(projectId, pageId))
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(WikiDiffDto.class));
  }

  /**
   * Wiki ページを指定過去版の内容へ復元します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param version 復元元の版番号
   * @return 復元後の Wiki ページ詳細
   */
  public WikiPageDto restoreWikiRevision(String token, Long projectId, Long pageId, int version) {
    return restoreWikiRevision(token, projectId, pageId, version, null);
  }

  /**
   * Wiki ページを指定過去版の内容へ楽観ロック付きで復元します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param version 復元元の版番号
   * @param expectedVersion 楽観ロック用の期待現在版番号（任意）
   * @return 復元後の Wiki ページ詳細
   */
  public WikiPageDto restoreWikiRevision(
      String token, Long projectId, Long pageId, int version, Integer expectedVersion) {
    return execute(
        () ->
            restClient
                .post()
                .uri(
                    uriBuilder -> {
                      var builder =
                          uriBuilder.path(
                              "/api/projects/{projectId}/wiki/{pageId}/revisions/{version}/restore");
                      if (expectedVersion != null) {
                        builder.queryParam("expectedVersion", expectedVersion);
                      }
                      return builder.build(projectId, pageId, version);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(WikiPageDto.class));
  }

  /**
   * Wiki ページをマークダウン形式でダウンロードします。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @return UTF-8 エンコード済みマークダウンバイト配列
   */
  public byte[] exportWikiPage(String token, Long projectId, Long pageId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects/{projectId}/wiki/{pageId}/export", projectId, pageId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(byte[].class));
  }

  /**
   * Wiki ページのマークダウンファイル本体とレスポンスヘッダー（Content-Disposition 含む）を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @return バイナリレスポンス
   */
  public ResponseEntity<byte[]> exportWikiPageWithHeaders(
      String token, Long projectId, Long pageId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/projects/{projectId}/wiki/{pageId}/export", projectId, pageId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toEntity(byte[].class));
  }

  /**
   * 複数チケット ID を 1 回の API 呼び出しで一括取得します（一括編集画面向け）。
   *
   * @param token JWT アクセストークン
   * @param ids 取得対象チケット ID 一覧
   * @return チケット一覧
   */
  public List<IssueDto> getIssuesByIds(String token, List<Long> ids) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/issues/batch-get")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(ids)
                .retrieve()
                .body(new ParameterizedTypeReference<List<IssueDto>>() {}));
  }

  /**
   * 多軸工数集計および期間推移レポートを取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param userId 作業者ユーザー ID（任意）
   * @param activityName 作業分類（任意）
   * @param from 開始日（任意）
   * @param to 終了日（任意）
   * @param groupBy 集計軸（PROJECT / USER / ACTIVITY / TRACKER）
   * @param granularity 期間粒度（MONTHLY / WEEKLY / DAILY）
   * @return 多軸集計レポートレスポンス
   */
  public TimeReportSummaryDto getTimeReportSummary(
      String token,
      Long projectId,
      Long userId,
      String activityName,
      LocalDate from,
      LocalDate to,
      String groupBy,
      String granularity) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/time-entries/report/summary");
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      if (projectId != null) {
                        builder.queryParam("projectId", projectId);
                      }
                      if (userId != null) {
                        builder.queryParam("userId", userId);
                      }
                      if (activityName != null && !activityName.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "activityName", activityName);
                      }
                      if (from != null) {
                        builder.queryParam("from", from);
                      }
                      if (to != null) {
                        builder.queryParam("to", to);
                      }
                      if (groupBy != null && !groupBy.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "groupBy", groupBy);
                      }
                      if (granularity != null && !granularity.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "granularity", granularity);
                      }
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(TimeReportSummaryDto.class));
  }

  /**
   * 予定工数と累計実績工数の予実比較レポートを取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId プロジェクト ID（任意）
   * @param versionId バージョン ID（任意）
   * @param overrunOnly 超過チケットのみ抽出フラグ
   * @param includeClosed クローズ済みチケットを含むか
   * @return 予実比較レポートレスポンス
   */
  public TimeBudgetReportDto getTimeBudgetReport(
      String token, Long projectId, Long versionId, boolean overrunOnly, boolean includeClosed) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder =
                          uriBuilder
                              .path("/api/time-entries/report/budget")
                              .queryParam("overrunOnly", overrunOnly)
                              .queryParam("includeClosed", includeClosed);
                      if (projectId != null) {
                        builder.queryParam("projectId", projectId);
                      }
                      if (versionId != null) {
                        builder.queryParam("versionId", versionId);
                      }
                      return builder.build();
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(TimeBudgetReportDto.class));
  }

  /**
   * 閲覧可能なニュース一覧（横断・スコープ別・プロジェクト別・マイページ共用）を取得します。
   *
   * @param token JWT アクセストークン
   * @param scope スコープ（{@code ALL} / {@code GLOBAL} / {@code PROJECT}、任意）
   * @param projectId プロジェクト ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param size ページサイズ
   * @return ニュース概要ページ
   */
  public PageDto<NewsSummaryDto> listNews(
      String token, String scope, Long projectId, String keyword, int page, int size) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder =
                          uriBuilder
                              .path("/api/news")
                              .queryParam("page", page)
                              .queryParam("size", size);
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      if (scope != null && !scope.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "scope", scope);
                      }
                      if (projectId != null) {
                        builder.queryParam("projectId", projectId);
                      }
                      if (keyword != null && !keyword.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "q", keyword);
                      }
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<PageDto<NewsSummaryDto>>() {}));
  }

  /**
   * 実行ユーザーのニュース作成権限を取得します。
   *
   * @param token JWT アクセストークン
   * @param projectId 特定プロジェクト ID（任意）
   * @return ニュース作成権限 DTO
   */
  public NewsPermissionDto getNewsPermissions(String token, Long projectId) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder = uriBuilder.path("/api/news/permissions");
                      if (projectId != null) {
                        builder.queryParam("projectId", projectId);
                      }
                      return builder.build();
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(NewsPermissionDto.class));
  }

  /**
   * ニュース詳細（コメント一覧含む）を取得します。
   *
   * @param token JWT アクセストークン
   * @param newsId ニュース ID
   * @return ニュース詳細 DTO
   */
  public NewsDetailDto getNews(String token, Long newsId) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/news/{id}", newsId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(NewsDetailDto.class));
  }

  /**
   * 新しいニュースを作成します。
   *
   * @param token JWT アクセストークン
   * @param request 作成リクエスト
   * @return 作成されたニュース詳細 DTO
   */
  public NewsDetailDto createNews(String token, NewsRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/news")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(NewsDetailDto.class));
  }

  /**
   * 既存ニュースを更新します。
   *
   * @param token JWT アクセストークン
   * @param newsId ニュース ID
   * @param request 更新リクエスト
   * @return 更新後のニュース詳細 DTO
   */
  public NewsDetailDto updateNews(String token, Long newsId, NewsRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/news/{id}", newsId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(NewsDetailDto.class));
  }

  /**
   * ニュースを削除します。
   *
   * @param token JWT アクセストークン
   * @param newsId ニュース ID
   */
  public void deleteNews(String token, Long newsId) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/news/{id}", newsId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * ニュースへコメントを投稿します。
   *
   * @param token JWT アクセストークン
   * @param newsId ニュース ID
   * @param request コメント作成リクエスト
   * @return 作成されたコメント DTO
   */
  public NewsCommentDto addNewsComment(String token, Long newsId, NewsCommentRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/news/{id}/comments", newsId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(NewsCommentDto.class));
  }

  /**
   * ニュースコメントを編集します。
   *
   * @param token JWT アクセストークン
   * @param newsId ニュース ID
   * @param commentId コメント ID
   * @param request コメント更新リクエスト
   * @return 更新後のコメント DTO
   */
  public NewsCommentDto updateNewsComment(
      String token, Long newsId, Long commentId, NewsCommentRequest request) {
    return execute(
        () ->
            restClient
                .put()
                .uri("/api/news/{id}/comments/{commentId}", newsId, commentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(NewsCommentDto.class));
  }

  /**
   * ニュースコメントを削除します。
   *
   * @param token JWT アクセストークン
   * @param newsId ニュース ID
   * @param commentId コメント ID
   */
  public void deleteNewsComment(String token, Long newsId, Long commentId) {
    executeVoid(
        () ->
            restClient
                .delete()
                .uri("/api/news/{id}/comments/{commentId}", newsId, commentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .toBodilessEntity());
  }

  /**
   * 6 種別（チケット・Wiki・チケットコメント・コミット・ニュース・ニュースコメント）を横断検索します。
   *
   * @param token JWT アクセストークン
   * @param query 検索キーワード
   * @param types 対象種別一覧（任意）
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param titleOnly タイトルのみ検索フラグ
   * @param page ページ番号（0 始まり）
   * @param size ページサイズ
   * @return 横断検索レスポンス DTO
   */
  public GlobalSearchResponseDto globalSearch(
      String token,
      String query,
      List<String> types,
      Long projectId,
      boolean titleOnly,
      int page,
      int size) {
    return execute(
        () ->
            restClient
                .get()
                .uri(
                    uriBuilder -> {
                      var builder =
                          uriBuilder
                              .path("/api/search")
                              .queryParam("titleOnly", titleOnly)
                              .queryParam("page", page)
                              .queryParam("size", size);
                      Map<String, Object> uriVars = new LinkedHashMap<>();
                      if (query != null && !query.isBlank()) {
                        addEncodedQueryParam(builder, uriVars, "q", query);
                      }
                      if (types != null && !types.isEmpty()) {
                        for (String t : types) {
                          if (t != null && !t.isBlank()) {
                            addEncodedQueryParam(builder, uriVars, "types", t);
                          }
                        }
                      }
                      if (projectId != null) {
                        builder.queryParam("projectId", projectId);
                      }
                      return builder.build(uriVars);
                    })
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(GlobalSearchResponseDto.class));
  }

  /** 自由入力を含むクエリパラメータをテンプレート変数として安全にバインドします。 */
  private static void addEncodedQueryParam(
      UriBuilder builder, Map<String, Object> uriVars, String name, String value) {
    String varKey = "qp" + uriVars.size();
    builder.queryParam(name, "{" + varKey + "}");
    uriVars.put(varKey, value);
  }

  private <T> T execute(RestClientExecutor.ApiCall<T> call) {
    return executor.execute(call);
  }

  private <T> T executeAllowing401(RestClientExecutor.ApiCall<T> call) {
    return executor.executeAllowing401(call);
  }

  private void executeVoid(Runnable call) {
    executor.executeVoid(call);
  }

  private record CachedMasters(MasterResponse value, long expiresAtMillis) {}
}
