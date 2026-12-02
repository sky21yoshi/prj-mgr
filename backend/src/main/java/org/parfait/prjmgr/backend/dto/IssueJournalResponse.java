package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.parfait.prjmgr.backend.entity.IssueJournal;

/** チケット変更履歴・コメントレスポンス DTO。 */
public record IssueJournalResponse(
    Long id,
    Long issueId,
    Long userId,
    String userName,
    String notes,
    List<Map<String, Object>> details,
    OffsetDateTime createdAt) {

  /** {@link IssueJournal} エンティティからレスポンス DTO を生成します。 */
  public static IssueJournalResponse from(IssueJournal journal) {
    return new IssueJournalResponse(
        journal.getId(),
        journal.getIssue().getId(),
        journal.getUser().getId(),
        journal.getUser().getDisplayName(),
        journal.getNotes(),
        journal.getDetails(),
        journal.getCreatedAt());
  }
}
