package org.parfait.prjmgr.backend.repository;

import java.util.Optional;
import org.parfait.prjmgr.backend.entity.ProjectRepository;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link ProjectRepository} エンティティのリポジトリ。 */
public interface ProjectRepositoryRepository extends JpaRepository<ProjectRepository, Long> {

  /** プロジェクト ID から連携リポジトリ設定を検索します。 */
  Optional<ProjectRepository> findByProjectId(Long projectId);

  /** Webhook トークンから連携リポジトリ設定を検索します。 */
  Optional<ProjectRepository> findByWebhookToken(String webhookToken);

  /** 指定プロジェクトの連携リポジトリ設定を削除します。 */
  void deleteByProjectId(Long projectId);
}
