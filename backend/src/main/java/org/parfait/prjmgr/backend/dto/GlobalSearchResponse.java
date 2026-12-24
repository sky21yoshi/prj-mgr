package org.parfait.prjmgr.backend.dto;

import java.util.List;
import java.util.Map;

/**
 * 横断検索レスポンス DTO。
 *
 * @param query 正規化済み検索文字列
 * @param terms 実際に AND 検索に使用したトークン一覧（最大 5 語）
 * @param executed 検索が実行されたか（空キーワード時は {@code false}）
 * @param projectId 絞り込み対象プロジェクト ID（任意）
 * @param titleOnly タイトルのみ検索フラグ
 * @param selectedTypes 選択された種別一覧
 * @param facetCounts 全 6 種別ごとの正確な一致総件数
 * @param totalCount 選択された種別の合計一致総件数
 * @param displayedTotalCount 一覧で閲覧可能な件数（最大 200）
 * @param truncated 合計一致件数が 200 を超えたか
 * @param page 現在のページ番号（0 始まり）
 * @param size ページサイズ
 * @param totalPages ページ総数
 * @param items 当該ページの結果項目一覧
 */
public record GlobalSearchResponse(
    String query,
    List<String> terms,
    boolean executed,
    Long projectId,
    boolean titleOnly,
    List<String> selectedTypes,
    Map<String, Long> facetCounts,
    long totalCount,
    long displayedTotalCount,
    boolean truncated,
    int page,
    int size,
    int totalPages,
    List<GlobalSearchItemResponse> items) {}
