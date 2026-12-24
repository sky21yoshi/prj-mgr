package org.parfait.prjmgr.backend.dto;

import java.util.List;

/** Wiki ページの 2 版間差分比較レスポンス DTO。 */
public record WikiDiffResponse(
    Long wikiPageId,
    int fromVersion,
    int toVersion,
    String fromTitle,
    String toTitle,
    List<WikiDiffLine> lines) {}
