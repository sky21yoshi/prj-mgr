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

/** グループ所属メンバーエンティティ。 */
@Entity
@Table(name = "user_group_members")
public class UserGroupMember {

  @EmbeddedId private UserGroupMemberId id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @MapsId("groupId")
  @JoinColumn(name = "group_id", nullable = false)
  private UserGroup group;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @MapsId("userId")
  @JoinColumn(name = "user_id", nullable = false)
  private User user;

  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  /** 登録時に作成日時を設定します。 */
  @PrePersist
  protected void onCreate() {
    this.createdAt = OffsetDateTime.now();
  }

  public UserGroupMemberId getId() {
    return id;
  }

  public void setId(UserGroupMemberId id) {
    this.id = id;
  }

  public UserGroup getGroup() {
    return group;
  }

  public void setGroup(UserGroup group) {
    this.group = group;
  }

  public User getUser() {
    return user;
  }

  public void setUser(User user) {
    this.user = user;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }
}
