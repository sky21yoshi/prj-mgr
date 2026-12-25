package org.parfait.prjmgr.frontend.web;

/**
 * チケット一覧・ガント・カレンダー・カンバン画面で共通利用する統合担当者／正の整数 ID 解析ヘルパー。
 *
 * <p>統合担当者値は以下の形式をサポートします：
 *
 * <ul>
 *   <li>{@code user:<id>} — 個人担当者
 *   <li>{@code group:<id>} — グループ担当者
 *   <li>{@code __UNASSIGNED__} — 個人・グループともに未割り当て
 *   <li>{@code __UNASSIGNED_GROUP__} — グループ未設定
 * </ul>
 */
public final class IssueFilterParser {

  /** 個人・グループともに未割り当てを表す定数値。 */
  public static final String ASSIGNEE_UNASSIGNED = "__UNASSIGNED__";

  /** 担当グループ未設定を表す定数値。 */
  public static final String ASSIGNEE_UNASSIGNED_GROUP = "__UNASSIGNED_GROUP__";

  private static final String USER_PREFIX = "user:";
  private static final String GROUP_PREFIX = "group:";

  private IssueFilterParser() {}

  /**
   * 解析済みの統合担当者フィルタ結果。
   *
   * @param assigneeId 個人担当者 ID（未指定時は {@code null}）
   * @param assigneeGroupId 担当グループ ID（未指定時は {@code null}）
   * @param unassigned 個人・グループ未割り当てフィルタの場合は {@code true}
   * @param unassignedGroup 担当グループ未設定フィルタの場合は {@code true}
   * @param normalizedValue UI 選択状態復元用の正規化済み文字列
   */
  public record ParsedAssignee(
      Long assigneeId,
      Long assigneeGroupId,
      boolean unassigned,
      boolean unassignedGroup,
      String normalizedValue) {

    /** 未指定を表す空の解析結果。 */
    public static ParsedAssignee empty() {
      return new ParsedAssignee(null, null, false, false, "");
    }
  }

  /**
   * 統合担当者パラメータ文字列を解析して各フィルタ項目へ分解します。
   *
   * @param raw 入力値（任意）
   * @return 解析結果
   */
  public static ParsedAssignee parseAssignee(String raw) {
    if (raw == null || raw.isBlank()) {
      return ParsedAssignee.empty();
    }
    String trimmed = raw.trim();
    if (ASSIGNEE_UNASSIGNED.equals(trimmed)) {
      return new ParsedAssignee(null, null, true, false, ASSIGNEE_UNASSIGNED);
    }
    if (ASSIGNEE_UNASSIGNED_GROUP.equals(trimmed)) {
      return new ParsedAssignee(null, null, false, true, ASSIGNEE_UNASSIGNED_GROUP);
    }
    if (trimmed.startsWith(USER_PREFIX)) {
      Long id = parsePositiveLong(trimmed.substring(USER_PREFIX.length()));
      if (id != null) {
        return new ParsedAssignee(id, null, false, false, USER_PREFIX + id);
      }
    }
    if (trimmed.startsWith(GROUP_PREFIX)) {
      Long id = parsePositiveLong(trimmed.substring(GROUP_PREFIX.length()));
      if (id != null) {
        return new ParsedAssignee(null, id, false, false, GROUP_PREFIX + id);
      }
    }
    return ParsedAssignee.empty();
  }

  /**
   * 正の整数文字列を {@link Long} へ変換します。不正値・0 以下の場合は {@code null} を返します。
   *
   * @param raw 入力文字列
   * @return 正の {@link Long}、または {@code null}
   */
  public static Long parsePositiveLong(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      long value = Long.parseLong(raw.trim());
      return value > 0 ? value : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
