package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.util.List;

/** 活動（アクティビティ）タイムライン集約レスポンス DTO。 */
public record ActivityResponse(
    LocalDate today,
    LocalDate fromDate,
    LocalDate toDate,
    Long projectId,
    List<String> selectedTypes,
    int limit,
    boolean truncated,
    List<ActivityItem> items) {}
