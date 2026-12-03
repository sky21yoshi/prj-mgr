package org.parfait.prjmgr.backend.dto;

import java.util.List;

/**
 * テンプレートを用いた一括チケット登録のレスポンス DTO。
 *
 * @param createdCount 作成されたチケット件数
 * @param issues 作成されたチケット一覧
 */
public record BulkIssueCreateResponse(int createdCount, List<IssueResponse> issues) {}
