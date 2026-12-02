package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** チケット作成・更新リクエスト DTO。 */
public record IssueRequest(
    @NotNull(message = "プロジェクトIDは必須です") Long projectId,
    @NotNull(message = "トラッカーIDは必須です") Long trackerId,
    @NotNull(message = "ステータスIDは必須です") Long statusId,
    @NotNull(message = "優先度IDは必須です") Long priorityId,
    Long parentId,
    Long versionId,
    @NotBlank(message = "題名は必須です") @Size(max = 255) String subject,
    String description,
    Long assigneeId,
    Long assigneeGroupId,
    LocalDate startDate,
    LocalDate dueDate,
    BigDecimal estimatedHours,
    @Min(value = 0, message = "進捗率は0以上で指定してください") @Max(value = 100, message = "進捗率は100以下で指定してください")
        Short doneRatio,
    String notes) {}
