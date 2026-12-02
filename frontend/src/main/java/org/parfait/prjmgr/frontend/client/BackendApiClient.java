package org.parfait.prjmgr.frontend.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ErrorResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueJournalDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueRelationDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueWatcherDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.LoginRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectMemberDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectMemberRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RegisterRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

/** バックエンド REST API を呼び出すクライアント。 */
@Component
public class BackendApiClient {

  private final RestClient restClient;
  private final ObjectMapper objectMapper;

  public BackendApiClient(
      ObjectMapper objectMapper,
      @Value("${backend.api.base-url:http://localhost:8080}") String backendBaseUrl) {
    this.restClient =
        RestClient.builder()
            .baseUrl(backendBaseUrl)
            .requestFactory(
                new BufferingClientHttpRequestFactory(new SimpleClientHttpRequestFactory()))
            .requestInterceptor(new RestClientLoggingInterceptor())
            .build();
    this.objectMapper = objectMapper;
  }

  /** バックエンドの死活状態を取得します。 */
  public String checkHealth() {
    try {
      Map<String, Object> response =
          restClient
              .get()
              .uri("/api/health")
              .retrieve()
              .body(new ParameterizedTypeReference<Map<String, Object>>() {});
      if (response != null && response.get("status") != null) {
        return String.valueOf(response.get("status"));
      }
      return "UNKNOWN";
    } catch (Exception ex) {
      return "DOWN";
    }
  }

  public AuthResponse login(LoginRequest request) {
    return execute(
        () ->
            restClient
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AuthResponse.class));
  }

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

  public MasterResponse getMasters(String token) {
    return execute(
        () ->
            restClient
                .get()
                .uri("/api/masters")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(MasterResponse.class));
  }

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

  public PageDto<IssueDto> searchIssues(
      String token,
      Long projectId,
      Long statusId,
      Long trackerId,
      Long priorityId,
      String keyword,
      int page,
      int size) {
    UriComponentsBuilder builder =
        UriComponentsBuilder.fromPath("/api/issues")
            .queryParam("page", page)
            .queryParam("size", size)
            .queryParam("sort", "updatedAt,desc");
    Optional.ofNullable(projectId).ifPresent(v -> builder.queryParam("projectId", v));
    Optional.ofNullable(statusId).ifPresent(v -> builder.queryParam("statusId", v));
    Optional.ofNullable(trackerId).ifPresent(v -> builder.queryParam("trackerId", v));
    Optional.ofNullable(priorityId).ifPresent(v -> builder.queryParam("priorityId", v));
    if (keyword != null && !keyword.isBlank()) {
      builder.queryParam("keyword", keyword);
    }
    String uri = builder.toUriString();
    return execute(
        () ->
            restClient
                .get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<PageDto<IssueDto>>() {}));
  }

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

  public PageDto<TimeEntryDto> searchTimeEntries(
      String token, Long projectId, LocalDate from, LocalDate to, int page, int size) {
    UriComponentsBuilder builder =
        UriComponentsBuilder.fromPath("/api/time-entries")
            .queryParam("page", page)
            .queryParam("size", size)
            .queryParam("sort", "spentOn,desc");
    Optional.ofNullable(projectId).ifPresent(v -> builder.queryParam("projectId", v));
    Optional.ofNullable(from).ifPresent(v -> builder.queryParam("from", v));
    Optional.ofNullable(to).ifPresent(v -> builder.queryParam("to", v));
    String uri = builder.toUriString();
    return execute(
        () ->
            restClient
                .get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(new ParameterizedTypeReference<PageDto<TimeEntryDto>>() {}));
  }

  public TimeSummaryDto summarizeTimeEntries(
      String token, Long projectId, LocalDate from, LocalDate to) {
    UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/api/time-entries/summary");
    Optional.ofNullable(projectId).ifPresent(v -> builder.queryParam("projectId", v));
    Optional.ofNullable(from).ifPresent(v -> builder.queryParam("from", v));
    Optional.ofNullable(to).ifPresent(v -> builder.queryParam("to", v));
    String uri = builder.toUriString();
    return execute(
        () ->
            restClient
                .get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .retrieve()
                .body(TimeSummaryDto.class));
  }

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

  private String bearer(String token) {
    return "Bearer " + token;
  }

  private <T> T execute(ApiCall<T> call) {
    try {
      return call.run();
    } catch (RestClientResponseException ex) {
      throw toBackendApiException(ex);
    }
  }

  private void executeVoid(Runnable call) {
    try {
      call.run();
    } catch (RestClientResponseException ex) {
      throw toBackendApiException(ex);
    }
  }

  private BackendApiException toBackendApiException(RestClientResponseException ex) {
    String message = "バックエンド API でエラーが発生しました (" + ex.getStatusCode().value() + ")";
    try {
      ErrorResponse errorResponse =
          objectMapper.readValue(ex.getResponseBodyAsString(), ErrorResponse.class);
      if (errorResponse != null && errorResponse.message() != null) {
        if (errorResponse.details() != null && !errorResponse.details().isEmpty()) {
          message =
              errorResponse.message() + " (" + String.join(", ", errorResponse.details()) + ")";
        } else {
          message = errorResponse.message();
        }
      }
    } catch (Exception ignored) {
      // JSON パースに失敗した場合はデフォルトメッセージを使用
    }
    return new BackendApiException(ex.getStatusCode().value(), message);
  }

  @FunctionalInterface
  private interface ApiCall<T> {
    T run();
  }
}
