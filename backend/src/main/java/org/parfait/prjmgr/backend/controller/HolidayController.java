package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.parfait.prjmgr.backend.dto.HolidayRequest;
import org.parfait.prjmgr.backend.dto.HolidayResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.HolidayService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 祝日・休日マスタ管理用 REST API コントローラ。 */
@RestController
@RequestMapping("/api/holidays")
public class HolidayController {

  private final HolidayService holidayService;

  public HolidayController(HolidayService holidayService) {
    this.holidayService = holidayService;
  }

  /**
   * 祝日・休日一覧を日付昇順で取得します（認証済み全ユーザー利用可）。
   *
   * @param year 絞り込み対象年（任意）
   * @param from 開始日（任意）
   * @param to 終了日（任意）
   * @return 祝日・休日一覧レスポンス
   */
  @GetMapping
  public ResponseEntity<List<HolidayResponse>> listHolidays(
      @RequestParam(required = false) Integer year,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(holidayService.listHolidays(year, from, to));
  }

  /**
   * 祝日・休日を新規登録します（システム管理者のみ）。
   *
   * @param request 登録リクエスト
   * @param principal 認証済みユーザー情報
   * @return 作成された祝日・休日レスポンス
   */
  @PostMapping
  public ResponseEntity<HolidayResponse> createHoliday(
      @Valid @RequestBody HolidayRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(holidayService.createHoliday(request, principal.getId()));
  }

  /**
   * 指定 ID の祝日・休日を更新します（システム管理者のみ）。
   *
   * @param id 祝日 ID
   * @param request 更新リクエスト
   * @param principal 認証済みユーザー情報
   * @return 更新後の祝日・休日レスポンス
   */
  @PutMapping("/{id}")
  public ResponseEntity<HolidayResponse> updateHoliday(
      @PathVariable Long id,
      @Valid @RequestBody HolidayRequest request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(holidayService.updateHoliday(id, request, principal.getId()));
  }

  /**
   * 指定 ID の祝日・休日を削除します（システム管理者のみ）。
   *
   * @param id 祝日 ID
   * @param principal 認証済みユーザー情報
   * @return 204 No Content
   */
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteHoliday(
      @PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
    holidayService.deleteHoliday(id, principal.getId());
    return ResponseEntity.noContent().build();
  }
}
