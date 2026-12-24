package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;
import org.parfait.prjmgr.backend.entity.WikiPage;

/** Wiki ページ詳細レスポンス DTO。 */
public record WikiPageResponse(
    Long id,
    Long projectId,
    String projectName,
    Long parentId,
    String parentTitle,
    String title,
    String content,
    int version,
    Long authorId,
    String authorName,
    Long updatedById,
    String updatedByName,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    List<WikiBreadcrumb> breadcrumbs,
    List<WikiBreadcrumb> children,
    boolean canEdit,
    boolean canDelete,
    boolean unchanged) {

  /** パンくずリスト・子ページリンク用の軽量ページ参照 DTO。 */
  public record WikiBreadcrumb(Long id, String title) {}

  /** {@link WikiPage} エンティティと階層・権限情報から詳細レスポンス DTO を生成します。 */
  public static WikiPageResponse from(
      WikiPage page,
      List<WikiBreadcrumb> breadcrumbs,
      List<WikiBreadcrumb> children,
      boolean canEdit,
      boolean canDelete,
      boolean unchanged) {
    return new WikiPageResponse(
        page.getId(),
        page.getProject().getId(),
        page.getProject().getName(),
        page.getParent() != null ? page.getParent().getId() : null,
        page.getParent() != null ? page.getParent().getTitle() : null,
        page.getTitle(),
        page.getContent(),
        page.getVersion(),
        page.getAuthor().getId(),
        page.getAuthor().getDisplayName(),
        page.getUpdatedBy().getId(),
        page.getUpdatedBy().getDisplayName(),
        page.getCreatedAt(),
        page.getUpdatedAt(),
        breadcrumbs != null ? breadcrumbs : List.of(),
        children != null ? children : List.of(),
        canEdit,
        canDelete,
        unchanged);
  }
}
