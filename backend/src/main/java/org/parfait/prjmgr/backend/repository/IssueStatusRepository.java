package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link IssueStatus} エンティティ用リポジトリ。 */
public interface IssueStatusRepository extends JpaRepository<IssueStatus, Long> {

  List<IssueStatus> findAllByOrderByDisplayOrderAsc();
}
