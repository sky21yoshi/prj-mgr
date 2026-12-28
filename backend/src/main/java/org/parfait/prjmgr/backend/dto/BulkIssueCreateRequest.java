package org.parfait.prjmgr.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * テンプレートを用いた一括チケット登録リクエスト DTO。
 *
 * @param projectId 対象プロジェクト ID
 * @param versionId 対象バージョン ID（任意）
 * @param assigneeId 共通担当者ユーザー ID（任意）
 * @param assigneeGroupId 共通担当グループ ID（任意）
 * @param parentId 共通親チケット ID（任意）
 * @param createParentChildSet 1件目を親、2件目以降を子として作成するフラグ（任意）
 * @param variables プレースホルダー変数マップ（任意）
 * @param items 明細単位の選択・上書きリスト（任意）
 * @param startDate 共通開始予定日（任意）
 */
public record BulkIssueCreateRequest(
    @NotNull(message = "{validation.issue.bulkCreate.projectId.required}") Long projectId,
    Long versionId,
    Long assigneeId,
    Long assigneeGroupId,
    Long parentId,
    Boolean createParentChildSet,
    Map<String, String> variables,
    @Valid List<BulkIssueItemOverride> items,
    LocalDate startDate) {

  /** 既存呼び出し元（5 引数）との後方互換用コンストラクタ。 */
  public BulkIssueCreateRequest(
      Long projectId, Long versionId, Long assigneeId, Long assigneeGroupId, Long parentId) {
    this(projectId, versionId, assigneeId, assigneeGroupId, parentId, null, null, null, null);
  }

  /** 既存呼び出し元（8 引数）との後方互換用コンストラクタ。 */
  public BulkIssueCreateRequest(
      Long projectId,
      Long versionId,
      Long assigneeId,
      Long assigneeGroupId,
      Long parentId,
      Boolean createParentChildSet,
      Map<String, String> variables,
      List<BulkIssueItemOverride> items) {
    this(
        projectId,
        versionId,
        assigneeId,
        assigneeGroupId,
        parentId,
        createParentChildSet,
        variables,
        items,
        null);
  }
}
