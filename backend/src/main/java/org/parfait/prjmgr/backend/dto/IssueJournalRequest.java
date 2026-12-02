package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** チケットコメント投稿リクエスト DTO。 */
public record IssueJournalRequest(@NotBlank(message = "コメント内容は必須です") String notes) {}
