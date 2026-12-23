package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.entity.Version;

/** カレンダー画面に表示するバージョン（マイルストーン）期日 DTO。 */
public record CalendarMilestoneItem(
    Long id, Long projectId, String projectName, String name, LocalDate dueDate, String status) {

  /**
   * {@link Version} エンティティからカレンダー用マイルストーン DTO を生成します。
   *
   * @param version バージョンエンティティ（dueDate 設定済み）
   * @return カレンダー用マイルストーン DTO
   */
  public static CalendarMilestoneItem from(Version version) {
    return new CalendarMilestoneItem(
        version.getId(),
        version.getProject().getId(),
        version.getProject().getName(),
        version.getName(),
        version.getDueDate(),
        version.getStatus());
  }
}
