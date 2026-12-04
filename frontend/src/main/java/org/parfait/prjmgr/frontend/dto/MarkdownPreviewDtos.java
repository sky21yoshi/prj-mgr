package org.parfait.prjmgr.frontend.dto;

/** マークダウンプレビュー機能で使用するリクエスト・レスポンス DTO 群。 */
public final class MarkdownPreviewDtos {

  private MarkdownPreviewDtos() {}

  /**
   * マークダウンプレビュー変換リクエスト。
   *
   * @param text プレビュー対象のマークダウン原文（null または空白許容）
   */
  public record MarkdownPreviewRequest(String text) {}

  /**
   * マークダウンプレビュー変換レスポンス。
   *
   * @param html サニタイズ済みの安全な HTML 文字列
   */
  public record MarkdownPreviewResponse(String html) {}
}
