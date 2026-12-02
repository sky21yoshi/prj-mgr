package org.parfait.prjmgr.backend.dto;

import java.util.List;

/** マスタデータ一括レスポンス DTO。 */
public record MasterResponse(
    List<TrackerDto> trackers,
    List<IssueStatusDto> statuses,
    List<PriorityDto> priorities,
    List<RoleDto> roles) {

  /** トラッカー情報 DTO。 */
  public record TrackerDto(Long id, String name, String description, int displayOrder) {}

  /** チケットステータス情報 DTO。 */
  public record IssueStatusDto(Long id, String name, boolean closed, int displayOrder) {}

  /** 優先度情報 DTO。 */
  public record PriorityDto(Long id, String name, boolean defaultPriority, int displayOrder) {}

  /** ロール情報 DTO。 */
  public record RoleDto(
      Long id, String name, String description, List<String> permissions, int displayOrder) {}
}
