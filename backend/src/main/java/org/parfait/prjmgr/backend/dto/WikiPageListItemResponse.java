package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.WikiPage;

/** Wiki ページ一覧表示用（階層深さ付き）レスポンス DTO。 */
public record WikiPageListItemResponse(
    Long id,
    Long projectId,
    Long parentId,
    String title,
    int version,
    Long updatedById,
    String updatedByName,
    OffsetDateTime updatedAt,
    int depth) {

  /** {@link WikiPage} エンティティと階層深さから一覧用 DTO を生成します。 */
  public static WikiPageListItemResponse from(WikiPage page, int depth) {
    return new WikiPageListItemResponse(
        page.getId(),
        page.getProject().getId(),
        page.getParent() != null ? page.getParent().getId() : null,
        page.getTitle(),
        page.getVersion(),
        page.getUpdatedBy().getId(),
        page.getUpdatedBy().getDisplayName(),
        page.getUpdatedAt(),
        depth);
  }
}
