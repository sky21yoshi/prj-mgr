package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;

/**
 * ニュース一覧およびマイページ表示用の概要レスポンス DTO。
 *
 * @param id ニュース ID
 * @param projectId 所属プロジェクト ID（システム全体のお知らせは {@code null}）
 * @param projectIdentifier 所属プロジェクト識別子（システム全体のお知らせは {@code null}）
 * @param projectName 所属プロジェクト名（システム全体のお知らせは {@code null}）
 * @param global システム全体のお知らせフラグ
 * @param title タイトル
 * @param summary 要約
 * @param pinned ピン留めフラグ
 * @param authorId 投稿者ユーザー ID
 * @param authorUsername 投稿者ユーザー名
 * @param authorDisplayName 投稿者表示名
 * @param commentCount コメント件数
 * @param createdAt 作成日時
 * @param updatedAt 更新日時
 * @param canEdit 実行ユーザーが編集可能か
 * @param canDelete 実行ユーザーが削除可能か
 */
public record NewsSummaryResponse(
    Long id,
    Long projectId,
    String projectIdentifier,
    String projectName,
    boolean global,
    String title,
    String summary,
    boolean pinned,
    Long authorId,
    String authorUsername,
    String authorDisplayName,
    long commentCount,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    boolean canEdit,
    boolean canDelete) {}
