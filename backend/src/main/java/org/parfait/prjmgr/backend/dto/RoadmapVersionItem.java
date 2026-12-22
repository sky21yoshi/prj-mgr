package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** ロードマップ画面のバージョン別進捗・達成状況サマリー DTO。 */
public record RoadmapVersionItem(
    Long id,
    String name,
    String description,
    LocalDate dueDate,
    String status,
    boolean overdue,
    int totalIssueCount,
    int closedIssueCount,
    int openIssueCount,
    int rejectedIssueCount,
    int progressRate,
    BigDecimal estimatedHoursTotal,
    BigDecimal spentHoursTotal,
    boolean overBudget,
    List<RoadmapIssueItem> issues) {}
