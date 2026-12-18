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

/** GitHub Webhook から取り込んだコミット履歴エンティティ。 */
@Entity
@Table(
    name = "repository_commits",
    uniqueConstraints = @UniqueConstraint(columnNames = {"repository_id", "commit_sha"}))
public class RepositoryCommit {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "repository_id", nullable = false)
  private ProjectRepository repository;

  @Column(name = "commit_sha", nullable = false, length = 64)
  private String commitSha;

  @Column(name = "message", nullable = false, columnDefinition = "TEXT")
  private String message;

  @Column(name = "author_name", nullable = false, length = 255)
  private String authorName;

  @Column(name = "author_email", length = 255)
  private String authorEmail;

  @Column(name = "committed_at", nullable = false)
  private OffsetDateTime committedAt;

  @Column(name = "html_url", nullable = false, length = 500)
  private String htmlUrl;

  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  /** 登録時に取り込み日時を設定します。 */
  @PrePersist
  protected void onCreate() {
    this.createdAt = OffsetDateTime.now();
  }

  public Long getId() {
    return id;
  }

  public ProjectRepository getRepository() {
    return repository;
  }

  public void setRepository(ProjectRepository repository) {
    this.repository = repository;
  }

  public String getCommitSha() {
    return commitSha;
  }

  public void setCommitSha(String commitSha) {
    this.commitSha = commitSha;
  }

  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message;
  }

  public String getAuthorName() {
    return authorName;
  }

  public void setAuthorName(String authorName) {
    this.authorName = authorName;
  }

  public String getAuthorEmail() {
    return authorEmail;
  }

  public void setAuthorEmail(String authorEmail) {
    this.authorEmail = authorEmail;
  }

  public OffsetDateTime getCommittedAt() {
    return committedAt;
  }

  public void setCommittedAt(OffsetDateTime committedAt) {
    this.committedAt = committedAt;
  }

  public String getHtmlUrl() {
    return htmlUrl;
  }

  public void setHtmlUrl(String htmlUrl) {
    this.htmlUrl = htmlUrl;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }
}
