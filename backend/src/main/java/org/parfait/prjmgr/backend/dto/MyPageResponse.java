package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.util.List;

/** マイページ（ダッシュボード）のサマリー件数および各ウィジェット一覧を返却する集約 DTO。 */
public record MyPageResponse(
    LocalDate today,
    int dueSoonDays,
    int sectionLimit,
    int assignedTotalCount,
    int overdueTotalCount,
    int dueSoonTotalCount,
    int watchedTotalCount,
    List<MyPageIssueItem> assignedIssues,
    List<MyPageIssueItem> dueIssues,
    List<MyPageIssueItem> watchedIssues) {}
