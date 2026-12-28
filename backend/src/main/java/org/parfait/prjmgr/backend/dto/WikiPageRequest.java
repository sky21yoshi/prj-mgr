package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Wiki ページの作成・更新リクエスト DTO。 */
public record WikiPageRequest(
    @NotBlank(message = "{validation.title.required}")
        @Size(max = 200, message = "{validation.title.size200}")
        String title,
    String content,
    Long parentId,
    @Size(max = 255, message = "{validation.wiki.changeComment.size}") String changeComment,
    Integer expectedVersion) {}
