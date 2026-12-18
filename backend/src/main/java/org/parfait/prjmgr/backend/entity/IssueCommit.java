package org.parfait.prjmgr.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** チケットと GitHub コミットの紐付けエンティティ。 */
@Entity
@Table(name = "issue_commits")
public class IssueCommit {

  @EmbeddedId private IssueCommitId id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @MapsId("issueId")
  @JoinColumn(name = "issue_id", nullable = false)
  private Issue issue;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @MapsId("commitId")
  @JoinColumn(name = "commit_id", nullable = false)
  private RepositoryCommit commit;

  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  /** JPA 用デフォルトコンストラクタ。 */
  public IssueCommit() {}

  /**
   * チケットとコミットの紐付けを生成します。
   *
   * @param issue チケットエンティティ
   * @param commit コミットエンティティ
   */
  public IssueCommit(Issue issue, RepositoryCommit commit) {
    this.id = new IssueCommitId(issue.getId(), commit.getId());
    this.issue = issue;
    this.commit = commit;
  }

  /** 登録時に作成日時を設定します。 */
  @PrePersist
  protected void onCreate() {
    this.createdAt = OffsetDateTime.now();
  }

  public IssueCommitId getId() {
    return id;
  }

  public Issue getIssue() {
    return issue;
  }

  public RepositoryCommit getCommit() {
    return commit;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }
}
