package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.UserGroupMember;
import org.parfait.prjmgr.backend.entity.UserGroupMemberId;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link UserGroupMember} エンティティ用リポジトリ。 */
public interface UserGroupMemberRepository
    extends JpaRepository<UserGroupMember, UserGroupMemberId> {

  List<UserGroupMember> findByIdGroupId(Long groupId);
}
