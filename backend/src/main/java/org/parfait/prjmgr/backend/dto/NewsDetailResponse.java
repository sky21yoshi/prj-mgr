package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * ニュース詳細レスポンス DTO（コメント一覧を含む）。
 *
 * @param id ニュース ID
 * @param projectId 所属プロジェクト ID（システム全体のお知らせは {@code null}）
 * @param projectIdentifier 所属プロジェクト識別子（システム全体のお知らせは {@code null}）
 * @param projectName 所属プロジェクト名（システム全体のお知らせは {@code null}）
 * @param global システム全体のお知らせフラグ
 * @param title タイトル
 * @param summary 要約
 * @param content 本文（マークダウン形式）
 * @param pinned ピン留めフラグ
 * @param authorId 投稿者ユーザー ID
 * @param authorUsername 投稿者ユーザー名
 * @param authorDisplayName 投稿者表示名
 * @param commentCount コメント件数
 * @param createdAt 作成日時
 * @param updatedAt 更新日時
 * @param canEdit 実行ユーザーが編集可能か
 * @param canDelete 実行ユーザーが削除可能か
 * @param canComment 実行ユーザーがコメント投稿可能か
 * @param comments コメント一覧（作成日時昇順）
 */
public record NewsDetailResponse(
    Long id,
    Long projectId,
    String projectIdentifier,
    String projectName,
    boolean global,
    String title,
    String summary,
    String content,
    boolean pinned,
    Long authorId,
    String authorUsername,
    String authorDisplayName,
    long commentCount,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    boolean canEdit,
    boolean canDelete,
    boolean canComment,
    List<NewsCommentResponse> comments) {}
