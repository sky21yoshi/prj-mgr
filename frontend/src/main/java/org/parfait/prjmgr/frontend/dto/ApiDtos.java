package org.parfait.prjmgr.frontend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/** バックエンド REST API との通信に使用する DTO 定義群。 */
public final class ApiDtos {

  private ApiDtos() {}

  public record ErrorResponse(
      int status, String error, String message, List<String> details, OffsetDateTime timestamp) {}

  public record UserDto(
      Long id,
      String username,
      String email,
      String displayName,
      String language,
      boolean admin,
      boolean active,
      OffsetDateTime createdAt) {}

  public record AuthResponse(String accessToken, String tokenType, UserDto user) {}

  public record LoginRequest(String username, String password) {}

  public record RegisterRequest(
      String username, String email, String password, String displayName, String language) {}

  public record MasterResponse(
      List<TrackerDto> trackers,
      List<IssueStatusDto> statuses,
      List<PriorityDto> priorities,
      List<RoleDto> roles) {}

  public record TrackerDto(Long id, String name, String description, int displayOrder) {}

  public record IssueStatusDto(Long id, String name, boolean closed, int displayOrder) {}

  public record PriorityDto(Long id, String name, boolean defaultPriority, int displayOrder) {}

  public record RoleDto(
      Long id, String name, String description, List<String> permissions, int displayOrder) {}

  public record ProjectDto(
      Long id,
      Long parentId,
      String identifier,
      String name,
      String description,
      String status,
      boolean publicProject,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  public record ProjectRequest(
      Long parentId,
      String identifier,
      String name,
      String description,
      String status,
      Boolean publicProject) {}

  public record ProjectMemberDto(
      Long id,
      Long projectId,
      Long userId,
      String username,
      String displayName,
      List<String> roleNames,
      OffsetDateTime createdAt) {}

  public record ProjectMemberRequest(Long userId, List<Long> roleIds) {}

  public record VersionDto(
      Long id,
      Long projectId,
      String name,
      String description,
      LocalDate dueDate,
      String status,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  public record VersionRequest(String name, String description, LocalDate dueDate, String status) {}

  public record IssueDto(
      Long id,
      Long projectId,
      String projectName,
      Long trackerId,
      String trackerName,
      Long statusId,
      String statusName,
      boolean closed,
      Long priorityId,
      String priorityName,
      Long parentId,
      Long versionId,
      String versionName,
      String subject,
      String description,
      Long authorId,
      String authorName,
      Long assigneeId,
      String assigneeName,
      LocalDate startDate,
      LocalDate dueDate,
      BigDecimal estimatedHours,
      short doneRatio,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  public record IssueRequest(
      Long projectId,
      Long trackerId,
      Long statusId,
      Long priorityId,
      Long parentId,
      Long versionId,
      String subject,
      String description,
      Long assigneeId,
      LocalDate startDate,
      LocalDate dueDate,
      BigDecimal estimatedHours,
      Short doneRatio,
      String notes) {}

  public record PageDto<T>(
      List<T> content, int number, int size, long totalElements, int totalPages) {}

  public record IssueJournalDto(
      Long id,
      Long issueId,
      Long userId,
      String userName,
      String notes,
      List<Map<String, Object>> details,
      OffsetDateTime createdAt) {}

  public record IssueRelationDto(
      Long id, Long issueFromId, Long issueToId, String relationType, OffsetDateTime createdAt) {}

  public record IssueWatcherDto(
      Long issueId, Long userId, String username, String displayName, OffsetDateTime createdAt) {}

  public record TimeEntryDto(
      Long id,
      Long projectId,
      String projectName,
      Long issueId,
      String issueSubject,
      Long userId,
      String userName,
      String activityName,
      LocalDate spentOn,
      BigDecimal hours,
      String comments,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  public record TimeEntryRequest(
      Long projectId,
      Long issueId,
      String activityName,
      LocalDate spentOn,
      BigDecimal hours,
      String comments) {}

  public record TimeSummaryDto(BigDecimal totalHours, long entryCount) {}
}
