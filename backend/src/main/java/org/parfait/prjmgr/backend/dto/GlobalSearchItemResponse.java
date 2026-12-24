package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;

/**
 * 横断検索結果の個別項目 DTO。
 *
 * @param type 種別コード（{@code ISSUE} / {@code WIKI} / {@code COMMENT} / {@code COMMIT} / {@code NEWS}
 *     / {@code NEWS_COMMENT}）
 * @param typeLabel 表示ラベル
 * @param id 対象レコード ID
 * @param parentId 親 ID（チケットコメント時はチケット ID、ニュースコメント時はニュース ID）
 * @param projectId プロジェクト ID（システム全体のお知らせ／コメント時は {@code null}）
 * @param projectName プロジェクト名（システム全体のお知らせ／コメント時は「システム全体」）
 * @param title 表示タイトル
 * @param snippet 一致箇所抜粋スニペット（プレーンテキスト）
 * @param authorName 作成／更新者名
 * @param occurredAt 基準日時
 */
public record GlobalSearchItemResponse(
    String type,
    String typeLabel,
    Long id,
    Long parentId,
    Long projectId,
    String projectName,
    String title,
    String snippet,
    String authorName,
    OffsetDateTime occurredAt) {}
