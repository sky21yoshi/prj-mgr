package org.parfait.prjmgr.frontend.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

/** {@link SearchFilterSessionStore} および {@link SessionAuthHelper} 連動破棄の単体テスト。 */
class SearchFilterSessionStoreTest {

  @Test
  void savesLoadsClearsPerScreenIndependentlyAndClearsAllOnLogout() {
    MockHttpSession session = new MockHttpSession();

    Map<String, List<String>> issueParams = new LinkedHashMap<>();
    SearchFilterSessionStore.putSingle(issueParams, "projectId", 1L);
    SearchFilterSessionStore.putSingle(issueParams, "keyword", "検索");
    SearchFilterSessionStore.putSingle(issueParams, "page", 2);
    SearchFilterSessionStore.save(session, SearchFilterSessionStore.SCREEN_ISSUES, issueParams);

    Map<String, List<String>> actParams = new LinkedHashMap<>();
    actParams.put("types", List.of("ISSUE_CREATED", "TIME_LOGGED"));
    SearchFilterSessionStore.putSingle(actParams, "from", LocalDate.of(2026, 12, 1));
    SearchFilterSessionStore.save(session, SearchFilterSessionStore.SCREEN_ACTIVITIES, actParams);

    Map<String, List<String>> loadedIssues =
        SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ISSUES);
    assertThat(SearchFilterSessionStore.getLong(loadedIssues, "projectId")).isEqualTo(1L);
    assertThat(SearchFilterSessionStore.getString(loadedIssues, "keyword")).isEqualTo("検索");
    assertThat(SearchFilterSessionStore.getInteger(loadedIssues, "page")).isEqualTo(2);

    Map<String, List<String>> loadedAct =
        SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ACTIVITIES);
    assertThat(SearchFilterSessionStore.getStringList(loadedAct, "types"))
        .containsExactly("ISSUE_CREATED", "TIME_LOGGED");
    assertThat(SearchFilterSessionStore.getLocalDate(loadedAct, "from"))
        .isEqualTo(LocalDate.of(2026, 12, 1));

    // 単一画面クリアは他画面へ影響しない
    SearchFilterSessionStore.clear(session, SearchFilterSessionStore.SCREEN_ISSUES);
    assertThat(SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ISSUES))
        .isEmpty();
    assertThat(SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ACTIVITIES))
        .isNotEmpty();

    // SessionAuthHelper#clear（ログアウト・401 切れ）で全画面分が破棄される
    SessionAuthHelper authHelper = new SessionAuthHelper();
    authHelper.clear(session);
    assertThat(SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ACTIVITIES))
        .isEmpty();
  }
}
