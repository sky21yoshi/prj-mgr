package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** カンバンボードからのチケットステータス移動リクエスト DTO。 */
public record KanbanMoveRequest(
    @NotNull(message = "移動先ステータスIDは必須です") @Positive(message = "移動先ステータスIDは正の整数で指定してください")
        Long statusId) {}
