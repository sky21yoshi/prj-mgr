package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.entity.Version;

/** ガントチャートのタイムライン上に表示するバージョン（マイルストーン）DTO。 */
public record GanttMilestoneItem(
    Long id, Long projectId, String projectName, String name, LocalDate dueDate, String status) {

  /**
   * {@link Version} エンティティからマイルストーン DTO を生成します。
   *
   * @param version バージョンエンティティ（dueDate が設定済みであること）
   * @return マイルストーン DTO
   */
  public static GanttMilestoneItem from(Version version) {
    return new GanttMilestoneItem(
        version.getId(),
        version.getProject().getId(),
        version.getProject().getName(),
        version.getName(),
        version.getDueDate(),
        version.getStatus());
  }
}
