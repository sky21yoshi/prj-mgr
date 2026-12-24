package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.WikiPageRevision;

/** Wiki ページ版履歴（リビジョン）レスポンス DTO。 */
public record WikiRevisionResponse(
    Long id,
    Long wikiPageId,
    int version,
    String title,
    String content,
    String changeComment,
    Long authorId,
    String authorName,
    OffsetDateTime createdAt) {

  /** {@link WikiPageRevision} エンティティからレスポンス DTO を生成します。 */
  public static WikiRevisionResponse from(WikiPageRevision revision) {
    return new WikiRevisionResponse(
        revision.getId(),
        revision.getWikiPage().getId(),
        revision.getVersion(),
        revision.getTitle(),
        revision.getContent(),
        revision.getChangeComment(),
        revision.getAuthor().getId(),
        revision.getAuthor().getDisplayName(),
        revision.getCreatedAt());
  }
}
