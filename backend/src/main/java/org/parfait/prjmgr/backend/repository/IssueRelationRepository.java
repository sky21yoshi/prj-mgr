package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueRelation;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link IssueRelation} エンティティ用リポジトリ。 */
public interface IssueRelationRepository extends JpaRepository<IssueRelation, Long> {

  List<IssueRelation> findByIssueFromIdOrIssueToId(Long issueFromId, Long issueToId);

  boolean existsByIssueFromIdAndIssueToIdAndRelationType(
      Long issueFromId, Long issueToId, String relationType);
}
