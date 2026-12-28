package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** チケット作成・更新リクエスト DTO。 */
public record IssueRequest(
    @NotNull(message = "{validation.project.id.required}") Long projectId,
    @NotNull(message = "{validation.issue.trackerId.required}") Long trackerId,
    @NotNull(message = "{validation.issue.statusId.required}") Long statusId,
    @NotNull(message = "{validation.issue.priorityId.required}") Long priorityId,
    Long parentId,
    Long versionId,
    @NotBlank(message = "{validation.issue.subject.required}") @Size(max = 255) String subject,
    String description,
    Long assigneeId,
    Long assigneeGroupId,
    LocalDate startDate,
    LocalDate dueDate,
    LocalDate actualStartDate,
    LocalDate actualEndDate,
    @DecimalMin(value = "0.0", message = "{validation.issue.estimatedHours.min}")
        @Digits(integer = 6, fraction = 2, message = "{validation.issue.estimatedHours.digits}")
        BigDecimal estimatedHours,
    @Min(value = 0, message = "{validation.issue.doneRatio.min}")
        @Max(value = 100, message = "{validation.issue.doneRatio.max}")
        Short doneRatio,
    String notes,
    Integer lockVersion) {

  /** 既存呼び出し元・テスト互換のための 17 引数コンストラクタ（lockVersion 未指定）。 */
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

  /** 既存呼び出し元・テスト互換のための 15 引数コンストラクタ（実績開始日・完了日・lockVersion なし）。 */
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
      @DecimalMin(value = "0.0", message = "{validation.issue.estimatedHours.min}")
          @Digits(integer = 6, fraction = 2, message = "{validation.issue.estimatedHours.digits}")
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
        null,
        null,
        estimatedHours,
        doneRatio,
        notes,
        null);
  }
}
