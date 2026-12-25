package org.parfait.prjmgr.frontend.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.web.IssueFilterParser.ParsedAssignee;

/** {@link IssueFilterParser} の単体テスト。 */
class IssueFilterParserTest {

  @Test
  void parsesUnifiedAssigneeValuesAndInvalidInputsSafely() {
    ParsedAssignee user = IssueFilterParser.parseAssignee("user:42");
    assertThat(user.assigneeId()).isEqualTo(42L);
    assertThat(user.assigneeGroupId()).isNull();
    assertThat(user.unassigned()).isFalse();
    assertThat(user.normalizedValue()).isEqualTo("user:42");

    ParsedAssignee group = IssueFilterParser.parseAssignee("group:7");
    assertThat(group.assigneeId()).isNull();
    assertThat(group.assigneeGroupId()).isEqualTo(7L);
    assertThat(group.normalizedValue()).isEqualTo("group:7");

    ParsedAssignee unassigned = IssueFilterParser.parseAssignee("__UNASSIGNED__");
    assertThat(unassigned.unassigned()).isTrue();
    assertThat(unassigned.unassignedGroup()).isFalse();

    ParsedAssignee unassignedGroup = IssueFilterParser.parseAssignee("__UNASSIGNED_GROUP__");
    assertThat(unassignedGroup.unassignedGroup()).isTrue();

    assertThat(IssueFilterParser.parseAssignee(null)).isEqualTo(ParsedAssignee.empty());
    assertThat(IssueFilterParser.parseAssignee("user:0")).isEqualTo(ParsedAssignee.empty());
    assertThat(IssueFilterParser.parseAssignee("group:abc")).isEqualTo(ParsedAssignee.empty());
    assertThat(IssueFilterParser.parsePositiveLong("123")).isEqualTo(123L);
    assertThat(IssueFilterParser.parsePositiveLong("-5")).isNull();
  }
}
