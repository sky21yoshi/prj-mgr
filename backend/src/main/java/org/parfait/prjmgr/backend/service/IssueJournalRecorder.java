package org.parfait.prjmgr.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.User;

/**
 * チケット更新履歴（ジャーナル）の差分記録・値整形・エンティティ組み立てを集約するユーティリティ。
 *
 * <p>{@link IssueService}・{@link IssueBulkCsvService}・{@link IssueRollupService}・{@link
 * GitHubWebhookService} 間で一貫した差分フォーマットを提供します。
 */
public final class IssueJournalRecorder {

  private IssueJournalRecorder() {}

  /**
   * 変更前後の値を比較し、差異がある場合に差分エントリを履歴詳細リストへ追加します。
   *
   * @param details 差分を追加するリスト
   * @param field フィールド名
   * @param oldVal 変更前の値
   * @param newVal 変更後の値
   */
  public static void recordDiff(
      List<Map<String, Object>> details, String field, Object oldVal, Object newVal) {
    if (!Objects.equals(oldVal, newVal)) {
      details.add(
          Map.of(
              "field",
              field,
              "oldValue",
              oldVal != null ? oldVal : "",
              "newValue",
              newVal != null ? newVal : ""));
    }
  }

  /** 日付値を履歴記録用の ISO 文字列へ変換します（{@code null} はそのまま {@code null}）。 */
  public static String formatDate(LocalDate date) {
    return date != null ? date.toString() : null;
  }

  /** 小数値を履歴記録用の小数第 2 位固定文字列へ整形します（{@code null} はそのまま {@code null}）。 */
  public static String formatDecimal(BigDecimal value) {
    return value != null ? value.setScale(2, RoundingMode.HALF_UP).toPlainString() : null;
  }

  /** 空文字を {@code null} に正規化します。 */
  public static String normalizeBlankToNull(String value) {
    return value == null || value.isEmpty() ? null : value;
  }

  /**
   * チケット履歴エンティティを組み立てます。
   *
   * @param issue 対象チケット
   * @param user 更新実行ユーザー
   * @param notes コメント本文（任意）
   * @param details 変更差分一覧
   * @return 生成された {@link IssueJournal}
   */
  public static IssueJournal buildJournal(
      Issue issue, User user, String notes, List<Map<String, Object>> details) {
    IssueJournal journal = new IssueJournal();
    journal.setIssue(issue);
    journal.setUser(user);
    journal.setNotes(notes);
    journal.setDetails(details);
    return journal;
  }
}
