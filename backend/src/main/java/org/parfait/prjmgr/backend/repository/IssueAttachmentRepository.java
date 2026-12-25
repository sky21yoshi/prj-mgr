package org.parfait.prjmgr.backend.repository;

import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.dto.IssueAttachmentResponse;
import org.parfait.prjmgr.backend.entity.IssueAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link IssueAttachment} エンティティ用リポジトリ。 */
public interface IssueAttachmentRepository extends JpaRepository<IssueAttachment, Long> {

  /**
   * 指定チケットに紐づく添付ファイルのメタデータ一覧をバイナリ列（{@code content}）を取得せずに返却します。
   *
   * @param issueId チケット ID
   * @return 添付ファイルメタデータ一覧（登録日時昇順・ID 昇順）
   */
  @Query(
      "SELECT new org.parfait.prjmgr.backend.dto.IssueAttachmentResponse("
          + "a.id, a.issue.id, a.fileName, a.contentType, a.fileSize, a.description,"
          + " u.id, u.displayName, a.createdAt)"
          + " FROM IssueAttachment a JOIN a.uploader u"
          + " WHERE a.issue.id = :issueId"
          + " ORDER BY a.createdAt ASC, a.id ASC")
  List<IssueAttachmentResponse> findMetadataByIssueId(@Param("issueId") Long issueId);

  /** 指定チケットに紐づく添付ファイル件数を返却します。 */
  long countByIssueId(Long issueId);

  /** 指定添付ファイル ID およびチケット ID に一致するレコードを取得します。 */
  Optional<IssueAttachment> findByIdAndIssueId(Long id, Long issueId);

  /** 指定チケット ID に紐づく添付ファイルを単一バルク DELETE で削除します（バイナリ列のヒープロード回避）。 */
  @Modifying(flushAutomatically = true)
  @Query("DELETE FROM IssueAttachment a WHERE a.issue.id = :issueId")
  void deleteByIssueId(@Param("issueId") Long issueId);
}
