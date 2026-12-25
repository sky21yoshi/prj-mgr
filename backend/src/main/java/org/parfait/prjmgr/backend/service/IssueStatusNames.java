package org.parfait.prjmgr.backend.service;

/** チケットステータス名に関するシステム既定の定数定義。 */
public final class IssueStatusNames {

  /** 新規ステータス名。 */
  public static final String NEW = "新規";

  /** 進行中ステータス名。 */
  public static final String IN_PROGRESS = "進行中";

  /** 完了ステータス名。 */
  public static final String COMPLETED = "完了";

  /** 却下ステータス名。 */
  public static final String REJECTED = "却下";

  private IssueStatusNames() {}
}
