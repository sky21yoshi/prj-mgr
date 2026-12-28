package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.parfait.prjmgr.frontend.dto.MarkdownPreviewDtos.MarkdownPreviewRequest;
import org.parfait.prjmgr.frontend.dto.MarkdownPreviewDtos.MarkdownPreviewResponse;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** マークダウン入力欄のプレビュー変換を提供するフロントエンド内部エンドポイント。 */
@RestController
@RequestMapping("/markdown")
public class MarkdownPreviewController {

  private final MarkdownRenderer markdownRenderer;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param markdownRenderer マークダウン変換・サニタイズサービス
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public MarkdownPreviewController(
      MarkdownRenderer markdownRenderer, SessionAuthHelper sessionAuthHelper) {
    this.markdownRenderer = markdownRenderer;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * ログイン済みユーザーからのマークダウン原文を安全な HTML へ変換して返却します。
   *
   * @param request プレビュー変換リクエスト
   * @param session HTTP セッション
   * @return 変換済み HTML レスポンス（未認証時は 401）
   */
  @PostMapping("/preview")
  public ResponseEntity<?> preview(
      @RequestBody(required = false) MarkdownPreviewRequest request, HttpSession session) {
    if (sessionAuthHelper.getTokenOrNull(session) == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("error", MessageResolver.msg("auth.msg.sessionExpired")));
    }
    String text = request != null ? request.text() : null;
    String html = markdownRenderer.render(text);
    return ResponseEntity.ok(new MarkdownPreviewResponse(html));
  }
}
