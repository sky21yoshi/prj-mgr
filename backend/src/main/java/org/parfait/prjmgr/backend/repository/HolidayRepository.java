package org.parfait.prjmgr.backend.repository;

import java.time.LocalDate;
import java.util.List;
import org.parfait.prjmgr.backend.entity.Holiday;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Holiday} エンティティ用リポジトリ。 */
public interface HolidayRepository extends JpaRepository<Holiday, Long> {

  /** すべての祝日・休日を日付昇順・ID 昇順で取得します。 */
  List<Holiday> findAllByOrderByHolidayDateAscIdAsc();

  /** 指定日付範囲の祝日・休日を日付昇順・ID 昇順で取得します。 */
  List<Holiday> findByHolidayDateBetweenOrderByHolidayDateAscIdAsc(LocalDate from, LocalDate to);

  /** 指定日付の祝日・休日が存在するか判定します。 */
  boolean existsByHolidayDate(LocalDate holidayDate);

  /** 指定 ID 以外のレコードに同一日付の祝日・休日が存在するか判定します。 */
  boolean existsByHolidayDateAndIdNot(LocalDate holidayDate, Long id);
}
