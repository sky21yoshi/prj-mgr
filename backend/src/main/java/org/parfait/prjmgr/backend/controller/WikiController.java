package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.parfait.prjmgr.backend.dto.WikiDiffResponse;
import org.parfait.prjmgr.backend.dto.WikiPageListItemResponse;
import org.parfait.prjmgr.backend.dto.WikiPageRequest;
import org.parfait.prjmgr.backend.dto.WikiPageResponse;
import org.parfait.prjmgr.backend.dto.WikiPermissionsResponse;
import org.parfait.prjmgr.backend.dto.WikiRevisionResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.WikiService;
import org.parfait.prjmgr.backend.service.WikiService.WikiExportData;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

/** プロジェクト Wiki ページ・版履歴・差分比較・復元・エクスポート API コントローラ。 */
@RestController
@RequestMapping("/api/projects/{projectId}/wiki")
public class WikiController {

  private static final MediaType MARKDOWN_UTF8 =
      new MediaType("text", "markdown", StandardCharsets.UTF_8);

  private final WikiService wikiService;

  public WikiController(WikiService wikiService) {
    this.wikiService = wikiService;
  }

  /**
   * 指定プロジェクトにおける実行ユーザーの Wiki 操作権限（作成・編集／削除可否）を取得します。
   *
   * @param projectId プロジェクト ID
   * @param principal 認証済みユーザー情報
   * @return Wiki 操作権限レスポンス
   */
  @GetMapping("/permissions")
  public ResponseEntity<WikiPermissionsResponse> getPermissions(
      @PathVariable Long projectId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(wikiService.getPermissions(projectId, principal.getId()));
  }

  /**
   * プロジェクト内の Wiki ページ一覧を階層ツリー順で取得します。
   *
   * @param projectId プロジェクト ID
   * @param q キーワード検索文字列（任意）
   * @param principal 認証済みユーザー情報
   * @return Wiki ページ一覧
   */
  @GetMapping
  public ResponseEntity<List<WikiPageListItemResponse>> listPages(
      @PathVariable Long projectId,
      @RequestParam(required = false) String q,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(wikiService.listPages(projectId, q, principal.getId()));
  }

  /**
   * 新しい Wiki ページを作成します。
   *
   * @param projectId プロジェクト ID
   * @param request 作成リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成された Wiki ページ詳細
   */
  @PostMapping
  public ResponseEntity<WikiPageResponse> createPage(
      @PathVariable Long projectId,
      @Valid @RequestBody WikiPageRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(wikiService.createPage(projectId, request, principal.getId()));
  }

  /**
   * Wiki ページ詳細を取得します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param principal 認証済みユーザー情報
   * @return Wiki ページ詳細
   */
  @GetMapping("/{pageId}")
  public ResponseEntity<WikiPageResponse> getPage(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(wikiService.getPage(projectId, pageId, principal.getId()));
  }

  /**
   * 既存の Wiki ページを更新します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param request 更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新後の Wiki ページ詳細
   */
  @PutMapping("/{pageId}")
  public ResponseEntity<WikiPageResponse> updatePage(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @Valid @RequestBody WikiPageRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(wikiService.updatePage(projectId, pageId, request, principal.getId()));
  }

  /**
   * Wiki ページを削除します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param principal 認証済みユーザー情報
   * @return 204 No Content
   */
  @DeleteMapping("/{pageId}")
  public ResponseEntity<Void> deletePage(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @AuthenticationPrincipal UserPrincipal principal) {
    wikiService.deletePage(projectId, pageId, principal.getId());
    return ResponseEntity.noContent().build();
  }

  /**
   * Wiki ページの版履歴一覧を版番号降順で取得します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param principal 認証済みユーザー情報
   * @return 版履歴一覧
   */
  @GetMapping("/{pageId}/revisions")
  public ResponseEntity<List<WikiRevisionResponse>> listRevisions(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(wikiService.listRevisions(projectId, pageId, principal.getId()));
  }

  /**
   * Wiki ページの特定過去版を取得します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param version 版番号
   * @param principal 認証済みユーザー情報
   * @return 版履歴詳細
   */
  @GetMapping("/{pageId}/revisions/{version}")
  public ResponseEntity<WikiRevisionResponse> getRevision(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @PathVariable int version,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        wikiService.getRevision(projectId, pageId, version, principal.getId()));
  }

  /**
   * Wiki ページの 2 版間で行単位差分を取得します。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param fromVersion 比較元版番号
   * @param toVersion 比較先版番号
   * @param principal 認証済みユーザー情報
   * @return 差分レスポンス
   */
  @GetMapping("/{pageId}/diff")
  public ResponseEntity<WikiDiffResponse> diffRevisions(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @RequestParam int fromVersion,
      @RequestParam int toVersion,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        wikiService.diffRevisions(projectId, pageId, fromVersion, toVersion, principal.getId()));
  }

  /**
   * Wiki ページを指定過去版の内容へ復元します（新しい版として記録）。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param version 復元元の版番号
   * @param principal 認証済みユーザー情報
   * @return 復元後の Wiki ページ詳細
   */
  @PostMapping("/{pageId}/revisions/{version}/restore")
  public ResponseEntity<WikiPageResponse> restoreRevision(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @PathVariable int version,
      @RequestParam(required = false) Integer expectedVersion,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        wikiService.restoreRevision(
            projectId, pageId, version, expectedVersion, principal.getId()));
  }

  /**
   * Wiki ページをマークダウンファイル（UTF-8）としてダウンロードします。
   *
   * @param projectId プロジェクト ID
   * @param pageId Wiki ページ ID
   * @param principal 認証済みユーザー情報
   * @return マークダウンバイト列レスポンス
   */
  @GetMapping("/{pageId}/export")
  public ResponseEntity<byte[]> exportPage(
      @PathVariable Long projectId,
      @PathVariable Long pageId,
      @AuthenticationPrincipal UserPrincipal principal) {
    WikiExportData data = wikiService.exportPage(projectId, pageId, principal.getId());
    ContentDisposition disposition =
        ContentDisposition.attachment().filename(data.fileName(), StandardCharsets.UTF_8).build();
    return ResponseEntity.ok()
        .contentType(MARKDOWN_UTF8)
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .body(data.bytes());
  }
}
