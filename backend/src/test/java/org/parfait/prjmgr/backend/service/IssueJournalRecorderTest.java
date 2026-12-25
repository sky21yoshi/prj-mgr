package org.parfait.prjmgr.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.User;

/** {@link IssueJournalRecorder} の単体テスト。 */
class IssueJournalRecorderTest {

  @Test
  void recordsOnlyChangedFieldsAndNormalizesValues() {
    List<Map<String, Object>> details = new ArrayList<>();
    IssueJournalRecorder.recordDiff(details, "subject", "旧題名", "新題名");
    IssueJournalRecorder.recordDiff(details, "statusId", 1L, 1L);
    IssueJournalRecorder.recordDiff(details, "dueDate", null, "2026-12-31");

    assertThat(details).hasSize(2);
    assertThat(details.get(0)).containsEntry("field", "subject").containsEntry("oldValue", "旧題名");
    assertThat(details.get(1)).containsEntry("field", "dueDate").containsEntry("oldValue", "");
  }

  @Test
  void formatsDecimalDateBlankAndBuildsJournal() {
    assertThat(IssueJournalRecorder.formatDecimal(new BigDecimal("4"))).isEqualTo("4.00");
    assertThat(IssueJournalRecorder.formatDecimal(new BigDecimal("1.236"))).isEqualTo("1.24");
    assertThat(IssueJournalRecorder.formatDecimal(null)).isNull();
    assertThat(IssueJournalRecorder.formatDate(LocalDate.of(2026, 12, 25))).isEqualTo("2026-12-25");
    assertThat(IssueJournalRecorder.formatDate(null)).isNull();
    assertThat(IssueJournalRecorder.normalizeBlankToNull("")).isNull();
    assertThat(IssueJournalRecorder.normalizeBlankToNull("abc")).isEqualTo("abc");

    Issue issue = new Issue();
    User user = new User();
    List<Map<String, Object>> details =
        List.of(Map.of("field", "statusId", "oldValue", 1, "newValue", 2));
    IssueJournal journal = IssueJournalRecorder.buildJournal(issue, user, "更新メモ", details);
    assertThat(journal.getIssue()).isSameAs(issue);
    assertThat(journal.getUser()).isSameAs(user);
    assertThat(journal.getNotes()).isEqualTo("更新メモ");
    assertThat(journal.getDetails()).isEqualTo(details);
  }
}
