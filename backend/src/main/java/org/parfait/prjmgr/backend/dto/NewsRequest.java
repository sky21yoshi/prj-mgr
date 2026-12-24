package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * ニュース（お知らせ）作成・更新リクエスト DTO。
 *
 * @param projectId 対象プロジェクト ID（{@code null} の場合はシステム全体のお知らせ）
 * @param title タイトル（必須・最大 200 文字）
 * @param summary 要約（任意・最大 500 文字）
 * @param content 本文（マークダウン形式・任意）
 * @param pinned ピン留めフラグ（未指定時は {@code false}）
 */
public record NewsRequest(
    Long projectId,
    @NotBlank(message = "タイトルは必須です") @Size(max = 200, message = "タイトルは200文字以内で入力してください")
        String title,
    @Size(max = 500, message = "要約は500文字以内で入力してください") String summary,
    String content,
    Boolean pinned) {}
