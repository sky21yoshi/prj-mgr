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
    List<RoadmapIssueItem> unassignedOpenIssues,
    boolean canManageVersions) {

  /** 既存呼び出し元・テスト互換のための 9 引数コンストラクタ（canManageVersions=false）。 */
  public RoadmapResponse(
      Long projectId,
      String projectIdentifier,
      String projectName,
      LocalDate today,
      boolean includeClosed,
      Long trackerId,
      List<RoadmapVersionItem> versions,
      int unassignedOpenCount,
      List<RoadmapIssueItem> unassignedOpenIssues) {
    this(
        projectId,
        projectIdentifier,
        projectName,
        today,
        includeClosed,
        trackerId,
        versions,
        unassignedOpenCount,
        unassignedOpenIssues,
        false);
  }
}
