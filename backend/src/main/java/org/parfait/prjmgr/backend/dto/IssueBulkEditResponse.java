package org.parfait.prjmgr.backend.dto;

import java.util.List;

/** チケット一括編集レスポンス DTO。 */
public record IssueBulkEditResponse(int updatedCount, List<IssueResponse> issues) {}
