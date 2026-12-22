package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueWatcher;
import org.parfait.prjmgr.backend.entity.IssueWatcherId;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link IssueWatcher} エンティティ用リポジトリ。 */
public interface IssueWatcherRepository extends JpaRepository<IssueWatcher, IssueWatcherId> {

  /** 指定チケット ID に紐づくウォッチャー一覧を取得します。 */
  List<IssueWatcher> findByIdIssueId(Long issueId);

  /** 指定ユーザー ID がウォッチャーとして登録している一覧を取得します。 */
  List<IssueWatcher> findByIdUserId(Long userId);
}
