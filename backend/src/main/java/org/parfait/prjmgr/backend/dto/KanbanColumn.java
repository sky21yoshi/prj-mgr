package org.parfait.prjmgr.backend.dto;

import java.util.List;

/** カンバンボードの 1 ステータス列（レーン）を表す DTO。 */
public record KanbanColumn(
    Long statusId, String statusName, boolean closed, int count, List<KanbanCardItem> cards) {}
