package org.parfait.prjmgr.backend.repository;

import org.parfait.prjmgr.backend.entity.TimeEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** {@link TimeEntry} エンティティ用リポジトリ。 */
public interface TimeEntryRepository
    extends JpaRepository<TimeEntry, Long>, JpaSpecificationExecutor<TimeEntry> {}
