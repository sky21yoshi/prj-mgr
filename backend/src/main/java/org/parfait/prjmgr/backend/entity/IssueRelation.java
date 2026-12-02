package org.parfait.prjmgr.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.OffsetDateTime;

/** 関連チケットエンティティ。 */
@Entity
@Table(
    name = "issue_relations",
    uniqueConstraints =
        @UniqueConstraint(columnNames = {"issue_from_id", "issue_to_id", "relation_type"}))
public class IssueRelation {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "issue_from_id", nullable = false)
  private Issue issueFrom;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "issue_to_id", nullable = false)
  private Issue issueTo;

  @Column(name = "relation_type", nullable = false, length = 32)
  private String relationType;

  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  /** 登録時に作成日時を設定します。 */
  @PrePersist
  protected void onCreate() {
    this.createdAt = OffsetDateTime.now();
  }

  public Long getId() {
    return id;
  }

  public Issue getIssueFrom() {
    return issueFrom;
  }

  public void setIssueFrom(Issue issueFrom) {
    this.issueFrom = issueFrom;
  }

  public Issue getIssueTo() {
    return issueTo;
  }

  public void setIssueTo(Issue issueTo) {
    this.issueTo = issueTo;
  }

  public String getRelationType() {
    return relationType;
  }

  public void setRelationType(String relationType) {
    this.relationType = relationType;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }
}
