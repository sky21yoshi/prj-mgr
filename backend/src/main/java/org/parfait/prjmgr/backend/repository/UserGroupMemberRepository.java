package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.UserGroupMember;
import org.parfait.prjmgr.backend.entity.UserGroupMemberId;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link UserGroupMember} エンティティ用リポジトリ。 */
public interface UserGroupMemberRepository
    extends JpaRepository<UserGroupMember, UserGroupMemberId> {

  /** 指定グループ ID に所属するグループメンバー一覧を取得します。 */
  List<UserGroupMember> findByIdGroupId(Long groupId);

  /** 指定ユーザー ID が所属しているグループメンバー一覧を取得します。 */
  List<UserGroupMember> findByIdUserId(Long userId);

  /** 指定グループ ID に所属するグループメンバー紐付けをすべて削除します。 */
  void deleteByIdGroupId(Long groupId);
}
