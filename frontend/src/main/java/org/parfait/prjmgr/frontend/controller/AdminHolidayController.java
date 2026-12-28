package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HolidayDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HolidayRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** システム管理者向けの祝日・休日マスタ管理画面を担当するコントローラ。 */
@Controller
@RequestMapping("/admin/holidays")
public class AdminHolidayController {

  private static final List<String> FILTER_PARAMS = List.of("year");

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  public AdminHolidayController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * 祝日・休日管理画面を表示します。
   *
   * @param year 絞り込み対象年（任意）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return 祝日管理画面テンプレート名、または非管理者時のリダイレクト先
   */
  @GetMapping
  public String list(
      @RequestParam(required = false) Integer year,
      HttpServletRequest request,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
    if (currentUser == null || !currentUser.admin()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.error.required"));
      return "redirect:/";
    }
    if (SearchFilterSessionStore.isResetRequest(request)) {
      SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_ADMIN_HOLIDAYS);
      return "redirect:/admin/holidays";
    }
    boolean hasExplicitParams = SearchFilterSessionStore.hasAnyParam(request, FILTER_PARAMS);
    boolean restoredFromSession = false;
    if (!hasExplicitParams) {
      Map<String, List<String>> saved =
          SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ADMIN_HOLIDAYS);
      if (!saved.isEmpty()) {
        restoredFromSession = true;
        year = SearchFilterSessionStore.getInteger(saved, "year");
      }
    }

    List<HolidayDto> holidays = List.of();
    List<HolidayDto> allHolidays = List.of();
    try {
      // 祝日一覧を 1 回だけ取得し、年絞り込みはメモリ上で行って API 二重呼び出しを解消する
      allHolidays = apiClient.listHolidays(token, null);
      if (year != null) {
        int targetYear = year;
        holidays =
            allHolidays.stream()
                .filter(h -> h.holidayDate() != null && h.holidayDate().getYear() == targetYear)
                .toList();
      } else {
        holidays = allHolidays;
      }
      if (hasExplicitParams) {
        Map<String, List<String>> toSave = new LinkedHashMap<>();
        SearchFilterSessionStore.putSingle(toSave, "year", year);
        SearchFilterSessionStore.save(
            session, SearchFilterSessionStore.SCREEN_ADMIN_HOLIDAYS, toSave);
      }
    } catch (BackendApiException ex) {
      if (restoredFromSession) {
        SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_ADMIN_HOLIDAYS);
      }
      model.addAttribute("errorMessage", ex.getMessage());
    }
    int currentYear = Year.now().getValue();
    Set<Integer> availableYears = new TreeSet<>();
    availableYears.add(currentYear - 1);
    availableYears.add(currentYear);
    availableYears.add(currentYear + 1);
    availableYears.add(currentYear + 2);
    for (HolidayDto h : allHolidays) {
      if (h.holidayDate() != null) {
        availableYears.add(h.holidayDate().getYear());
      }
    }

    model.addAttribute("currentUser", currentUser);
    model.addAttribute("holidays", holidays);
    model.addAttribute("selectedYear", year);
    model.addAttribute("availableYears", availableYears);
    return "admin/holidays";
  }

  /**
   * 祝日・休日を新規登録します。
   *
   * @param holidayDate 日付
   * @param name 名称
   * @param holidayType 区分（NATIONAL / COMPANY / OTHER）
   * @param year リダイレクト先の年フィルタ維持用（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping
  public String create(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate holidayDate,
      @RequestParam(required = false) String name,
      @RequestParam(required = false, defaultValue = "NATIONAL") String holidayType,
      @RequestParam(required = false) Integer year,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
    if (currentUser == null || !currentUser.admin()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.error.required"));
      return "redirect:/";
    }
    if (holidayDate == null || name == null || name.isBlank()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.holiday.error.required"));
      return redirectPath(year);
    }
    try {
      HolidayDto created =
          apiClient.createHoliday(token, new HolidayRequest(holidayDate, name.trim(), holidayType));
      redirectAttributes.addFlashAttribute(
          "successMessage",
          MessageResolver.msg("admin.holiday.msg.created", created.holidayDate(), created.name()));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return redirectPath(year);
  }

  /**
   * 既存の祝日・休日を更新します。
   *
   * @param id 祝日 ID
   * @param holidayDate 日付
   * @param name 名称
   * @param holidayType 区分
   * @param year リダイレクト先の年フィルタ維持用（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}/update")
  public String update(
      @PathVariable Long id,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate holidayDate,
      @RequestParam(required = false) String name,
      @RequestParam(required = false, defaultValue = "NATIONAL") String holidayType,
      @RequestParam(required = false) Integer year,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
    if (currentUser == null || !currentUser.admin()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.error.required"));
      return "redirect:/";
    }
    if (holidayDate == null || name == null || name.isBlank()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.holiday.error.required"));
      return redirectPath(year);
    }
    try {
      HolidayDto updated =
          apiClient.updateHoliday(
              token, id, new HolidayRequest(holidayDate, name.trim(), holidayType));
      redirectAttributes.addFlashAttribute(
          "successMessage",
          MessageResolver.msg("admin.holiday.msg.updated", updated.holidayDate(), updated.name()));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return redirectPath(year);
  }

  /**
   * 指定 ID の祝日・休日を削除します。
   *
   * @param id 祝日 ID
   * @param year リダイレクト先の年フィルタ維持用（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}/delete")
  public String delete(
      @PathVariable Long id,
      @RequestParam(required = false) Integer year,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
    if (currentUser == null || !currentUser.admin()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.error.required"));
      return "redirect:/";
    }
    try {
      apiClient.deleteHoliday(token, id);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("admin.holiday.msg.deleted"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return redirectPath(year);
  }

  private String redirectPath(Integer year) {
    return year != null ? "redirect:/admin/holidays?year=" + year : "redirect:/admin/holidays";
  }
}
