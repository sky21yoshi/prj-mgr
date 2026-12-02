package org.parfait.prjmgr.backend.repository;

import org.parfait.prjmgr.backend.entity.Issue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** {@link Issue} エンティティ用リポジトリ。 */
public interface IssueRepository
    extends JpaRepository<Issue, Long>, JpaSpecificationExecutor<Issue> {}
