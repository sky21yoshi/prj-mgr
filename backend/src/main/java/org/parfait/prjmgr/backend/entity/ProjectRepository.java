package org.parfait.prjmgr.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** プロジェクトに紐づく GitHub リポジトリ連携設定エンティティ。 */
@Entity
@Table(name = "project_repositories")
public class ProjectRepository {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "project_id", nullable = false, unique = true)
  private Project project;

  @Column(name = "owner", nullable = false, length = 100)
  private String owner;

  @Column(name = "repo_name", nullable = false, length = 100)
  private String repoName;

  @Column(name = "target_branch", nullable = false, length = 255)
  private String targetBranch = "main";

  @Column(name = "encrypted_access_token", columnDefinition = "TEXT")
  private String encryptedAccessToken;

  @Column(name = "encrypted_webhook_secret", nullable = false, columnDefinition = "TEXT")
  private String encryptedWebhookSecret;

  @Column(name = "webhook_token", nullable = false, unique = true, length = 64)
  private String webhookToken;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "created_by", nullable = false)
  private User createdBy;

  @Column(name = "last_webhook_at")
  private OffsetDateTime lastWebhookAt;

  @Column(name = "last_webhook_status", length = 64)
  private String lastWebhookStatus;

  @Column(name = "last_webhook_message", length = 500)
  private String lastWebhookMessage;

  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;

  /** 登録時に作成日時・更新日時を設定します。 */
  @PrePersist
  protected void onCreate() {
    OffsetDateTime now = OffsetDateTime.now();
    this.createdAt = now;
    this.updatedAt = now;
  }

  /** 更新時に更新日時を更新します。 */
  @PreUpdate
  protected void onUpdate() {
    this.updatedAt = OffsetDateTime.now();
  }

  public Long getId() {
    return id;
  }

  public Project getProject() {
    return project;
  }

  public void setProject(Project project) {
    this.project = project;
  }

  public String getOwner() {
    return owner;
  }

  public void setOwner(String owner) {
    this.owner = owner;
  }

  public String getRepoName() {
    return repoName;
  }

  public void setRepoName(String repoName) {
    this.repoName = repoName;
  }

  public String getTargetBranch() {
    return targetBranch;
  }

  public void setTargetBranch(String targetBranch) {
    this.targetBranch = targetBranch;
  }

  public String getEncryptedAccessToken() {
    return encryptedAccessToken;
  }

  public void setEncryptedAccessToken(String encryptedAccessToken) {
    this.encryptedAccessToken = encryptedAccessToken;
  }

  public String getEncryptedWebhookSecret() {
    return encryptedWebhookSecret;
  }

  public void setEncryptedWebhookSecret(String encryptedWebhookSecret) {
    this.encryptedWebhookSecret = encryptedWebhookSecret;
  }

  public String getWebhookToken() {
    return webhookToken;
  }

  public void setWebhookToken(String webhookToken) {
    this.webhookToken = webhookToken;
  }

  public User getCreatedBy() {
    return createdBy;
  }

  public void setCreatedBy(User createdBy) {
    this.createdBy = createdBy;
  }

  public OffsetDateTime getLastWebhookAt() {
    return lastWebhookAt;
  }

  public void setLastWebhookAt(OffsetDateTime lastWebhookAt) {
    this.lastWebhookAt = lastWebhookAt;
  }

  public String getLastWebhookStatus() {
    return lastWebhookStatus;
  }

  public void setLastWebhookStatus(String lastWebhookStatus) {
    this.lastWebhookStatus = lastWebhookStatus;
  }

  public String getLastWebhookMessage() {
    return lastWebhookMessage;
  }

  public void setLastWebhookMessage(String lastWebhookMessage) {
    this.lastWebhookMessage = lastWebhookMessage;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }
}
