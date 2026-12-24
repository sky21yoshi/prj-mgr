package org.parfait.prjmgr.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.OffsetDateTime;

/** プロジェクト Wiki ページの版履歴（リビジョン）エンティティ。 */
@Entity
@Table(
    name = "wiki_page_revisions",
    uniqueConstraints = @UniqueConstraint(columnNames = {"wiki_page_id", "version"}))
public class WikiPageRevision {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "wiki_page_id", nullable = false)
  private WikiPage wikiPage;

  @Column(nullable = false)
  private int version;

  @Column(nullable = false, length = 200)
  private String title;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String content = "";

  @Column(name = "change_comment", length = 255)
  private String changeComment;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "author_id", nullable = false)
  private User author;

  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  /** 登録時に記録日時を設定します。 */
  @PrePersist
  protected void onCreate() {
    this.createdAt = OffsetDateTime.now();
  }

  public Long getId() {
    return id;
  }

  public WikiPage getWikiPage() {
    return wikiPage;
  }

  public void setWikiPage(WikiPage wikiPage) {
    this.wikiPage = wikiPage;
  }

  public int getVersion() {
    return version;
  }

  public void setVersion(int version) {
    this.version = version;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public String getContent() {
    return content;
  }

  public void setContent(String content) {
    this.content = content != null ? content : "";
  }

  public String getChangeComment() {
    return changeComment;
  }

  public void setChangeComment(String changeComment) {
    this.changeComment = changeComment;
  }

  public User getAuthor() {
    return author;
  }

  public void setAuthor(User author) {
    this.author = author;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }
}
