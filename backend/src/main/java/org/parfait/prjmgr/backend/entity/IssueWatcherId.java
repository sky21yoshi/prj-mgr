package org.parfait.prjmgr.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** {@link IssueWatcher} の複合主キー。 */
@Embeddable
public class IssueWatcherId implements Serializable {

  @Column(name = "issue_id")
  private Long issueId;

  @Column(name = "user_id")
  private Long userId;

  public IssueWatcherId() {}

  public IssueWatcherId(Long issueId, Long userId) {
    this.issueId = issueId;
    this.userId = userId;
  }

  public Long getIssueId() {
    return issueId;
  }

  public Long getUserId() {
    return userId;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof IssueWatcherId that)) {
      return false;
    }
    return Objects.equals(issueId, that.issueId) && Objects.equals(userId, that.userId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(issueId, userId);
  }
}
