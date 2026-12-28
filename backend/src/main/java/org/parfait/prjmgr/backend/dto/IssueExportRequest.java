package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** チケット CSV エクスポートリクエスト DTO。 */
public record IssueExportRequest(
    @NotEmpty(message = "{validation.csv.export.issueIds.required}")
        @Size(max = 500, message = "{validation.csv.export.maxRows}")
        List<Long> issueIds) {}
