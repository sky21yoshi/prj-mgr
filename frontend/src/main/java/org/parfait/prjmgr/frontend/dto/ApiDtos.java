package org.parfait.prjmgr.frontend.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/** バックエンド REST API との通信に使用する DTO 定義群。 */
public final class ApiDtos {

  private ApiDtos() {}

  /** バックエンド API のエラーレスポンス。 */
  public record ErrorResponse(
      int status, String error, String message, List<String> details, OffsetDateTime timestamp) {}

  /** バックエンドの稼働状態および登録済みユーザー有無 DTO。 */
  public record HealthStatusDto(String status, boolean hasUsers) {}

  /** ユーザー情報 DTO。 */
  public record UserDto(
      Long id,
      String username,
      String email,
      String displayName,
      String language,
      boolean admin,
      boolean active,
      OffsetDateTime createdAt)
      implements Serializable {
    private static final long serialVersionUID = 1L;
  }

  /** グループ所属メンバー情報 DTO。 */
  public record GroupMemberDto(Long userId, String username, String displayName, boolean active) {}

  /** ユーザーグループ情報 DTO。 */
  public record UserGroupDto(
      Long id,
      String name,
      String description,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      List<GroupMemberDto> members) {

    /** 既存呼び出し元・テスト互換のための 5 引数コンストラクタ（メンバー空）。 */
    public UserGroupDto(
        Long id,
        String name,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
      this(id, name, description, createdAt, updatedAt, List.of());
    }
  }

  /** グループ作成・更新リクエスト DTO。 */
  public record GroupRequest(String name, String description) {}

  /** ログイン・ユーザー登録時の認証レスポンス DTO。 */
  public record AuthResponse(String accessToken, String tokenType, UserDto user) {}

  /** ログインリクエスト DTO。 */
  public record LoginRequest(String username, String password) {}

  /** 新規ユーザー登録リクエスト DTO。 */
  public record RegisterRequest(
      String username, String email, String password, String displayName, String language) {}

  /** マスタデータ一覧レスポンス DTO。 */
  public record MasterResponse(
      List<TrackerDto> trackers,
      List<IssueStatusDto> statuses,
      List<PriorityDto> priorities,
      List<RoleDto> roles) {}

  /** トラッカーマスタ DTO。 */
  public record TrackerDto(Long id, String name, String description, int displayOrder) {}

  /** チケットステータスマスタ DTO。 */
  public record IssueStatusDto(Long id, String name, boolean closed, int displayOrder) {}

  /** 優先度マスタ DTO。 */
  public record PriorityDto(Long id, String name, boolean defaultPriority, int displayOrder) {}

  /** プロジェクトロールマスタ DTO。 */
  public record RoleDto(
      Long id, String name, String description, List<String> permissions, int displayOrder) {}

  /** プロジェクト情報 DTO。 */
  public record ProjectDto(
      Long id,
      Long parentId,
      String identifier,
      String name,
      String description,
      String status,
      boolean publicProject,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      boolean canManage) {

    /** 既存呼び出し元・テスト互換のための 9 引数コンストラクタ（canManage=false）。 */
    public ProjectDto(
        Long id,
        Long parentId,
        String identifier,
        String name,
        String description,
        String status,
        boolean publicProject,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
      this(
          id,
          parentId,
          identifier,
          name,
          description,
          status,
          publicProject,
          createdAt,
          updatedAt,
          false);
    }
  }

  /** プロジェクト作成・更新リクエスト DTO。 */
  public record ProjectRequest(
      Long parentId,
      String identifier,
      String name,
      String description,
      String status,
      Boolean publicProject) {}

  /** プロジェクトメンバー情報 DTO。 */
  public record ProjectMemberDto(
      Long id,
      Long projectId,
      Long userId,
      String username,
      String displayName,
      List<String> roleNames,
      OffsetDateTime createdAt) {}

  /** プロジェクトメンバー追加・更新リクエスト DTO。 */
  public record ProjectMemberRequest(Long userId, List<Long> roleIds) {}

  /** バージョン情報 DTO。 */
  public record VersionDto(
      Long id,
      Long projectId,
      String name,
      String description,
      LocalDate dueDate,
      String status,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  /** バージョン作成リクエスト DTO。 */
  public record VersionRequest(String name, String description, LocalDate dueDate, String status) {}

  /** バージョン（マイルストーン）のステータス専用更新リクエスト DTO。 */
  public record VersionStatusUpdateRequest(String status) {}

  /** チケット情報 DTO。 */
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
      Long assigneeGroupId,
      String assigneeGroupName,
      LocalDate startDate,
      LocalDate dueDate,
      LocalDate actualStartDate,
      LocalDate actualEndDate,
      BigDecimal estimatedHours,
      short doneRatio,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      int depth,
      boolean hasChildren,
      int lockVersion) {

    /** チケット一覧での視覚インデント最大段数。 */
    public static final int MAX_VISUAL_DEPTH = 5;

    /** 既存呼び出し元・テスト互換のための 31 引数コンストラクタ（楽観ロックバージョン 0）。 */
    public IssueDto(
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
        Long assigneeGroupId,
        String assigneeGroupName,
        LocalDate startDate,
        LocalDate dueDate,
        LocalDate actualStartDate,
        LocalDate actualEndDate,
        BigDecimal estimatedHours,
        short doneRatio,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        int depth,
        boolean hasChildren) {
      this(
          id,
          projectId,
          projectName,
          trackerId,
          trackerName,
          statusId,
          statusName,
          closed,
          priorityId,
          priorityName,
          parentId,
          versionId,
          versionName,
          subject,
          description,
          authorId,
          authorName,
          assigneeId,
          assigneeName,
          assigneeGroupId,
          assigneeGroupName,
          startDate,
          dueDate,
          actualStartDate,
          actualEndDate,
          estimatedHours,
          doneRatio,
          createdAt,
          updatedAt,
          depth,
          hasChildren,
          0);
    }

    /** 既存呼び出し元・テスト互換のための 27 引数コンストラクタ（階層深さ 0、子チケットなし）。 */
    public IssueDto(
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
        Long assigneeGroupId,
        String assigneeGroupName,
        LocalDate startDate,
        LocalDate dueDate,
        BigDecimal estimatedHours,
        short doneRatio,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
      this(
          id,
          projectId,
          projectName,
          trackerId,
          trackerName,
          statusId,
          statusName,
          closed,
          priorityId,
          priorityName,
          parentId,
          versionId,
          versionName,
          subject,
          description,
          authorId,
          authorName,
          assigneeId,
          assigneeName,
          assigneeGroupId,
          assigneeGroupName,
          startDate,
          dueDate,
          null,
          null,
          estimatedHours,
          doneRatio,
          createdAt,
          updatedAt,
          0,
          false);
    }

    /** 既存呼び出し元・テスト互換のための 28 引数コンストラクタ（子チケットなし）。 */
    public IssueDto(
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
        Long assigneeGroupId,
        String assigneeGroupName,
        LocalDate startDate,
        LocalDate dueDate,
        BigDecimal estimatedHours,
        short doneRatio,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        int depth) {
      this(
          id,
          projectId,
          projectName,
          trackerId,
          trackerName,
          statusId,
          statusName,
          closed,
          priorityId,
          priorityName,
          parentId,
          versionId,
          versionName,
          subject,
          description,
          authorId,
          authorName,
          assigneeId,
          assigneeName,
          assigneeGroupId,
          assigneeGroupName,
          startDate,
          dueDate,
          null,
          null,
          estimatedHours,
          doneRatio,
          createdAt,
          updatedAt,
          depth,
          false);
    }

    /** 既存呼び出し元・テスト互換のための 29 引数コンストラクタ（実績開始日・完了日なし）。 */
    public IssueDto(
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
        Long assigneeGroupId,
        String assigneeGroupName,
        LocalDate startDate,
        LocalDate dueDate,
        BigDecimal estimatedHours,
        short doneRatio,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        int depth,
        boolean hasChildren) {
      this(
          id,
          projectId,
          projectName,
          trackerId,
          trackerName,
          statusId,
          statusName,
          closed,
          priorityId,
          priorityName,
          parentId,
          versionId,
          versionName,
          subject,
          description,
          authorId,
          authorName,
          assigneeId,
          assigneeName,
          assigneeGroupId,
          assigneeGroupName,
          startDate,
          dueDate,
          null,
          null,
          estimatedHours,
          doneRatio,
          createdAt,
          updatedAt,
          depth,
          hasChildren);
    }

    /**
     * レイアウト崩壊を防ぐため上限（{@value #MAX_VISUAL_DEPTH} 段）を適用した視覚インデント段数を返します。
     *
     * @return 0 以上 {@value #MAX_VISUAL_DEPTH} 以下の視覚インデント段数
     */
    public int visualDepth() {
      return Math.min(Math.max(depth, 0), MAX_VISUAL_DEPTH);
    }
  }

  /** チケット作成・更新リクエスト DTO。 */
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
      Long assigneeGroupId,
      LocalDate startDate,
      LocalDate dueDate,
      LocalDate actualStartDate,
      LocalDate actualEndDate,
      BigDecimal estimatedHours,
      Short doneRatio,
      String notes,
      Integer lockVersion) {

    /** 既存呼び出し元・テスト互換のための 17 引数コンストラクタ（lockVersion なし）。 */
    public IssueRequest(
        Long projectId,
        Long trackerId,
        Long statusId,
        Long priorityId,
        Long parentId,
        Long versionId,
        String subject,
        String description,
        Long assigneeId,
        Long assigneeGroupId,
        LocalDate startDate,
        LocalDate dueDate,
        LocalDate actualStartDate,
        LocalDate actualEndDate,
        BigDecimal estimatedHours,
        Short doneRatio,
        String notes) {
      this(
          projectId,
          trackerId,
          statusId,
          priorityId,
          parentId,
          versionId,
          subject,
          description,
          assigneeId,
          assigneeGroupId,
          startDate,
          dueDate,
          actualStartDate,
          actualEndDate,
          estimatedHours,
          doneRatio,
          notes,
          null);
    }
  }

  /**
   * ページネーション付き検索結果 DTO。
   *
   * @param <T> 一覧要素の型
   */
  public record PageDto<T>(
      List<T> content, int number, int size, long totalElements, int totalPages) {}

  /** チケット更新履歴（コメント・変更差分） DTO。 */
  public record IssueJournalDto(
      Long id,
      Long issueId,
      Long userId,
      String userName,
      String notes,
      List<Map<String, Object>> details,
      OffsetDateTime createdAt,
      List<String> displayDetails,
      OffsetDateTime updatedAt,
      boolean editable) {

    /** 既存呼び出し元（7 引数）との後方互換用コンストラクタ。 */
    public IssueJournalDto(
        Long id,
        Long issueId,
        Long userId,
        String userName,
        String notes,
        List<Map<String, Object>> details,
        OffsetDateTime createdAt) {
      this(id, issueId, userId, userName, notes, details, createdAt, List.of(), null, false);
    }

    /** 既存呼び出し元（8 引数）との後方互換用コンストラクタ。 */
    public IssueJournalDto(
        Long id,
        Long issueId,
        Long userId,
        String userName,
        String notes,
        List<Map<String, Object>> details,
        OffsetDateTime createdAt,
        List<String> displayDetails) {
      this(id, issueId, userId, userName, notes, details, createdAt, displayDetails, null, false);
    }
  }

  /** 関連チケット情報 DTO。 */
  public record IssueRelationDto(
      Long id, Long issueFromId, Long issueToId, String relationType, OffsetDateTime createdAt) {}

  /** チケットウォッチャー情報 DTO。 */
  public record IssueWatcherDto(
      Long issueId, Long userId, String username, String displayName, OffsetDateTime createdAt) {}

  /** 作業時間記録 DTO。 */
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

  /** 作業時間記録作成リクエスト DTO。 */
  public record TimeEntryRequest(
      Long projectId,
      Long issueId,
      String activityName,
      LocalDate spentOn,
      BigDecimal hours,
      String comments) {}

  /** 作業時間集計結果 DTO。 */
  public record TimeSummaryDto(BigDecimal totalHours, long entryCount) {}

  /** 管理者によるパスワード初期化レスポンス DTO。 */
  public record PasswordResetResponseDto(Long userId, String username, String temporaryPassword) {}

  /** チケットテンプレート明細 DTO。 */
  public record IssueTemplateItemDto(
      Long id,
      int displayOrder,
      Long trackerId,
      String trackerName,
      Long statusId,
      String statusName,
      Long priorityId,
      String priorityName,
      String subject,
      String description,
      BigDecimal estimatedHours) {}

  /** チケットテンプレート情報 DTO。 */
  public record IssueTemplateDto(
      Long id,
      Long projectId,
      String projectName,
      String name,
      String description,
      boolean active,
      Long createdById,
      String createdByName,
      List<IssueTemplateItemDto> items,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  /** チケットテンプレート明細作成・更新リクエスト DTO。 */
  public record IssueTemplateItemRequest(
      Integer displayOrder,
      Long trackerId,
      Long statusId,
      Long priorityId,
      String subject,
      String description,
      BigDecimal estimatedHours) {}

  /** チケットテンプレート作成・更新リクエスト DTO。 */
  public record IssueTemplateRequest(
      Long projectId,
      String name,
      String description,
      Boolean active,
      List<IssueTemplateItemRequest> items) {}

  /** テンプレート一括起票明細オーバーライド DTO。 */
  public record BulkIssueItemOverride(
      Long templateItemId,
      Boolean included,
      String subject,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean clearAssignee,
      BigDecimal estimatedHours) {

    /** 既存呼び出し元との後方互換用コンストラクタ。 */
    public BulkIssueItemOverride(
        Long templateItemId,
        Boolean included,
        String subject,
        Long assigneeId,
        BigDecimal estimatedHours) {
      this(templateItemId, included, subject, assigneeId, null, null, estimatedHours);
    }
  }

  /** テンプレート一括起票リクエスト DTO。 */
  public record BulkIssueCreateRequest(
      Long projectId,
      Long versionId,
      Long assigneeId,
      Long assigneeGroupId,
      Long parentId,
      Boolean createParentChildSet,
      Map<String, String> variables,
      List<BulkIssueItemOverride> items,
      LocalDate startDate) {

    /** 既存呼び出し元（5 引数）との後方互換用コンストラクタ。 */
    public BulkIssueCreateRequest(
        Long projectId, Long versionId, Long assigneeId, Long assigneeGroupId, Long parentId) {
      this(projectId, versionId, assigneeId, assigneeGroupId, parentId, null, null, null, null);
    }

    /** 既存呼び出し元（8 引数）との後方互換用コンストラクタ。 */
    public BulkIssueCreateRequest(
        Long projectId,
        Long versionId,
        Long assigneeId,
        Long assigneeGroupId,
        Long parentId,
        Boolean createParentChildSet,
        Map<String, String> variables,
        List<BulkIssueItemOverride> items) {
      this(
          projectId,
          versionId,
          assigneeId,
          assigneeGroupId,
          parentId,
          createParentChildSet,
          variables,
          items,
          null);
    }
  }

  /** テンプレート一括起票レスポンス DTO。 */
  public record BulkIssueCreateResponseDto(int createdCount, List<IssueDto> issues) {}

  /** ロール簡易情報 DTO。 */
  public record RoleSummaryDto(Long id, String name, int displayOrder) {}

  /** 参加プロジェクト単位のロールサマリ DTO。 */
  public record ProjectRoleSummaryDto(
      Long projectId,
      String projectName,
      String projectIdentifier,
      List<RoleSummaryDto> currentRoles,
      List<RoleSummaryDto> addableRoles) {}

  /** ユーザープロフィール統合レスポンス DTO。 */
  public record UserProfileResponseDto(UserDto user, List<ProjectRoleSummaryDto> projectRoles) {}

  /** プロフィール基本情報更新リクエスト DTO。 */
  public record UpdateProfileRequest(
      String displayName, String email, String language, Boolean admin) {}

  /** パスワード変更リクエスト DTO。 */
  public record ChangePasswordRequest(
      String currentPassword, String newPassword, String confirmPassword) {}

  /** 参加プロジェクト下位ロール追加リクエスト DTO。 */
  public record AddProjectRoleRequest(Long roleId) {}

  /** チケット一括編集リクエスト DTO。 */
  public record IssueBulkEditRequest(
      List<Long> issueIds,
      Long trackerId,
      Long statusId,
      Long priorityId,
      Long assigneeId,
      boolean clearAssignee,
      Long assigneeGroupId,
      boolean clearAssigneeGroup,
      Long versionId,
      boolean clearVersion,
      LocalDate startDate,
      boolean clearStartDate,
      LocalDate dueDate,
      boolean clearDueDate,
      LocalDate actualStartDate,
      boolean clearActualStartDate,
      LocalDate actualEndDate,
      boolean clearActualEndDate,
      BigDecimal estimatedHours,
      boolean clearEstimatedHours,
      Short doneRatio,
      String notes) {}

  /** チケット一括編集レスポンス DTO。 */
  public record IssueBulkEditResponseDto(int updatedCount, List<IssueDto> issues) {}

  /** チケット CSV エクスポートリクエスト DTO。 */
  public record IssueExportRequest(List<Long> issueIds) {}

  /** チケット CSV エクスポート 1 行分 DTO。 */
  public record IssueExportRowDto(
      Long id,
      String projectIdentifier,
      String projectName,
      String trackerName,
      String statusName,
      String priorityName,
      String subject,
      String description,
      String assigneeUsername,
      String assigneeGroupName,
      String versionName,
      Long parentId,
      LocalDate startDate,
      LocalDate dueDate,
      LocalDate actualStartDate,
      LocalDate actualEndDate,
      BigDecimal estimatedHours,
      short doneRatio,
      String authorUsername,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {

    /** 既存テスト互換のための 19 引数コンストラクタ（実績開始日・完了日なし）。 */
    public IssueExportRowDto(
        Long id,
        String projectIdentifier,
        String projectName,
        String trackerName,
        String statusName,
        String priorityName,
        String subject,
        String description,
        String assigneeUsername,
        String assigneeGroupName,
        String versionName,
        Long parentId,
        LocalDate startDate,
        LocalDate dueDate,
        BigDecimal estimatedHours,
        short doneRatio,
        String authorUsername,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
      this(
          id,
          projectIdentifier,
          projectName,
          trackerName,
          statusName,
          priorityName,
          subject,
          description,
          assigneeUsername,
          assigneeGroupName,
          versionName,
          parentId,
          startDate,
          dueDate,
          null,
          null,
          estimatedHours,
          doneRatio,
          authorUsername,
          createdAt,
          updatedAt);
    }
  }

  /** チケット CSV インポート 1 行分 DTO。 */
  public record IssueCsvImportRowDto(
      int rowNumber,
      String id,
      String projectIdentifier,
      String trackerName,
      String statusName,
      String priorityName,
      String subject,
      String description,
      String assigneeUsername,
      String assigneeGroupName,
      String versionName,
      String parentId,
      String startDate,
      String dueDate,
      String actualStartDate,
      String actualEndDate,
      String estimatedHours,
      String doneRatio) {}

  /** チケット CSV インポートリクエスト DTO。 */
  public record IssueCsvImportRequest(
      String mode,
      Long defaultProjectId,
      java.util.Set<String> presentColumns,
      List<IssueCsvImportRowDto> rows) {}

  /** チケット CSV インポート結果 DTO。 */
  public record IssueCsvImportResponseDto(
      int totalCount, int createdCount, int updatedCount, List<IssueDto> issues) {}

  /** プロジェクト連携 GitHub リポジトリ設定 DTO。 */
  public record ProjectRepositoryDto(
      Long id,
      Long projectId,
      String owner,
      String repoName,
      String targetBranch,
      boolean hasAccessToken,
      boolean hasWebhookSecret,
      String webhookPath,
      OffsetDateTime lastWebhookAt,
      String lastWebhookStatus,
      String lastWebhookMessage,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  /** プロジェクト連携 GitHub リポジトリ登録・更新リクエスト DTO。 */
  public record ProjectRepositoryRequest(
      String owner,
      String repoName,
      String targetBranch,
      String accessToken,
      boolean clearAccessToken,
      String webhookSecret) {}

  /** GitHub リポジトリ接続テスト結果 DTO。 */
  public record RepositoryConnectionTestDto(boolean success, String message) {}

  /** コミットに紐付いたチケット簡易サマリー DTO。 */
  public record LinkedIssueSummaryDto(Long id, String subject) {}

  /** GitHub コミット履歴 DTO。 */
  public record RepositoryCommitDto(
      Long id,
      String commitSha,
      String shortSha,
      String message,
      String authorName,
      String authorEmail,
      OffsetDateTime committedAt,
      String htmlUrl,
      List<LinkedIssueSummaryDto> linkedIssues) {}

  /** ガントチャートの各行・バー描画用チケット DTO。 */
  public record GanttIssueItemDto(
      Long id,
      Long projectId,
      String projectName,
      Long parentId,
      Long displayParentId,
      int depth,
      boolean hasChildren,
      String trackerName,
      String statusName,
      boolean closed,
      String priorityName,
      Long versionId,
      String versionName,
      String subject,
      String assigneeName,
      String assigneeGroupName,
      LocalDate startDate,
      LocalDate dueDate,
      LocalDate actualStartDate,
      LocalDate actualEndDate,
      short doneRatio,
      boolean delayed) {}

  /** ガントチャートのタイムライン上に表示するバージョン（マイルストーン）DTO。 */
  public record GanttMilestoneItemDto(
      Long id, Long projectId, String projectName, String name, LocalDate dueDate, String status) {}

  /** ガントチャート描画用の祝日・休日 DTO。 */
  public record GanttHolidayItemDto(LocalDate date, String name, String holidayType) {}

  /** 祝日・休日マスタ管理用 DTO。 */
  public record HolidayDto(
      Long id,
      LocalDate holidayDate,
      String name,
      String holidayType,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  /** 祝日・休日登録／更新リクエスト DTO。 */
  public record HolidayRequest(LocalDate holidayDate, String name, String holidayType) {}

  /** ガントチャート描画データ一式 DTO。 */
  public record GanttResponseDto(
      LocalDate today,
      LocalDate rangeStart,
      LocalDate rangeEnd,
      int totalCount,
      int maxItems,
      boolean truncated,
      List<GanttIssueItemDto> items,
      List<GanttMilestoneItemDto> milestones,
      List<GanttHolidayItemDto> holidays) {

    /** 既存呼び出し元（8 引数）との後方互換用コンストラクタ。 */
    public GanttResponseDto(
        LocalDate today,
        LocalDate rangeStart,
        LocalDate rangeEnd,
        int totalCount,
        int maxItems,
        boolean truncated,
        List<GanttIssueItemDto> items,
        List<GanttMilestoneItemDto> milestones) {
      this(
          today,
          rangeStart,
          rangeEnd,
          totalCount,
          maxItems,
          truncated,
          items,
          milestones,
          List.of());
    }
  }

  /** マイページ各ウィジェット用のチケット行 DTO。 */
  public record MyPageIssueItemDto(
      Long id,
      Long projectId,
      String projectName,
      String trackerName,
      String statusName,
      String priorityName,
      String subject,
      String assigneeName,
      String assigneeGroupName,
      LocalDate dueDate,
      short doneRatio,
      OffsetDateTime updatedAt,
      String dueStatus,
      Long daysRemaining) {}

  /** マイページ（ダッシュボード）集約レスポンス DTO。 */
  public record MyPageResponseDto(
      LocalDate today,
      int dueSoonDays,
      int sectionLimit,
      int assignedTotalCount,
      int overdueTotalCount,
      int dueSoonTotalCount,
      int watchedTotalCount,
      List<MyPageIssueItemDto> assignedIssues,
      List<MyPageIssueItemDto> dueIssues,
      List<MyPageIssueItemDto> watchedIssues) {}

  /** ロードマップ画面のチケット行 DTO。 */
  public record RoadmapIssueItemDto(
      Long id,
      Long trackerId,
      String trackerName,
      String statusName,
      boolean closed,
      boolean rejected,
      String priorityName,
      String subject,
      String assigneeName,
      String assigneeGroupName,
      LocalDate dueDate,
      short doneRatio,
      BigDecimal estimatedHours,
      BigDecimal spentHours,
      boolean overdue) {}

  /** ロードマップ画面のバージョン別進捗サマリー DTO。 */
  public record RoadmapVersionItemDto(
      Long id,
      String name,
      String description,
      LocalDate dueDate,
      String status,
      boolean overdue,
      int totalIssueCount,
      int closedIssueCount,
      int openIssueCount,
      int rejectedIssueCount,
      int progressRate,
      BigDecimal estimatedHoursTotal,
      BigDecimal spentHoursTotal,
      boolean overBudget,
      List<RoadmapIssueItemDto> issues) {}

  /** ロードマップ画面の集約レスポンス DTO。 */
  public record RoadmapResponseDto(
      Long projectId,
      String projectIdentifier,
      String projectName,
      LocalDate today,
      boolean includeClosed,
      Long trackerId,
      List<RoadmapVersionItemDto> versions,
      int unassignedOpenCount,
      List<RoadmapIssueItemDto> unassignedOpenIssues,
      boolean canManageVersions) {

    /** 既存呼び出し元・テスト互換のための 9 引数コンストラクタ（canManageVersions=false）。 */
    public RoadmapResponseDto(
        Long projectId,
        String projectIdentifier,
        String projectName,
        LocalDate today,
        boolean includeClosed,
        Long trackerId,
        List<RoadmapVersionItemDto> versions,
        int unassignedOpenCount,
        List<RoadmapIssueItemDto> unassignedOpenIssues) {
      this(
          projectId,
          projectIdentifier,
          projectName,
          today,
          includeClosed,
          trackerId,
          versions,
          unassignedOpenCount,
          unassignedOpenIssues,
          false);
    }
  }

  /** 活動（アクティビティ）タイムラインの 1 イベント DTO。 */
  public record ActivityItemDto(
      String eventType,
      String eventTypeLabel,
      Long sourceId,
      OffsetDateTime occurredAt,
      LocalDate occurredDate,
      Long projectId,
      String projectName,
      Long targetId,
      String title,
      String summary,
      String actorName) {}

  /** 活動（アクティビティ）タイムライン集約レスポンス DTO。 */
  public record ActivityResponseDto(
      LocalDate today,
      LocalDate fromDate,
      LocalDate toDate,
      Long projectId,
      List<String> selectedTypes,
      int limit,
      boolean truncated,
      List<ActivityItemDto> items) {}

  /** チケット添付ファイルメタデータ DTO。 */
  public record IssueAttachmentDto(
      Long id,
      Long issueId,
      String fileName,
      String contentType,
      long fileSize,
      String description,
      boolean imagePreviewable,
      Long uploaderId,
      String uploaderName,
      OffsetDateTime createdAt) {

    /**
     * ファイルサイズを人間が読みやすい単位（B / KB / MB）へ整形して返します。
     *
     * @return 整形済みサイズ文字列
     */
    public String formattedSize() {
      if (fileSize < 1024L) {
        return fileSize + " B";
      }
      if (fileSize < 1024L * 1024L) {
        return String.format("%.1f KB", fileSize / 1024.0);
      }
      return String.format("%.2f MB", fileSize / (1024.0 * 1024.0));
    }
  }

  /** カレンダー表示用のチケット予定 DTO。 */
  public record CalendarIssueItemDto(
      Long id,
      Long projectId,
      String projectName,
      String trackerName,
      String statusName,
      boolean closed,
      String priorityName,
      String subject,
      String assigneeName,
      LocalDate startDate,
      LocalDate dueDate,
      boolean overdue) {}

  /** カレンダー表示用のバージョン（マイルストーン）期日 DTO。 */
  public record CalendarMilestoneItemDto(
      Long id, Long projectId, String projectName, String name, LocalDate dueDate, String status) {}

  /** カレンダー表示用の祝日・休日 DTO。 */
  public record CalendarHolidayItemDto(
      Long id, LocalDate holidayDate, String name, String holidayType) {}

  /** カレンダー描画用データの集約レスポンス DTO。 */
  public record CalendarResponseDto(
      String view,
      LocalDate today,
      LocalDate baseDate,
      int year,
      int month,
      LocalDate periodStart,
      LocalDate periodEnd,
      LocalDate gridStart,
      LocalDate gridEnd,
      int totalCount,
      int limit,
      boolean truncated,
      List<CalendarIssueItemDto> items,
      List<CalendarMilestoneItemDto> milestones,
      List<CalendarHolidayItemDto> holidays) {}

  /** カンバンボード上に表示するチケットカード DTO。 */
  public record KanbanCardItemDto(
      Long id,
      Long projectId,
      String projectName,
      String trackerName,
      Long statusId,
      String statusName,
      boolean closed,
      String priorityName,
      int priorityDisplayOrder,
      String subject,
      String assigneeName,
      LocalDate dueDate,
      short doneRatio,
      boolean overdue,
      Long parentId,
      boolean hasChildren,
      boolean editable,
      boolean movable) {}

  /** カンバンボードの 1 ステータス列 DTO。 */
  public record KanbanColumnDto(
      Long statusId, String statusName, boolean closed, int count, List<KanbanCardItemDto> cards) {}

  /** カンバンボード描画用データの集約レスポンス DTO。 */
  public record KanbanResponseDto(
      LocalDate today,
      boolean includeClosed,
      int totalCount,
      int limit,
      boolean truncated,
      List<KanbanColumnDto> columns) {}

  /** カンバンボードからのステータス移動リクエスト DTO。 */
  public record KanbanMoveRequest(Long statusId) {}

  /** カンバンボードからのステータス移動レスポンス DTO。 */
  public record KanbanMoveResponseDto(
      Long issueId,
      Long statusId,
      String statusName,
      boolean closed,
      short doneRatio,
      boolean overdue,
      boolean changed,
      boolean parentRefreshRequired) {}

  /** Wiki パンくず・子ページ参照 DTO。 */
  public record WikiBreadcrumbDto(Long id, String title) {}

  /** Wiki 操作権限 DTO。 */
  public record WikiPermissionsDto(boolean canEdit, boolean canDelete) {}

  /** Wiki ページ一覧項目 DTO。 */
  public record WikiPageListItemDto(
      Long id,
      Long projectId,
      Long parentId,
      String title,
      int version,
      Long updatedById,
      String updatedByName,
      OffsetDateTime updatedAt,
      int depth) {}

  /** Wiki ページ詳細 DTO。 */
  public record WikiPageDto(
      Long id,
      Long projectId,
      String projectName,
      Long parentId,
      String parentTitle,
      String title,
      String content,
      int version,
      Long authorId,
      String authorName,
      Long updatedById,
      String updatedByName,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      List<WikiBreadcrumbDto> breadcrumbs,
      List<WikiBreadcrumbDto> children,
      boolean canEdit,
      boolean canDelete,
      boolean unchanged) {}

  /** Wiki ページ作成・更新リクエスト DTO。 */
  public record WikiPageRequest(
      String title, String content, Long parentId, String changeComment, Integer expectedVersion) {}

  /** Wiki ページ版履歴 DTO。 */
  public record WikiRevisionDto(
      Long id,
      Long wikiPageId,
      int version,
      String title,
      String content,
      String changeComment,
      Long authorId,
      String authorName,
      OffsetDateTime createdAt) {}

  /** Wiki 差分 1 行 DTO。 */
  public record WikiDiffLineDto(
      String type, Integer oldLineNumber, Integer newLineNumber, String text) {}

  /** Wiki 2 版間差分レスポンス DTO。 */
  public record WikiDiffDto(
      Long wikiPageId,
      int fromVersion,
      int toVersion,
      String fromTitle,
      String toTitle,
      List<WikiDiffLineDto> lines) {}

  /** 工数レポートの集計軸別内訳行 DTO。 */
  public record TimeReportBreakdownRowDto(
      String key, String label, BigDecimal hours, long entryCount, BigDecimal ratioPercent) {}

  /** 工数レポートの期間推移行 DTO。 */
  public record TimeReportPeriodRowDto(
      String periodKey, String periodLabel, BigDecimal hours, long entryCount) {}

  /** 多軸工数集計・期間推移レスポンス DTO。 */
  public record TimeReportSummaryDto(
      LocalDate fromDate,
      LocalDate toDate,
      String groupBy,
      String granularity,
      BigDecimal totalHours,
      long totalEntries,
      List<TimeReportBreakdownRowDto> breakdowns,
      List<TimeReportPeriodRowDto> periods) {}

  /** プロジェクト単位の予実比較行 DTO。 */
  public record TimeBudgetProjectRowDto(
      Long projectId,
      String projectName,
      BigDecimal estimatedHours,
      BigDecimal actualHours,
      BigDecimal unassignedIssueActualHours,
      BigDecimal varianceHours,
      BigDecimal consumptionRate,
      boolean overrun) {}

  /** チケット単位の予実比較行 DTO。 */
  public record TimeBudgetIssueRowDto(
      Long issueId,
      Long projectId,
      String projectName,
      String trackerName,
      String statusName,
      String versionName,
      String subject,
      BigDecimal estimatedHours,
      BigDecimal actualHours,
      BigDecimal varianceHours,
      BigDecimal consumptionRate,
      boolean overrun,
      boolean hasChildren) {}

  /** 予実比較レポートレスポンス DTO。 */
  public record TimeBudgetReportDto(
      BigDecimal totalEstimatedHours,
      BigDecimal totalActualHours,
      BigDecimal unassignedIssueActualHours,
      BigDecimal totalVarianceHours,
      BigDecimal totalConsumptionRate,
      int overrunIssueCount,
      List<TimeBudgetProjectRowDto> projects,
      List<TimeBudgetIssueRowDto> issues) {}

  /** ニュース作成・更新リクエスト DTO。 */
  public record NewsRequest(
      Long projectId, String title, String summary, String content, Boolean pinned) {}

  /** ニュース一覧・マイページ表示用 DTO。 */
  public record NewsSummaryDto(
      Long id,
      Long projectId,
      String projectIdentifier,
      String projectName,
      boolean global,
      String title,
      String summary,
      boolean pinned,
      Long authorId,
      String authorUsername,
      String authorDisplayName,
      long commentCount,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      boolean canEdit,
      boolean canDelete) {}

  /** ニュースコメント作成・更新リクエスト DTO。 */
  public record NewsCommentRequest(String content) {}

  /** ニュースコメント DTO。 */
  public record NewsCommentDto(
      Long id,
      Long newsId,
      Long userId,
      String username,
      String userDisplayName,
      String content,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      boolean edited,
      boolean canEdit,
      boolean canDelete) {}

  /** ニュース詳細 DTO（コメント一覧含む）。 */
  public record NewsDetailDto(
      Long id,
      Long projectId,
      String projectIdentifier,
      String projectName,
      boolean global,
      String title,
      String summary,
      String content,
      boolean pinned,
      Long authorId,
      String authorUsername,
      String authorDisplayName,
      long commentCount,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      boolean canEdit,
      boolean canDelete,
      boolean canComment,
      List<NewsCommentDto> comments) {}

  /** ニュース作成権限確認 DTO。 */
  public record NewsPermissionDto(
      boolean canCreateGlobal, boolean canCreateInProject, List<Long> creatableProjectIds) {}

  /** 横断検索結果項目 DTO。 */
  public record GlobalSearchItemDto(
      String type,
      String typeLabel,
      Long id,
      Long parentId,
      Long projectId,
      String projectName,
      String title,
      String snippet,
      String authorName,
      OffsetDateTime occurredAt) {}

  /** 横断検索レスポンス DTO。 */
  public record GlobalSearchResponseDto(
      String query,
      List<String> terms,
      boolean executed,
      Long projectId,
      boolean titleOnly,
      List<String> selectedTypes,
      Map<String, Long> facetCounts,
      long totalCount,
      long displayedTotalCount,
      boolean truncated,
      int page,
      int size,
      int totalPages,
      List<GlobalSearchItemDto> items) {}
}
