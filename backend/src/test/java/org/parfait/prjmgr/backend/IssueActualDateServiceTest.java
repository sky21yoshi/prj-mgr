package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.service.IssueActualDateService;
import org.parfait.prjmgr.backend.service.IssueActualDateService.ResolvedActualDates;

/** {@link IssueActualDateService} の単体テスト。 */
class IssueActualDateServiceTest {

  // 2026-12-17T15:30:00+09:00 (JST) -> 2026-12-17
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);
  private IssueActualDateService service;

  @BeforeEach
  void setUp() {
    Clock fixedClock = Clock.fixed(Instant.parse("2026-12-17T06:30:00Z"), ZoneId.of("UTC"));
    service = new IssueActualDateService(fixedClock);
  }

  @Test
  void todayUsesJstEvenWhenClockZoneIsUtc() {
    // UTC 2026-12-17T16:00:00Z は JST 2026-12-18T01:00:00+09:00
    Clock lateUtcClock = Clock.fixed(Instant.parse("2026-12-17T16:00:00Z"), ZoneId.of("UTC"));
    IssueActualDateService jstService = new IssueActualDateService(lateUtcClock);
    assertThat(jstService.today()).isEqualTo(LocalDate.of(2026, 12, 18));
  }

  @Test
  void newStatusDoesNotAutoFillDates() {
    ResolvedActualDates resolved =
        service.resolveForStatusTransition(null, "新規", null, null, false);
    assertThat(resolved.actualStartDate()).isNull();
    assertThat(resolved.actualEndDate()).isNull();
  }

  @Test
  void rejectedStatusDoesNotAutoFillStartDate() {
    ResolvedActualDates resolved =
        service.resolveForStatusTransition("新規", "却下", null, null, false);
    assertThat(resolved.actualStartDate()).isNull();
    assertThat(resolved.actualEndDate()).isNull();
  }

  @Test
  void nonNewNonRejectedAutoFillsStartDateWhenEmpty() {
    ResolvedActualDates inProgress =
        service.resolveForStatusTransition("新規", "進行中", null, null, false);
    assertThat(inProgress.actualStartDate()).isEqualTo(TODAY);
    assertThat(inProgress.actualEndDate()).isNull();

    ResolvedActualDates inReview =
        service.resolveForStatusTransition("新規", "レビュー中", null, null, false);
    assertThat(inReview.actualStartDate()).isEqualTo(TODAY);
    assertThat(inReview.actualEndDate()).isNull();
  }

  @Test
  void directTransitionFromNewToCompletedAutoFillsBothDates() {
    ResolvedActualDates resolved =
        service.resolveForStatusTransition("新規", "完了", null, null, false);
    assertThat(resolved.actualStartDate()).isEqualTo(TODAY);
    assertThat(resolved.actualEndDate()).isEqualTo(TODAY);
  }

  @Test
  void existingActualStartDateIsPreservedAcrossTransitionsAndReopen() {
    LocalDate pastStart = LocalDate.of(2026, 12, 10);
    ResolvedActualDates toCompleted =
        service.resolveForStatusTransition("進行中", "完了", pastStart, null, false);
    assertThat(toCompleted.actualStartDate()).isEqualTo(pastStart);
    assertThat(toCompleted.actualEndDate()).isEqualTo(TODAY);

    // 差し戻し（新規・進行中）でも自動クリアしない
    ResolvedActualDates backToNew =
        service.resolveForStatusTransition("完了", "新規", pastStart, TODAY, false);
    assertThat(backToNew.actualStartDate()).isEqualTo(pastStart);
    assertThat(backToNew.actualEndDate()).isEqualTo(TODAY);

    // ステータス変更を伴わない更新では、開始日の未設定クリアを許可する（自動補完しない）
    ResolvedActualDates clearedWithoutStatusChange =
        service.resolveForStatusTransition("進行中", "進行中", null, null, false);
    assertThat(clearedWithoutStatusChange.actualStartDate()).isNull();
    assertThat(clearedWithoutStatusChange.actualEndDate()).isNull();
  }

  @Test
  void reCompletionOverwritesActualEndDateWithTodayUnlessExplicitlyProvided() {
    LocalDate pastStart = LocalDate.of(2026, 12, 10);
    LocalDate previousEnd = LocalDate.of(2026, 12, 12);

    // 再完了（手動指定なし）は当日で上書き
    ResolvedActualDates reCompleted =
        service.resolveForStatusTransition("進行中", "完了", pastStart, previousEnd, false);
    assertThat(reCompleted.actualStartDate()).isEqualTo(pastStart);
    assertThat(reCompleted.actualEndDate()).isEqualTo(TODAY);

    // 再完了（手動で別日付を指定）は指定値を優先
    LocalDate manualEnd = LocalDate.of(2026, 12, 15);
    ResolvedActualDates manual =
        service.resolveForStatusTransition("進行中", "完了", pastStart, manualEnd, true);
    assertThat(manual.actualEndDate()).isEqualTo(manualEnd);

    // 既に完了のまま他項目のみ編集した場合は既存値を維持
    ResolvedActualDates stayCompleted =
        service.resolveForStatusTransition("完了", "完了", pastStart, previousEnd, false);
    assertThat(stayCompleted.actualEndDate()).isEqualTo(previousEnd);
  }

  @Test
  void futureActualDatesAreTreatedAsEmptyAndSubjectToAutoFill() {
    LocalDate futureStart = LocalDate.of(2026, 12, 25);
    LocalDate futureEnd = LocalDate.of(2026, 12, 30);

    // 新規ステータスでは未来日が未入力扱いとなり null に正規化される
    ResolvedActualDates newWithFuture =
        service.resolveForStatusTransition(null, "新規", futureStart, futureEnd, true);
    assertThat(newWithFuture.actualStartDate()).isNull();
    assertThat(newWithFuture.actualEndDate()).isNull();

    // 進行中では未来の開始日が未入力扱いとなり当日が自動入力される
    ResolvedActualDates inProgressWithFuture =
        service.resolveForStatusTransition("新規", "進行中", futureStart, null, false);
    assertThat(inProgressWithFuture.actualStartDate()).isEqualTo(TODAY);
    assertThat(inProgressWithFuture.actualEndDate()).isNull();

    // 完了遷移では未来の開始日・完了日ともに未入力扱いとなり当日が自動入力される
    ResolvedActualDates completedWithFuture =
        service.resolveForStatusTransition("進行中", "完了", futureStart, futureEnd, true);
    assertThat(completedWithFuture.actualStartDate()).isEqualTo(TODAY);
    assertThat(completedWithFuture.actualEndDate()).isEqualTo(TODAY);
  }

  @Test
  void validateDateRangesRejectsReversedPlannedOrActualDatesOnly() {
    // 予定逆転はエラー
    assertThatThrownBy(
            () ->
                service.validateDateRanges(
                    LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 10), null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("開始予定日");

    // 実績逆転はエラー
    assertThatThrownBy(
            () ->
                service.validateDateRanges(
                    null, null, LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 10)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("開始日");

    // 予定と実績の交差（予定より早い着手・期日後の完了）は正常
    service.validateDateRanges(
        LocalDate.of(2026, 12, 10),
        LocalDate.of(2026, 12, 12),
        LocalDate.of(2026, 12, 5),
        LocalDate.of(2026, 12, 16));
  }
}
