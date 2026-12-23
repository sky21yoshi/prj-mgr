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
    OffsetDateTime createdAt,
    List<String> displayDetails,
    OffsetDateTime updatedAt,
    boolean editable) {

  /** 既存呼び出し元（7 引数）との後方互換用コンストラクタ。 */
  public IssueJournalResponse(
      Long id,
      Long issueId,
      Long userId,
      String userName,
      String notes,
      List<Map<String, Object>> details,
      OffsetDateTime createdAt) {
    this(id, issueId, userId, userName, notes, details, createdAt, List.of(), null, false);
  }

  /** 既存呼び出し元（8 引数）との後方互換用コンストラクタ。 */
  public IssueJournalResponse(
      Long id,
      Long issueId,
      Long userId,
      String userName,
      String notes,
      List<Map<String, Object>> details,
      OffsetDateTime createdAt,
      List<String> displayDetails) {
    this(id, issueId, userId, userName, notes, details, createdAt, displayDetails, null, false);
  }

  /** {@link IssueJournal} エンティティからレスポンス DTO を生成します。 */
  public static IssueJournalResponse from(IssueJournal journal) {
    return from(journal, List.of(), false);
  }

  /**
   * {@link IssueJournal} エンティティと日本語整形済み表示行リストからレスポンス DTO を生成します。
   *
   * @param journal チケット変更履歴エンティティ
   * @param displayDetails 日本語ラベル・名称解決済みの表示用差分行リスト
   * @return レスポンス DTO
   */
  public static IssueJournalResponse from(IssueJournal journal, List<String> displayDetails) {
    return from(journal, displayDetails, false);
  }

  /**
   * {@link IssueJournal} エンティティ・日本語整形済み表示行リスト・編集可否フラグからレスポンス DTO を生成します。
   *
   * @param journal チケット変更履歴エンティティ
   * @param displayDetails 日本語ラベル・名称解決済みの表示用差分行リスト
   * @param editable 閲覧ユーザーがコメントの編集・削除を実行可能か
   * @return レスポンス DTO
   */
  public static IssueJournalResponse from(
      IssueJournal journal, List<String> displayDetails, boolean editable) {
    return new IssueJournalResponse(
        journal.getId(),
        journal.getIssue().getId(),
        journal.getUser().getId(),
        journal.getUser().getDisplayName(),
        journal.getNotes(),
        journal.getDetails(),
        journal.getCreatedAt(),
        displayDetails != null ? displayDetails : List.of(),
        journal.getUpdatedAt(),
        editable);
  }
}
