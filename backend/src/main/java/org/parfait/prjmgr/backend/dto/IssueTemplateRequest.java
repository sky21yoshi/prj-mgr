package org.parfait.prjmgr.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * チケットテンプレートの作成・更新リクエスト DTO。
 *
 * @param projectId 対象プロジェクト ID（null の場合はグローバル共通）
 * @param name テンプレート名
 * @param description テンプレートの説明
 * @param active 有効フラグ（null の場合は true）
 * @param items 定型チケット明細リスト（1件以上必須）
 */
public record IssueTemplateRequest(
    Long projectId,
    @NotBlank(message = "テンプレート名は必須です") @Size(max = 255, message = "テンプレート名は255文字以内で入力してください")
        String name,
    String description,
    Boolean active,
    @NotEmpty(message = "テンプレート明細は1件以上登録してください") @Valid List<IssueTemplateItemRequest> items) {}
