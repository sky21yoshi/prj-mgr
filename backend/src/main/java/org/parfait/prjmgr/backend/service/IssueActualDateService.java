package org.parfait.prjmgr.backend.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * チケットの実績日付（開始日・完了日）のステータス連動自動入力、未来日正規化、および日付前後検証を集約するサービス。
 *
 * <p>単体作成・単体更新・一括編集・CSV インポート・親チケット自動反映の全経路で同一のビジネスルールを適用します。
 */
@Service
public class IssueActualDateService {

  /** 当日日付算出の基準タイムゾーン（日本標準時）。 */
  public static final ZoneId ZONE_JST = ZoneId.of("Asia/Tokyo");

  private static final String STATUS_NEW = "新規";
  private static final String STATUS_COMPLETED = "完了";
  private static final String STATUS_REJECTED = "却下";

  private final Clock clock;

  /** デフォルトコンストラクタ（システムクロックの JST 基準を使用）。 */
  @Autowired
  public IssueActualDateService() {
    this(Clock.system(ZONE_JST));
  }

  /**
   * テスト用に任意クロックを注入できるコンストラクタ。
   *
   * @param clock 基準クロック
   */
  public IssueActualDateService(Clock clock) {
    this.clock = clock;
  }

  /**
   * 自動入力解決後の実績開始日・完了日を保持するレコード。
   *
   * @param actualStartDate 解決後の開始日（実績）
   * @param actualEndDate 解決後の完了日（実績）
   */
  public record ResolvedActualDates(LocalDate actualStartDate, LocalDate actualEndDate) {}

  /**
   * JST 基準の当日日付を返します。
   *
   * @return 当日日付（Asia/Tokyo）
   */
  public LocalDate today() {
    return LocalDate.now(clock.withZone(ZONE_JST));
  }

  /**
   * 実績日付に未来日（JST 当日より後の日付）が指定・保持されている場合、入力ミスとして未入力（{@code null}）へ正規化します。
   *
   * @param date 対象の実績日付
   * @return 当日以前であればそのまま、未来日であれば {@code null}
   */
  public LocalDate normalizeFutureDate(LocalDate date) {
    if (date != null && date.isAfter(today())) {
      return null;
    }
    return date;
  }

  /**
   * ステータス遷移およびユーザー入力に基づき、実績の開始日・完了日を解決します。
   *
   * <ul>
   *   <li>未来日（JST 当日より後）は入力ミスとして未入力（{@code null}）と同等に扱います。
   *   <li>ステータスが「新規」「却下」以外かつ開始日が未設定の場合は、開始日に当日を自動入力します。
   *   <li>ステータスが「完了」へ遷移した場合（新規作成時に「完了」の場合を含む）、手動で有効な完了日が明示指定されていない限り完了日に当日を自動入力／上書きします。
   *   <li>「完了」から他ステータスへの差し戻しや「新規」への差し戻しでは既存値を自動クリアしません。
   * </ul>
   *
   * @param oldStatusName 変更前のステータス名（新規作成時は {@code null}）
   * @param newStatusName 変更後のステータス名
   * @param candidateActualStartDate ユーザー入力・既存値反映後の開始日候補
   * @param candidateActualEndDate ユーザー入力・既存値反映後の完了日候補
   * @param explicitlyProvidedActualEndDate 今回利用者が完了日を明示的に指定した場合は {@code true}
   * @return 解決後の開始日・完了日
   */
  public ResolvedActualDates resolveForStatusTransition(
      String oldStatusName,
      String newStatusName,
      LocalDate candidateActualStartDate,
      LocalDate candidateActualEndDate,
      boolean explicitlyProvidedActualEndDate) {
    LocalDate today = today();
    LocalDate start = normalizeFutureDate(candidateActualStartDate);
    LocalDate end = normalizeFutureDate(candidateActualEndDate);

    boolean statusChangedOrCreate =
        oldStatusName == null || !Objects.equals(oldStatusName, newStatusName);
    boolean autoFillStart =
        statusChangedOrCreate
            && newStatusName != null
            && !STATUS_NEW.equals(newStatusName)
            && !STATUS_REJECTED.equals(newStatusName);
    if (autoFillStart && start == null) {
      start = today;
    }

    boolean transitionedToCompleted =
        STATUS_COMPLETED.equals(newStatusName) && !STATUS_COMPLETED.equals(oldStatusName);
    if (transitionedToCompleted && !(explicitlyProvidedActualEndDate && end != null)) {
      end = today;
    }

    return new ResolvedActualDates(start, end);
  }

  /**
   * 予定日付（開始予定日 ≦ 期日）および実績日付（開始日 ≦ 完了日）の前後関係を検証します。
   *
   * @param startDate 開始予定日
   * @param dueDate 期日
   * @param actualStartDate 開始日（実績）
   * @param actualEndDate 完了日（実績）
   * @throws IllegalArgumentException 前後関係が逆転している場合
   */
  public void validateDateRanges(
      LocalDate startDate, LocalDate dueDate, LocalDate actualStartDate, LocalDate actualEndDate) {
    if (startDate != null && dueDate != null && startDate.isAfter(dueDate)) {
      throw new IllegalArgumentException(MessageResolver.msg("issue.error.startAfterDue"));
    }
    if (actualStartDate != null
        && actualEndDate != null
        && actualStartDate.isAfter(actualEndDate)) {
      throw new IllegalArgumentException(MessageResolver.msg("issue.error.actualStartAfterEnd"));
    }
  }

  /**
   * 一括編集・CSV インポート向けに、予定日付・実績日付の前後関係エラーをリストへ収集します。
   *
   * @param startDate 開始予定日
   * @param dueDate 期日
   * @param actualStartDate 開始日（実績）
   * @param actualEndDate 完了日（実績）
   * @param prefix エラーメッセージ先頭の識別子（例: {@code "チケット #10"} や {@code "行2"}）
   * @param errors エラー収集先リスト
   */
  public void collectDateRangeErrors(
      LocalDate startDate,
      LocalDate dueDate,
      LocalDate actualStartDate,
      LocalDate actualEndDate,
      String prefix,
      List<String> errors) {
    if (startDate != null && dueDate != null && startDate.isAfter(dueDate)) {
      errors.add(MessageResolver.msg("issue.error.startAfterDueRange", prefix, startDate, dueDate));
    }
    if (actualStartDate != null
        && actualEndDate != null
        && actualStartDate.isAfter(actualEndDate)) {
      errors.add(
          MessageResolver.msg(
              "issue.error.actualStartAfterEndRange", prefix, actualStartDate, actualEndDate));
    }
  }
}
