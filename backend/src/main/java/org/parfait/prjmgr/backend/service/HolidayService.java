package org.parfait.prjmgr.backend.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.HolidayRequest;
import org.parfait.prjmgr.backend.dto.HolidayResponse;
import org.parfait.prjmgr.backend.entity.Holiday;
import org.parfait.prjmgr.backend.exception.ConflictException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.HolidayRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 祝日・休日マスタの検索および管理者向け CRUD を提供するサービス。 */
@Service
public class HolidayService {

  /** 許容する休日区分コード集合。 */
  private static final Set<String> ALLOWED_TYPES = Set.of("NATIONAL", "COMPANY", "OTHER");

  private final HolidayRepository holidayRepository;
  private final AuthorizationService authorizationService;

  public HolidayService(
      HolidayRepository holidayRepository, AuthorizationService authorizationService) {
    this.holidayRepository = holidayRepository;
    this.authorizationService = authorizationService;
  }

  /**
   * 条件に応じて祝日・休日一覧を日付昇順で取得します。
   *
   * @param year 絞り込み対象年（任意）
   * @param from 開始日（任意、year 未指定時）
   * @param to 終了日（任意、year 未指定時）
   * @return 祝日・休日レスポンス一覧
   */
  @Transactional(readOnly = true)
  public List<HolidayResponse> listHolidays(Integer year, LocalDate from, LocalDate to) {
    List<Holiday> holidays;
    if (year != null) {
      if (year < 1900 || year > 2100) {
        throw new IllegalArgumentException(MessageResolver.msg("holiday.error.yearRange"));
      }
      LocalDate start = LocalDate.of(year, 1, 1);
      LocalDate end = LocalDate.of(year, 12, 31);
      holidays = holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAscIdAsc(start, end);
    } else if (from != null && to != null) {
      if (from.isAfter(to)) {
        throw new IllegalArgumentException(MessageResolver.msg("holiday.error.dateOrder"));
      }
      holidays = holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAscIdAsc(from, to);
    } else {
      holidays = holidayRepository.findAllByOrderByHolidayDateAscIdAsc();
    }
    return holidays.stream().map(HolidayResponse::from).toList();
  }

  /**
   * 祝日・休日を新規登録します（システム管理者のみ）。
   *
   * @param request 登録リクエスト
   * @param operatorUserId 操作実行ユーザー ID
   * @return 登録済み祝日・休日レスポンス
   */
  @Transactional
  public HolidayResponse createHoliday(HolidayRequest request, Long operatorUserId) {
    authorizationService.requireSystemAdmin(operatorUserId);
    if (holidayRepository.existsByHolidayDate(request.holidayDate())) {
      throw new ConflictException(
          MessageResolver.msg("holiday.error.dateExists", request.holidayDate()));
    }
    Holiday holiday = new Holiday();
    holiday.setHolidayDate(request.holidayDate());
    holiday.setName(request.name().trim());
    holiday.setHolidayType(normalizeHolidayType(request.holidayType()));
    return HolidayResponse.from(holidayRepository.save(holiday));
  }

  /**
   * 既存の祝日・休日を更新します（システム管理者のみ）。
   *
   * @param id 更新対象の祝日 ID
   * @param request 更新リクエスト
   * @param operatorUserId 操作実行ユーザー ID
   * @return 更新後の祝日・休日レスポンス
   */
  @Transactional
  public HolidayResponse updateHoliday(Long id, HolidayRequest request, Long operatorUserId) {
    authorizationService.requireSystemAdmin(operatorUserId);
    Holiday holiday =
        holidayRepository
            .findById(id)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("holiday.error.notFound", id)));
    if (holidayRepository.existsByHolidayDateAndIdNot(request.holidayDate(), id)) {
      throw new ConflictException(
          MessageResolver.msg("holiday.error.dateExists", request.holidayDate()));
    }
    holiday.setHolidayDate(request.holidayDate());
    holiday.setName(request.name().trim());
    holiday.setHolidayType(normalizeHolidayType(request.holidayType()));
    return HolidayResponse.from(holidayRepository.save(holiday));
  }

  /**
   * 指定 ID の祝日・休日を削除します（システム管理者のみ）。
   *
   * @param id 削除対象の祝日 ID
   * @param operatorUserId 操作実行ユーザー ID
   */
  @Transactional
  public void deleteHoliday(Long id, Long operatorUserId) {
    authorizationService.requireSystemAdmin(operatorUserId);
    Holiday holiday =
        holidayRepository
            .findById(id)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("holiday.error.notFound", id)));
    holidayRepository.delete(holiday);
  }

  private String normalizeHolidayType(String rawType) {
    if (rawType == null || rawType.isBlank()) {
      return "NATIONAL";
    }
    String normalized = rawType.trim().toUpperCase();
    if (!ALLOWED_TYPES.contains(normalized)) {
      throw new IllegalArgumentException(MessageResolver.msg("holiday.error.invalidType"));
    }
    return normalized;
  }
}
