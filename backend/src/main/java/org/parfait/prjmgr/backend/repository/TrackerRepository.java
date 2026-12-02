package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Tracker} エンティティ用リポジトリ。 */
public interface TrackerRepository extends JpaRepository<Tracker, Long> {

  List<Tracker> findAllByOrderByDisplayOrderAsc();
}
