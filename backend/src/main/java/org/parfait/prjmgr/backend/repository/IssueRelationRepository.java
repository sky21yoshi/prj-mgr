package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueRelation;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link IssueRelation} エンティティ用リポジトリ。 */
public interface IssueRelationRepository extends JpaRepository<IssueRelation, Long> {

  /** 関連元または関連先のチケット ID に一致する関連情報一覧を取得します。 */
  List<IssueRelation> findByIssueFromIdOrIssueToId(Long issueFromId, Long issueToId);

  /** 指定された関連元・関連先チケット ID および関連種別の組み合わせが存在するか判定します。 */
  boolean existsByIssueFromIdAndIssueToIdAndRelationType(
      Long issueFromId, Long issueToId, String relationType);
}
