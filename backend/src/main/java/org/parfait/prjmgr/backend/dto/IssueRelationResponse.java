package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.IssueRelation;

/** 関連チケットレスポンス DTO。 */
public record IssueRelationResponse(
    Long id, Long issueFromId, Long issueToId, String relationType, OffsetDateTime createdAt) {

  public static IssueRelationResponse from(IssueRelation relation) {
    return new IssueRelationResponse(
        relation.getId(),
        relation.getIssueFrom().getId(),
        relation.getIssueTo().getId(),
        relation.getRelationType(),
        relation.getCreatedAt());
  }
}
