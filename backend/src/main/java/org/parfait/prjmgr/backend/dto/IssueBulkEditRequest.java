package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** チケット一括編集リクエスト DTO。 */
public record IssueBulkEditRequest(
    @NotEmpty(message = "対象チケットIDを1件以上指定してください") @Size(max = 100, message = "一括編集は1回あたり最大100件までです")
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
    @DecimalMin(value = "0.0", message = "予定工数は0以上で指定してください")
        @Digits(integer = 6, fraction = 2, message = "予定工数は整数部6桁・小数部2桁以内で指定してください")
        BigDecimal estimatedHours,
    boolean clearEstimatedHours,
    @Min(value = 0, message = "進捗率は0以上で指定してください") @Max(value = 100, message = "進捗率は100以下で指定してください")
        Short doneRatio,
    String notes) {

  /** 既存呼び出し元・テスト互換のための 18 引数コンストラクタ（実績開始日・完了日なし）。 */
  public IssueBulkEditRequest(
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
      BigDecimal estimatedHours,
      boolean clearEstimatedHours,
      Short doneRatio,
      String notes) {
    this(
        issueIds,
        trackerId,
        statusId,
        priorityId,
        assigneeId,
        clearAssignee,
        assigneeGroupId,
        clearAssigneeGroup,
        versionId,
        clearVersion,
        startDate,
        clearStartDate,
        dueDate,
        clearDueDate,
        null,
        false,
        null,
        false,
        estimatedHours,
        clearEstimatedHours,
        doneRatio,
        notes);
  }
}
