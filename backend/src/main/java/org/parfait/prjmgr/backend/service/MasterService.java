package org.parfait.prjmgr.backend.service;

import java.util.List;
import org.parfait.prjmgr.backend.dto.MasterResponse;
import org.parfait.prjmgr.backend.dto.MasterResponse.IssueStatusDto;
import org.parfait.prjmgr.backend.dto.MasterResponse.PriorityDto;
import org.parfait.prjmgr.backend.dto.MasterResponse.RoleDto;
import org.parfait.prjmgr.backend.dto.MasterResponse.TrackerDto;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** トラッカー・ステータス・優先度・ロールのマスタ参照サービス。 */
@Service
public class MasterService {

  private final TrackerRepository trackerRepository;
  private final IssueStatusRepository issueStatusRepository;
  private final PriorityRepository priorityRepository;
  private final RoleRepository roleRepository;

  public MasterService(
      TrackerRepository trackerRepository,
      IssueStatusRepository issueStatusRepository,
      PriorityRepository priorityRepository,
      RoleRepository roleRepository) {
    this.trackerRepository = trackerRepository;
    this.issueStatusRepository = issueStatusRepository;
    this.priorityRepository = priorityRepository;
    this.roleRepository = roleRepository;
  }

  /**
   * 全マスタデータを表示順で一括取得します。
   *
   * @return マスタデータ一覧
   */
  @Transactional(readOnly = true)
  public MasterResponse getAllMasters() {
    List<TrackerDto> trackers =
        trackerRepository.findAllByOrderByDisplayOrderAsc().stream()
            .map(
                t ->
                    new TrackerDto(t.getId(), t.getName(), t.getDescription(), t.getDisplayOrder()))
            .toList();
    List<IssueStatusDto> statuses =
        issueStatusRepository.findAllByOrderByDisplayOrderAsc().stream()
            .map(s -> new IssueStatusDto(s.getId(), s.getName(), s.isClosed(), s.getDisplayOrder()))
            .toList();
    List<PriorityDto> priorities =
        priorityRepository.findAllByOrderByDisplayOrderAsc().stream()
            .map(
                p ->
                    new PriorityDto(
                        p.getId(), p.getName(), p.isDefaultPriority(), p.getDisplayOrder()))
            .toList();
    List<RoleDto> roles =
        roleRepository.findAllByOrderByDisplayOrderAsc().stream()
            .map(
                r ->
                    new RoleDto(
                        r.getId(),
                        r.getName(),
                        r.getDescription(),
                        r.getPermissions(),
                        r.getDisplayOrder()))
            .toList();
    return new MasterResponse(trackers, statuses, priorities, roles);
  }
}
