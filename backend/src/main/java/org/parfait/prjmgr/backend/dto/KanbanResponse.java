package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.util.List;

/** カンバンボード描画用データの集約レスポンス DTO。 */
public record KanbanResponse(
    LocalDate today,
    boolean includeClosed,
    int totalCount,
    int limit,
    boolean truncated,
    List<KanbanColumn> columns) {}
