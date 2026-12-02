package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.IssueWatcher;

/** チケットウォッチャーレスポンス DTO。 */
public record IssueWatcherResponse(
    Long issueId, Long userId, String username, String displayName, OffsetDateTime createdAt) {

  /** {@link IssueWatcher} エンティティからレスポンス DTO を生成します。 */
  public static IssueWatcherResponse from(IssueWatcher watcher) {
    return new IssueWatcherResponse(
        watcher.getIssue().getId(),
        watcher.getUser().getId(),
        watcher.getUser().getUsername(),
        watcher.getUser().getDisplayName(),
        watcher.getCreatedAt());
  }
}
