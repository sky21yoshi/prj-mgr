package org.parfait.prjmgr.backend.dto;

/** カンバンボードからのチケットステータス移動レスポンス DTO。 */
public record KanbanMoveResponse(
    Long issueId,
    Long statusId,
    String statusName,
    boolean closed,
    short doneRatio,
    boolean overdue,
    boolean changed,
    boolean parentRefreshRequired) {}
