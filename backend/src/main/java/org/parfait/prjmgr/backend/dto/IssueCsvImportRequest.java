package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

/** チケット CSV 一括インポートリクエスト DTO。 */
public record IssueCsvImportRequest(
    @NotNull(message = "{validation.csv.import.mode.required}") String mode,
    Long defaultProjectId,
    @NotNull(message = "{validation.csv.import.columns.required}") Set<String> presentColumns,
    @NotEmpty(message = "{validation.csv.import.rows.required}")
        @Size(max = 500, message = "{validation.csv.import.maxRows}")
        List<IssueCsvImportRow> rows) {

  /** CSV インポート 1 行分の生データ DTO。 */
  public record IssueCsvImportRow(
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
      String doneRatio) {

    /** 既存テスト互換のための 16 引数コンストラクタ（実績開始日・完了日なし）。 */
    public IssueCsvImportRow(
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
        String estimatedHours,
        String doneRatio) {
      this(
          rowNumber,
          id,
          projectIdentifier,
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
          "",
          "",
          estimatedHours,
          doneRatio);
    }
  }
}
