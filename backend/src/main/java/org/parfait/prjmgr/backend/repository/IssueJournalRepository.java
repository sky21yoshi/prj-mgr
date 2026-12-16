package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link IssueJournal} エンティティ用リポジトリ。 */
public interface IssueJournalRepository extends JpaRepository<IssueJournal, Long> {

  /** 指定チケット ID の変更履歴・コメントを作成日時昇順で取得します。 */
  List<IssueJournal> findByIssueIdOrderByCreatedAtAsc(Long issueId);

  /** 指定チケット ID に紐づく変更履歴・コメントを一括削除します。 */
  void deleteByIssueId(Long issueId);
}
