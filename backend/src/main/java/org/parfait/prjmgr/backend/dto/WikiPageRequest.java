package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Wiki ページの作成・更新リクエスト DTO。 */
public record WikiPageRequest(
    @NotBlank(message = "タイトルは必須です") @Size(max = 200, message = "タイトルは200文字以内で入力してください")
        String title,
    String content,
    Long parentId,
    @Size(max = 255, message = "変更コメントは255文字以内で入力してください") String changeComment,
    Integer expectedVersion) {}
