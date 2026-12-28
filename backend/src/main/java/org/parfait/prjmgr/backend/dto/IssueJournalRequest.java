package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** チケットコメント投稿リクエスト DTO。 */
public record IssueJournalRequest(
    @NotBlank(message = "{validation.journal.notes.required}") String notes) {}
