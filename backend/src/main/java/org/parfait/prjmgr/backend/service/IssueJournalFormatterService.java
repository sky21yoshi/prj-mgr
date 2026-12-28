package org.parfait.prjmgr.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.IssueJournalResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserGroupRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * チケット更新履歴（{@link IssueJournal}）の変更差分を日本語項目名と人間可読な値へ整形するサービス。
 *
 * <p>履歴一覧全体から参照 ID を事前収集して一括ロードすることで N+1 クエリを回避し、非公開プロジェクトに属する親チケットの題名は閲覧権限を持つユーザーにのみ表示します。
 */
@Service
public class IssueJournalFormatterService {

  private static String unsetLabel() {
    return MessageResolver.msg("journal.label.unset");
  }

  private static String groupSuffix() {
    return MessageResolver.msg("journal.label.groupSuffix");
  }

  private static String descriptionUpdatedMessage() {
    return MessageResolver.msg("journal.label.descriptionUpdated");
  }

  private final TrackerRepository trackerRepository;
  private final IssueStatusRepository issueStatusRepository;
  private final PriorityRepository priorityRepository;
  private final UserRepository userRepository;
  private final UserGroupRepository userGroupRepository;
  private final VersionRepository versionRepository;
  private final IssueRepository issueRepository;
  private final AuthorizationService authorizationService;

  public IssueJournalFormatterService(
      TrackerRepository trackerRepository,
      IssueStatusRepository issueStatusRepository,
      PriorityRepository priorityRepository,
      UserRepository userRepository,
      UserGroupRepository userGroupRepository,
      VersionRepository versionRepository,
      IssueRepository issueRepository,
      AuthorizationService authorizationService) {
    this.trackerRepository = trackerRepository;
    this.issueStatusRepository = issueStatusRepository;
    this.priorityRepository = priorityRepository;
    this.userRepository = userRepository;
    this.userGroupRepository = userGroupRepository;
    this.versionRepository = versionRepository;
    this.issueRepository = issueRepository;
    this.authorizationService = authorizationService;
  }

  /**
   * 履歴エンティティ一覧を日本語整形済み {@code displayDetails} 付きレスポンス一覧へ変換します。
   *
   * @param journals 履歴エンティティ一覧
   * @param viewerUserId 閲覧実行ユーザーの ID
   * @return 日本語表示行を含む履歴レスポンス一覧
   */
  @Transactional(readOnly = true)
  public List<IssueJournalResponse> formatJournals(List<IssueJournal> journals, Long viewerUserId) {
    return formatJournals(journals, viewerUserId, false);
  }

  /**
   * 履歴エンティティ一覧を日本語整形済み {@code displayDetails} および {@code editable} フラグ付きレスポンス一覧へ変換します。
   *
   * @param journals 履歴エンティティ一覧
   * @param viewerUserId 閲覧実行ユーザーの ID
   * @param canManageProject 閲覧ユーザーが対象プロジェクトの管理者権限（またはシステム管理者権限）を持つか
   * @return 日本語表示行・編集可否フラグを含む履歴レスポンス一覧
   */
  @Transactional(readOnly = true)
  public List<IssueJournalResponse> formatJournals(
      List<IssueJournal> journals, Long viewerUserId, boolean canManageProject) {
    if (journals == null || journals.isEmpty()) {
      return List.of();
    }
    LookupContext ctx = buildLookupContext(journals, viewerUserId);
    List<IssueJournalResponse> responses = new ArrayList<>(journals.size());
    for (IssueJournal journal : journals) {
      List<String> displayDetails = formatJournalDetails(journal.getDetails(), ctx);
      boolean hasNotes = journal.getNotes() != null && !journal.getNotes().isBlank();
      boolean editable =
          hasNotes
              && viewerUserId != null
              && (canManageProject || journal.getUser().getId().equals(viewerUserId));
      responses.add(IssueJournalResponse.from(journal, displayDetails, editable));
    }
    return responses;
  }

  /**
   * 単一の履歴エンティティを日本語整形済み {@code displayDetails} および {@code editable} フラグ付きレスポンスへ変換します。
   *
   * @param journal 履歴エンティティ
   * @param viewerUserId 閲覧実行ユーザーの ID
   * @param canManageProject 閲覧ユーザーが対象プロジェクトの管理者権限（またはシステム管理者権限）を持つか
   * @return 日本語表示行・編集可否フラグを含む履歴レスポンス
   */
  @Transactional(readOnly = true)
  public IssueJournalResponse formatJournal(
      IssueJournal journal, Long viewerUserId, boolean canManageProject) {
    return formatJournals(List.of(journal), viewerUserId, canManageProject).get(0);
  }

  private LookupContext buildLookupContext(List<IssueJournal> journals, Long viewerUserId) {
    Set<Long> trackerIds = new HashSet<>();
    Set<Long> statusIds = new HashSet<>();
    Set<Long> priorityIds = new HashSet<>();
    Set<Long> userIds = new HashSet<>();
    Set<Long> groupIds = new HashSet<>();
    Set<Long> versionIds = new HashSet<>();
    Set<Long> parentIds = new HashSet<>();

    for (IssueJournal journal : journals) {
      List<Map<String, Object>> details = journal.getDetails();
      if (details == null) {
        continue;
      }
      for (Map<String, Object> entry : details) {
        if (entry == null) {
          continue;
        }
        String field = stringOrNull(entry.get("field"));
        if (field == null) {
          continue;
        }
        switch (field) {
          case "trackerId" -> collectIds(entry, trackerIds);
          case "statusId" -> collectIds(entry, statusIds);
          case "priorityId" -> collectIds(entry, priorityIds);
          case "assigneeId" -> collectIds(entry, userIds);
          case "assigneeGroupId" -> collectIds(entry, groupIds);
          case "versionId" -> collectIds(entry, versionIds);
          case "parentId" -> collectIds(entry, parentIds);
          default -> {
            // 参照 ID 解決不要のフィールド
          }
        }
      }
    }

    Map<Long, String> trackerNames = new HashMap<>();
    if (!trackerIds.isEmpty()) {
      for (Tracker t : trackerRepository.findAllById(trackerIds)) {
        trackerNames.put(t.getId(), t.getName());
      }
    }
    Map<Long, String> statusNames = new HashMap<>();
    if (!statusIds.isEmpty()) {
      for (IssueStatus s : issueStatusRepository.findAllById(statusIds)) {
        statusNames.put(s.getId(), s.getName());
      }
    }
    Map<Long, String> priorityNames = new HashMap<>();
    if (!priorityIds.isEmpty()) {
      for (Priority p : priorityRepository.findAllById(priorityIds)) {
        priorityNames.put(p.getId(), p.getName());
      }
    }
    Map<Long, String> userNames = new HashMap<>();
    if (!userIds.isEmpty()) {
      for (User u : userRepository.findAllById(userIds)) {
        userNames.put(u.getId(), u.getDisplayName());
      }
    }
    Map<Long, String> groupNames = new HashMap<>();
    if (!groupIds.isEmpty()) {
      for (UserGroup g : userGroupRepository.findAllById(groupIds)) {
        groupNames.put(g.getId(), g.getName());
      }
    }
    Map<Long, String> versionNames = new HashMap<>();
    if (!versionIds.isEmpty()) {
      for (Version v : versionRepository.findAllById(versionIds)) {
        versionNames.put(v.getId(), v.getName());
      }
    }
    Map<Long, String> visibleParentLabels = new HashMap<>();
    if (!parentIds.isEmpty()) {
      boolean isAdmin = viewerUserId != null && authorizationService.isSystemAdmin(viewerUserId);
      Set<Long> memberProjectIds =
          (!isAdmin && viewerUserId != null)
              ? new HashSet<>(authorizationService.findMemberProjectIds(viewerUserId))
              : Set.of();
      for (Issue parent : issueRepository.findAllById(parentIds)) {
        boolean canView =
            isAdmin
                || parent.getProject().isPublicProject()
                || memberProjectIds.contains(parent.getProject().getId());
        if (canView) {
          visibleParentLabels.put(parent.getId(), "#" + parent.getId() + " " + parent.getSubject());
        }
      }
    }

    return new LookupContext(
        trackerNames,
        statusNames,
        priorityNames,
        userNames,
        groupNames,
        versionNames,
        visibleParentLabels);
  }

  private List<String> formatJournalDetails(List<Map<String, Object>> details, LookupContext ctx) {
    if (details == null || details.isEmpty()) {
      return List.of();
    }

    // 同一履歴内の assigneeId / assigneeGroupId を事前抽出して 1 行の「担当者」へ統合する
    Map<String, Object> assigneeEntry = null;
    Map<String, Object> assigneeGroupEntry = null;
    for (Map<String, Object> entry : details) {
      if (entry == null) {
        continue;
      }
      String field = stringOrNull(entry.get("field"));
      if ("assigneeId".equals(field)) {
        assigneeEntry = entry;
      } else if ("assigneeGroupId".equals(field)) {
        assigneeGroupEntry = entry;
      }
    }

    List<String> lines = new ArrayList<>();
    boolean assigneeEmitted = false;
    for (Map<String, Object> entry : details) {
      if (entry == null) {
        continue;
      }
      String field = stringOrNull(entry.get("field"));
      if (field == null) {
        continue;
      }
      if ("assigneeId".equals(field) || "assigneeGroupId".equals(field)) {
        if (!assigneeEmitted) {
          assigneeEmitted = true;
          lines.add(formatUnifiedAssignee(assigneeEntry, assigneeGroupEntry, ctx));
        }
        continue;
      }
      if ("description".equals(field)) {
        lines.add(descriptionUpdatedMessage());
        continue;
      }
      Object oldVal = entry.get("oldValue");
      Object newVal = entry.get("newValue");
      lines.add(
          formatFieldLabel(field)
              + ": "
              + formatFieldValue(field, oldVal, ctx)
              + " → "
              + formatFieldValue(field, newVal, ctx));
    }
    return lines;
  }

  private String formatUnifiedAssignee(
      Map<String, Object> assigneeEntry,
      Map<String, Object> assigneeGroupEntry,
      LookupContext ctx) {
    Object oldUserVal = assigneeEntry != null ? assigneeEntry.get("oldValue") : null;
    Object newUserVal = assigneeEntry != null ? assigneeEntry.get("newValue") : null;
    Object oldGroupVal = assigneeGroupEntry != null ? assigneeGroupEntry.get("oldValue") : null;
    Object newGroupVal = assigneeGroupEntry != null ? assigneeGroupEntry.get("newValue") : null;

    String oldLabel = resolveAssigneeSide(oldUserVal, oldGroupVal, ctx);
    String newLabel = resolveAssigneeSide(newUserVal, newGroupVal, ctx);
    return MessageResolver.msg("journal.label.assigneeChange", oldLabel, newLabel);
  }

  private String resolveAssigneeSide(Object userVal, Object groupVal, LookupContext ctx) {
    if (!isEmptyValue(userVal)) {
      return resolveNamedId(userVal, ctx.userNames(), "");
    }
    if (!isEmptyValue(groupVal)) {
      return resolveNamedId(groupVal, ctx.groupNames(), groupSuffix());
    }
    return unsetLabel();
  }

  private String formatFieldLabel(String field) {
    return switch (field) {
      case "subject" -> MessageResolver.msg("journal.field.subject");
      case "description" -> MessageResolver.msg("journal.field.description");
      case "trackerId" -> MessageResolver.msg("journal.field.trackerId");
      case "statusId" -> MessageResolver.msg("journal.field.statusId");
      case "priorityId" -> MessageResolver.msg("journal.field.priorityId");
      case "assigneeId" -> MessageResolver.msg("journal.field.assigneeId");
      case "assigneeGroupId" -> MessageResolver.msg("journal.field.assigneeGroupId");
      case "versionId" -> MessageResolver.msg("journal.field.versionId");
      case "parentId" -> MessageResolver.msg("journal.field.parentId");
      case "startDate" -> MessageResolver.msg("journal.field.startDate");
      case "dueDate" -> MessageResolver.msg("journal.field.dueDate");
      case "actualStartDate" -> MessageResolver.msg("journal.field.actualStartDate");
      case "actualEndDate" -> MessageResolver.msg("journal.field.actualEndDate");
      case "estimatedHours" -> MessageResolver.msg("journal.field.estimatedHours");
      case "doneRatio" -> MessageResolver.msg("journal.field.doneRatio");
      default -> field;
    };
  }

  private String formatFieldValue(String field, Object rawValue, LookupContext ctx) {
    if (isEmptyValue(rawValue)) {
      return unsetLabel();
    }
    return switch (field) {
      case "trackerId" -> resolveNamedId(rawValue, ctx.trackerNames(), "");
      case "statusId" -> resolveNamedId(rawValue, ctx.statusNames(), "");
      case "priorityId" -> resolveNamedId(rawValue, ctx.priorityNames(), "");
      case "assigneeId" -> resolveNamedId(rawValue, ctx.userNames(), "");
      case "assigneeGroupId" -> resolveNamedId(rawValue, ctx.groupNames(), groupSuffix());
      case "versionId" -> resolveNamedId(rawValue, ctx.versionNames(), "");
      case "parentId" -> formatParentValue(rawValue, ctx);
      case "estimatedHours" -> formatEstimatedHours(rawValue);
      case "doneRatio" -> formatDoneRatio(rawValue);
      default -> String.valueOf(rawValue);
    };
  }

  private String resolveNamedId(Object rawValue, Map<Long, String> names, String suffix) {
    Long id = toLongOrNull(rawValue);
    if (id != null && names.containsKey(id)) {
      return names.get(id) + suffix;
    }
    return "ID: " + rawValue + suffix;
  }

  private String formatParentValue(Object rawValue, LookupContext ctx) {
    Long id = toLongOrNull(rawValue);
    if (id == null) {
      return String.valueOf(rawValue);
    }
    String visible = ctx.visibleParentLabels().get(id);
    if (visible != null) {
      return visible;
    }
    return "#" + id;
  }

  private String formatEstimatedHours(Object rawValue) {
    try {
      BigDecimal bd = new BigDecimal(String.valueOf(rawValue).trim());
      return MessageResolver.msg(
          "journal.label.hoursUnit", bd.setScale(2, RoundingMode.HALF_UP).toPlainString());
    } catch (NumberFormatException ex) {
      return String.valueOf(rawValue);
    }
  }

  private String formatDoneRatio(Object rawValue) {
    String text = String.valueOf(rawValue).trim();
    return text.endsWith("%") ? text : text + "%";
  }

  private void collectIds(Map<String, Object> entry, Set<Long> target) {
    Long oldId = toLongOrNull(entry.get("oldValue"));
    if (oldId != null) {
      target.add(oldId);
    }
    Long newId = toLongOrNull(entry.get("newValue"));
    if (newId != null) {
      target.add(newId);
    }
  }

  private Long toLongOrNull(Object value) {
    if (value == null) {
      return null;
    }
    if (value instanceof Number n) {
      return n.longValue();
    }
    try {
      String text = String.valueOf(value).trim();
      return text.isEmpty() ? null : Long.parseLong(text);
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private boolean isEmptyValue(Object value) {
    return value == null || String.valueOf(value).trim().isEmpty();
  }

  private String stringOrNull(Object value) {
    if (value == null) {
      return null;
    }
    String text = String.valueOf(value).trim();
    return text.isEmpty() ? null : text;
  }

  private record LookupContext(
      Map<Long, String> trackerNames,
      Map<Long, String> statusNames,
      Map<Long, String> priorityNames,
      Map<Long, String> userNames,
      Map<Long, String> groupNames,
      Map<Long, String> versionNames,
      Map<Long, String> visibleParentLabels) {}
}
