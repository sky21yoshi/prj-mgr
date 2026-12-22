package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.util.List;

/** プロジェクト単位のロードマップ集約レスポンス DTO。 */
public record RoadmapResponse(
    Long projectId,
    String projectIdentifier,
    String projectName,
    LocalDate today,
    boolean includeClosed,
    Long trackerId,
    List<RoadmapVersionItem> versions,
    int unassignedOpenCount,
    List<RoadmapIssueItem> unassignedOpenIssues) {}
