package org.parfait.prjmgr.backend.controller;

import java.util.List;
import org.parfait.prjmgr.backend.dto.GlobalSearchResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.GlobalSearchService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 横断検索 REST API コントローラ。 */
@RestController
@RequestMapping("/api/search")
public class GlobalSearchController {

  private final GlobalSearchService globalSearchService;

  public GlobalSearchController(GlobalSearchService globalSearchService) {
    this.globalSearchService = globalSearchService;
  }

  /**
   * 6 種別（チケット・Wiki・チケットコメント・コミット・ニュース・ニュースコメント）を横断検索します。
   *
   * @param q 検索キーワード（最大 200 文字・空白区切り AND・最大 5 語）
   * @param types 検索対象種別（複数指定可）
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param titleOnly タイトルのみ検索フラグ
   * @param page ページ番号（0 始まり）
   * @param size ページサイズ（既定 20）
   * @param principal 認証済みユーザー情報
   * @return 横断検索レスポンス
   */
  @GetMapping
  public ResponseEntity<GlobalSearchResponse> search(
      @RequestParam(required = false) String q,
      @RequestParam(required = false) List<String> types,
      @RequestParam(required = false) Long projectId,
      @RequestParam(defaultValue = "false") boolean titleOnly,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        globalSearchService.search(q, types, projectId, titleOnly, page, size, principal.getId()));
  }
}
