package org.parfait.prjmgr.backend.controller;

import java.util.Set;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** ページネーションおよびソート指定の安全な正規化・検証を行うユーティリティ。 */
final class PageableUtils {

  private PageableUtils() {}

  /**
   * ページ番号・サイズ上限を適用し、ソート指定が許可リスト内であることを検証します。
   *
   * @param pageable リクエストの {@link Pageable}
   * @param defaultSize 未指定時の既定ページサイズ
   * @param maxSize 最大ページサイズ
   * @param allowedSortProperties 許可するソート対象プロパティ集合
   * @return 検証・上限適用済みの {@link Pageable}
   * @throws IllegalArgumentException 許可されていないソートプロパティが含まれている場合
   */
  static Pageable clampAndValidateSort(
      Pageable pageable, int defaultSize, int maxSize, Set<String> allowedSortProperties) {
    if (pageable == null || pageable.isUnpaged()) {
      return PageRequest.of(0, defaultSize);
    }
    for (Sort.Order order : pageable.getSort()) {
      if (!allowedSortProperties.contains(order.getProperty())) {
        throw new IllegalArgumentException(
            MessageResolver.defaultInstance()
                .get("error.request.invalidSort", order.getProperty()));
      }
    }
    int safePage = Math.max(0, pageable.getPageNumber());
    int safeSize = Math.min(Math.max(1, pageable.getPageSize()), maxSize);
    return PageRequest.of(safePage, safeSize, pageable.getSort());
  }
}
