package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.UserGroupMember;
import org.parfait.prjmgr.backend.entity.UserGroupMemberId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link UserGroupMember} エンティティ用リポジトリ。 */
public interface UserGroupMemberRepository
    extends JpaRepository<UserGroupMember, UserGroupMemberId> {

  /** 指定グループ ID に所属するグループメンバー一覧を取得します。 */
  List<UserGroupMember> findByIdGroupId(Long groupId);

  /** 指定ユーザー ID が所属しているグループメンバー一覧を取得します。 */
  List<UserGroupMember> findByIdUserId(Long userId);

  /** 指定グループ ID に所属するグループメンバー紐付けを単一バルク DELETE で全削除します（PERF-M4）。 */
  @Modifying(flushAutomatically = true)
  @Query("DELETE FROM UserGroupMember m WHERE m.id.groupId = :groupId")
  void deleteByIdGroupId(@Param("groupId") Long groupId);
}
