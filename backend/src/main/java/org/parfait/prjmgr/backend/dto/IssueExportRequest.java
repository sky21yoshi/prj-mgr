package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** チケット CSV エクスポートリクエスト DTO。 */
public record IssueExportRequest(
    @NotEmpty(message = "エクスポート対象チケットIDを1件以上指定してください")
        @Size(max = 500, message = "CSVエクスポートは1回あたり最大500件までです")
        List<Long> issueIds) {}
