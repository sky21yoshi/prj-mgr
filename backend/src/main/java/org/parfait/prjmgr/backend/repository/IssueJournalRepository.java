package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link IssueJournal} エンティティ用リポジトリ。 */
public interface IssueJournalRepository extends JpaRepository<IssueJournal, Long> {

  List<IssueJournal> findByIssueIdOrderByCreatedAtAsc(Long issueId);
}
