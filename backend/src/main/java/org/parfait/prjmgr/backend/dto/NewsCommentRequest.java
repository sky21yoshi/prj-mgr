package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * ニュースコメント作成・更新リクエスト DTO。
 *
 * @param content コメント本文（必須・マークダウン形式）
 */
public record NewsCommentRequest(@NotBlank(message = "コメント本文は必須です") String content) {}
