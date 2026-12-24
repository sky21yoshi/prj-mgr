package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import org.parfait.prjmgr.backend.dto.NewsCommentRequest;
import org.parfait.prjmgr.backend.dto.NewsCommentResponse;
import org.parfait.prjmgr.backend.dto.NewsDetailResponse;
import org.parfait.prjmgr.backend.dto.NewsPermissionResponse;
import org.parfait.prjmgr.backend.dto.NewsRequest;
import org.parfait.prjmgr.backend.dto.NewsSummaryResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.NewsService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** ニュース（お知らせ）およびニュースコメント REST API コントローラ。 */
@RestController
@RequestMapping("/api/news")
public class NewsController {

  private final NewsService newsService;

  public NewsController(NewsService newsService) {
    this.newsService = newsService;
  }

  /**
   * 閲覧可能なニュース一覧（横断・スコープ別・プロジェクト別・マイページ共用）を取得します。
   *
   * @param scope スコープ（{@code ALL} / {@code GLOBAL} / {@code PROJECT}）
   * @param projectId プロジェクト ID（任意）
   * @param q キーワード（任意）
   * @param page ページ番号（0 始まり）
   * @param size ページサイズ（既定 20）
   * @param principal 認証済みユーザー情報
   * @return ニュース概要ページ
   */
  @GetMapping
  public ResponseEntity<Page<NewsSummaryResponse>> listNews(
      @RequestParam(required = false) String scope,
      @RequestParam(required = false) Long projectId,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        newsService.listNews(scope, projectId, q, page, size, principal.getId()));
  }

  /**
   * 実行ユーザーのニュース作成権限を取得します。
   *
   * @param projectId 特定プロジェクト ID（任意）
   * @param principal 認証済みユーザー情報
   * @return ニュース作成権限レスポンス
   */
  @GetMapping("/permissions")
  public ResponseEntity<NewsPermissionResponse> getPermissions(
      @RequestParam(required = false) Long projectId,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(newsService.getPermissions(projectId, principal.getId()));
  }

  /**
   * ニュース詳細（コメント一覧含む）を取得します。
   *
   * @param id ニュース ID
   * @param principal 認証済みユーザー情報
   * @return ニュース詳細レスポンス
   */
  @GetMapping("/{id}")
  public ResponseEntity<NewsDetailResponse> getNews(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(newsService.getNews(id, principal.getId()));
  }

  /**
   * 新しいニュースを作成します。
   *
   * @param request 作成リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成されたニュース詳細
   */
  @PostMapping
  public ResponseEntity<NewsDetailResponse> createNews(
      @Valid @RequestBody NewsRequest request, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(newsService.createNews(request, principal.getId()));
  }

  /**
   * 既存ニュースを更新します。
   *
   * @param id ニュース ID
   * @param request 更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新後のニュース詳細
   */
  @PutMapping("/{id}")
  public ResponseEntity<NewsDetailResponse> updateNews(
      @PathVariable Long id,
      @Valid @RequestBody NewsRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(newsService.updateNews(id, request, principal.getId()));
  }

  /**
   * ニュースおよび紐づくコメントを削除します。
   *
   * @param id ニュース ID
   * @param principal 認証済みユーザー情報
   * @return 204 No Content
   */
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteNews(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    newsService.deleteNews(id, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * ニュースへ新しいコメントを投稿します。
   *
   * @param id ニュース ID
   * @param request コメント作成リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成されたコメント
   */
  @PostMapping("/{id}/comments")
  public ResponseEntity<NewsCommentResponse> addComment(
      @PathVariable Long id,
      @Valid @RequestBody NewsCommentRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(newsService.addComment(id, request, principal.getId()));
  }

  /**
   * ニュースコメントを編集します。
   *
   * @param id ニュース ID
   * @param commentId コメント ID
   * @param request コメント更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新後のコメント
   */
  @PutMapping("/{id}/comments/{commentId}")
  public ResponseEntity<NewsCommentResponse> updateComment(
      @PathVariable Long id,
      @PathVariable Long commentId,
      @Valid @RequestBody NewsCommentRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(newsService.updateComment(id, commentId, request, principal.getId()));
  }

  /**
   * ニュースコメントを削除します。
   *
   * @param id ニュース ID
   * @param commentId コメント ID
   * @param principal 認証済みユーザー情報
   * @return 204 No Content
   */
  @DeleteMapping("/{id}/comments/{commentId}")
  public ResponseEntity<Void> deleteComment(
      @PathVariable Long id,
      @PathVariable Long commentId,
      @AuthenticationPrincipal UserPrincipal principal) {
    newsService.deleteComment(id, commentId, principal.getId());
    return ResponseEntity.noContent().build();
  }
}
