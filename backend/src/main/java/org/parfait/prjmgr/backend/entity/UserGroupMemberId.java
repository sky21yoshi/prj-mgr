package org.parfait.prjmgr.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** {@link UserGroupMember} の複合主キー。 */
@Embeddable
public class UserGroupMemberId implements Serializable {

  @Column(name = "group_id")
  private Long groupId;

  @Column(name = "user_id")
  private Long userId;

  public UserGroupMemberId() {}

  public UserGroupMemberId(Long groupId, Long userId) {
    this.groupId = groupId;
    this.userId = userId;
  }

  public Long getGroupId() {
    return groupId;
  }

  public Long getUserId() {
    return userId;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof UserGroupMemberId that)) {
      return false;
    }
    return Objects.equals(groupId, that.groupId) && Objects.equals(userId, that.userId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(groupId, userId);
  }
}
