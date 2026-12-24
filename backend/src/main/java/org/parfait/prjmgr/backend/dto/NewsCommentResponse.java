package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;

/**
 * ニュースコメントレスポンス DTO。
 *
 * @param id コメント ID
 * @param newsId 対象ニュース ID
 * @param userId 投稿者ユーザー ID
 * @param username 投稿者ユーザー名
 * @param userDisplayName 投稿者表示名
 * @param content コメント本文（マークダウン形式）
 * @param createdAt 作成日時
 * @param updatedAt 編集日時（未編集時は {@code null}）
 * @param edited 編集済みフラグ
 * @param canEdit 実行ユーザーが編集可能か
 * @param canDelete 実行ユーザーが削除可能か
 */
public record NewsCommentResponse(
    Long id,
    Long newsId,
    Long userId,
    String username,
    String userDisplayName,
    String content,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    boolean edited,
    boolean canEdit,
    boolean canDelete) {}
