package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** カンバンボードからのチケットステータス移動リクエスト DTO。 */
public record KanbanMoveRequest(
    @NotNull(message = "{validation.kanban.statusId.required}")
        @Positive(message = "{validation.kanban.statusId.positive}")
        Long statusId) {}
