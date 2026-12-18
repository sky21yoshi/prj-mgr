package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;

/**
 * GitHub コミット履歴レスポンス DTO。
 *
 * @param id コミットレコード ID
 * @param commitSha コミットハッシュ全文
 * @param shortSha 短縮コミットハッシュ（先頭 7 文字）
 * @param message コミットメッセージ
 * @param authorName 作成者名
 * @param authorEmail 作成者メールアドレス
 * @param committedAt コミット日時
 * @param htmlUrl GitHub コミット詳細ページ URL
 * @param linkedIssues 紐付いたチケット概要一覧
 */
public record RepositoryCommitResponse(
    Long id,
    String commitSha,
    String shortSha,
    String message,
    String authorName,
    String authorEmail,
    OffsetDateTime committedAt,
    String htmlUrl,
    List<LinkedIssueSummary> linkedIssues) {

  /**
   * 紐付きチケットの簡易サマリー。
   *
   * @param id チケット ID
   * @param subject チケット題名
   */
  public record LinkedIssueSummary(Long id, String subject) {}

  /** {@link RepositoryCommit} と紐付きチケット一覧からレスポンス DTO を生成します。 */
  public static RepositoryCommitResponse from(
      RepositoryCommit commit, List<LinkedIssueSummary> linkedIssues) {
    String sha = commit.getCommitSha() != null ? commit.getCommitSha() : "";
    String shortSha = sha.length() > 7 ? sha.substring(0, 7) : sha;
    return new RepositoryCommitResponse(
        commit.getId(),
        sha,
        shortSha,
        commit.getMessage(),
        commit.getAuthorName(),
        commit.getAuthorEmail(),
        commit.getCommittedAt(),
        commit.getHtmlUrl(),
        linkedIssues != null ? linkedIssues : List.of());
  }
}
