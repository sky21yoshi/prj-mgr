package org.parfait.prjmgr.backend.dto;

import java.util.List;

/** チケット CSV 一括インポート結果レスポンス DTO。 */
public record IssueCsvImportResponse(
    int totalCount, int createdCount, int updatedCount, List<IssueResponse> issues) {}
