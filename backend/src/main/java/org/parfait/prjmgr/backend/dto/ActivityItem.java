package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 活動（アクティビティ）タイムライン上の 1 イベントを表す DTO。 */
public record ActivityItem(
    String eventType,
    String eventTypeLabel,
    Long sourceId,
    OffsetDateTime occurredAt,
    LocalDate occurredDate,
    Long projectId,
    String projectName,
    Long targetId,
    String title,
    String summary,
    String actorName) {}
