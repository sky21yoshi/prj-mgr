package org.parfait.prjmgr.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** {@link IssueCommit} の複合主キー。 */
@Embeddable
public class IssueCommitId implements Serializable {

  @Column(name = "issue_id")
  private Long issueId;

  @Column(name = "commit_id")
  private Long commitId;

  /** JPA 用デフォルトコンストラクタ。 */
  public IssueCommitId() {}

  /**
   * チケット ID とコミット ID から複合主キーを生成します。
   *
   * @param issueId チケット ID
   * @param commitId コミット ID
   */
  public IssueCommitId(Long issueId, Long commitId) {
    this.issueId = issueId;
    this.commitId = commitId;
  }

  public Long getIssueId() {
    return issueId;
  }

  public Long getCommitId() {
    return commitId;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof IssueCommitId that)) {
      return false;
    }
    return Objects.equals(issueId, that.issueId) && Objects.equals(commitId, that.commitId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(issueId, commitId);
  }
}
