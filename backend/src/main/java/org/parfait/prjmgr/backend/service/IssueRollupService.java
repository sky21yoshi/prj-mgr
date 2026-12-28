package org.parfait.prjmgr.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 子チケット群から親・祖先チケットのステータス・予定工数・進捗率を自動再計算するサービス。 */
@Service
public class IssueRollupService {

  private static final Logger log = LoggerFactory.getLogger(IssueRollupService.class);

  private static final String STATUS_NEW = IssueStatusNames.NEW;
  private static final String STATUS_IN_PROGRESS = IssueStatusNames.IN_PROGRESS;
  private static final String STATUS_COMPLETED = IssueStatusNames.COMPLETED;
  private static final String STATUS_REJECTED = IssueStatusNames.REJECTED;

  private static String autoRollupNote() {
    return MessageResolver.msg("issue.rollup.autoNote");
  }

  private final IssueRepository issueRepository;
  private final IssueStatusRepository issueStatusRepository;
  private final IssueJournalRepository issueJournalRepository;
  private final IssueActualDateService issueActualDateService;

  public IssueRollupService(
      IssueRepository issueRepository,
      IssueStatusRepository issueStatusRepository,
      IssueJournalRepository issueJournalRepository,
      IssueActualDateService issueActualDateService) {
    this.issueRepository = issueRepository;
    this.issueStatusRepository = issueStatusRepository;
    this.issueJournalRepository = issueJournalRepository;
    this.issueActualDateService = issueActualDateService;
  }

  /**
   * 指定されたチケットに 1 件以上の子チケットが存在するか判定します。
   *
   * @param issueId チケット ID
   * @return 子チケットが存在する場合は {@code true}
   */
  public boolean hasChildren(Long issueId) {
    return issueId != null && issueRepository.existsByParentId(issueId);
  }

  /**
   * 複数の起点親チケット ID それぞれについて、自身から最上位の祖先までボトムアップで自動再計算します。
   *
   * @param startParentIds 再計算起点となる親チケット ID の集合
   * @param operator 変更履歴に記録する操作ユーザー
   */
  public void recalculateAncestors(Collection<Long> startParentIds, User operator) {
    if (startParentIds == null || startParentIds.isEmpty()) {
      return;
    }
    Set<Long> uniqueIds = new HashSet<>(startParentIds);
    for (Long parentId : uniqueIds) {
      if (parentId != null) {
        recalculateAncestors(parentId, operator);
      }
    }
  }

  /**
   * 指定された親チケットから最上位の祖先チケットまで、子チケット群に基づきステータス・予定工数・進捗率をボトムアップで自動再計算します。
   *
   * <p>「却下」ステータスの子チケットはステータス判定・予定工数合計・進捗率計算のすべてから除外し、有効な子チケットが 0 件の場合は親の値を現状維持します。 循環参照が存在しても訪問済み
   * ID 集合により無限ループを防止します。
   *
   * @param startParentId 再計算起点となる親チケット ID
   * @param operator 変更履歴に記録する操作ユーザー
   */
  public void recalculateAncestors(Long startParentId, User operator) {
    if (startParentId == null) {
      return;
    }
    Set<Long> visited = new HashSet<>();
    Long currentId = startParentId;
    while (currentId != null && visited.add(currentId)) {
      Issue parent = issueRepository.findById(currentId).orElse(null);
      if (parent == null) {
        break;
      }
      List<Issue> children = issueRepository.findByParentId(currentId);
      List<Issue> activeChildren =
          children.stream().filter(c -> !STATUS_REJECTED.equals(c.getStatus().getName())).toList();

      if (!activeChildren.isEmpty()) {
        applyRollupToParent(parent, activeChildren, operator);
      }

      currentId = parent.getParent() != null ? parent.getParent().getId() : null;
    }
  }

  private void applyRollupToParent(Issue parent, List<Issue> activeChildren, User operator) {
    boolean anyHoursPresent = false;
    BigDecimal totalHours = BigDecimal.ZERO;
    BigDecimal weightedDoneSum = BigDecimal.ZERO;
    long simpleDoneSum = 0L;

    for (Issue child : activeChildren) {
      BigDecimal childHours = child.getEstimatedHours();
      if (childHours != null) {
        anyHoursPresent = true;
        totalHours = totalHours.add(childHours);
        weightedDoneSum =
            weightedDoneSum.add(childHours.multiply(BigDecimal.valueOf(child.getDoneRatio())));
      }
      simpleDoneSum += child.getDoneRatio();
    }

    BigDecimal newEstimatedHours =
        anyHoursPresent ? totalHours.setScale(2, RoundingMode.HALF_UP) : null;

    short newDoneRatio;
    if (totalHours.compareTo(BigDecimal.ZERO) > 0) {
      // ((子工数 × 子進捗率/100)の合計 / 親工数) × 100 = (子工数 × 子進捗率)の合計 / 親工数
      int rounded = weightedDoneSum.divide(totalHours, 0, RoundingMode.HALF_UP).intValue();
      newDoneRatio = (short) Math.max(0, Math.min(100, rounded));
    } else {
      // ゼロ除算を避け、有効な子チケットの進捗率の単純平均を算出する
      int rounded =
          BigDecimal.valueOf(simpleDoneSum)
              .divide(BigDecimal.valueOf(activeChildren.size()), 0, RoundingMode.HALF_UP)
              .intValue();
      newDoneRatio = (short) Math.max(0, Math.min(100, rounded));
    }

    boolean allNew =
        activeChildren.stream().allMatch(c -> STATUS_NEW.equals(c.getStatus().getName()));
    boolean allCompleted =
        activeChildren.stream().allMatch(c -> STATUS_COMPLETED.equals(c.getStatus().getName()));
    String targetStatusName =
        allNew ? STATUS_NEW : (allCompleted ? STATUS_COMPLETED : STATUS_IN_PROGRESS);
    IssueStatus newStatus =
        issueStatusRepository.findByName(targetStatusName).orElse(parent.getStatus());

    String oldStatusName = parent.getStatus().getName();
    Long oldStatusId = parent.getStatus().getId();
    BigDecimal oldEstimatedHours = parent.getEstimatedHours();
    short oldDoneRatio = parent.getDoneRatio();
    java.time.LocalDate oldActualStartDate = parent.getActualStartDate();
    java.time.LocalDate oldActualEndDate = parent.getActualEndDate();

    IssueActualDateService.ResolvedActualDates resolvedDates =
        issueActualDateService.resolveForStatusTransition(
            oldStatusName, newStatus.getName(), oldActualStartDate, oldActualEndDate, false);

    boolean statusChanged = !Objects.equals(oldStatusId, newStatus.getId());
    boolean hoursChanged = !sameBigDecimal(oldEstimatedHours, newEstimatedHours);
    boolean doneRatioChanged = oldDoneRatio != newDoneRatio;
    boolean actualStartChanged =
        !Objects.equals(oldActualStartDate, resolvedDates.actualStartDate());
    boolean actualEndChanged = !Objects.equals(oldActualEndDate, resolvedDates.actualEndDate());

    if (!statusChanged
        && !hoursChanged
        && !doneRatioChanged
        && !actualStartChanged
        && !actualEndChanged) {
      return;
    }

    parent.setStatus(newStatus);
    parent.setEstimatedHours(newEstimatedHours);
    parent.setDoneRatio(newDoneRatio);
    parent.setActualStartDate(resolvedDates.actualStartDate());
    parent.setActualEndDate(resolvedDates.actualEndDate());
    Issue savedParent = issueRepository.saveAndFlush(parent);

    List<Map<String, Object>> details = new ArrayList<>();
    if (statusChanged) {
      details.add(diffEntry("statusId", oldStatusId, savedParent.getStatus().getId()));
    }
    if (hoursChanged) {
      details.add(diffEntry("estimatedHours", oldEstimatedHours, savedParent.getEstimatedHours()));
    }
    if (doneRatioChanged) {
      details.add(diffEntry("doneRatio", oldDoneRatio, savedParent.getDoneRatio()));
    }
    if (actualStartChanged) {
      details.add(
          diffEntry(
              "actualStartDate",
              oldActualStartDate != null ? oldActualStartDate.toString() : "",
              savedParent.getActualStartDate() != null
                  ? savedParent.getActualStartDate().toString()
                  : ""));
    }
    if (actualEndChanged) {
      details.add(
          diffEntry(
              "actualEndDate",
              oldActualEndDate != null ? oldActualEndDate.toString() : "",
              savedParent.getActualEndDate() != null
                  ? savedParent.getActualEndDate().toString()
                  : ""));
    }

    if (operator != null && !details.isEmpty()) {
      IssueJournal journal = new IssueJournal();
      journal.setIssue(savedParent);
      journal.setUser(operator);
      journal.setNotes(autoRollupNote());
      journal.setDetails(details);
      issueJournalRepository.save(journal);
    }

    log.info(
        "親チケットへ子チケットの集計結果を自動反映しました: parentIssueId={}, status={}, estimatedHours={}, doneRatio={}",
        savedParent.getId(),
        savedParent.getStatus().getName(),
        savedParent.getEstimatedHours(),
        savedParent.getDoneRatio());
  }

  private boolean sameBigDecimal(BigDecimal a, BigDecimal b) {
    if (a == null && b == null) {
      return true;
    }
    if (a == null || b == null) {
      return false;
    }
    return a.compareTo(b) == 0;
  }

  private Map<String, Object> diffEntry(String field, Object oldValue, Object newValue) {
    Map<String, Object> entry = new LinkedHashMap<>();
    entry.put("field", field);
    entry.put("oldValue", oldValue);
    entry.put("newValue", newValue);
    return entry;
  }
}
