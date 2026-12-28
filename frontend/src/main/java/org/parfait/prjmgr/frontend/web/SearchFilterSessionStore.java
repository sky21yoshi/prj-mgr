package org.parfait.prjmgr.frontend.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** ログインセッション単位で各画面の検索条件を保存・復元・クリアするヘルパー。 */
@Component
public class SearchFilterSessionStore {

  /** セッションに画面別検索条件マップを格納する属性キー。 */
  public static final String SESSION_FILTERS_KEY = "PRJ_MGR_SAVED_SEARCH_FILTERS";

  /** 画面識別子定数。 */
  public static final String SCREEN_ISSUES = "issues";

  public static final String SCREEN_GANTT = "gantt";
  public static final String SCREEN_CALENDAR = "calendar";
  public static final String SCREEN_KANBAN = "kanban";
  public static final String SCREEN_ACTIVITIES = "activities";
  public static final String SCREEN_TIME_ENTRIES = "time-entries";
  public static final String SCREEN_TIME_REPORT = "time-report";
  public static final String SCREEN_TIME_REPORT_SUMMARY = "time-report:summary";
  public static final String SCREEN_TIME_REPORT_BUDGET = "time-report:budget";
  public static final String SCREEN_ISSUE_TEMPLATES = "issue-templates";
  public static final String SCREEN_ADMIN_HOLIDAYS = "admin-holidays";
  public static final String SCREEN_NEWS = "news";
  public static final String SCREEN_SEARCH = "search";
  public static final String SCREEN_PROJECT_NEWS_PREFIX = "project-news:";
  public static final String SCREEN_ROADMAP_PREFIX = "roadmap:";

  /**
   * プロジェクトニュース一覧画面用のプロジェクト単位画面キーを生成します。
   *
   * @param projectId プロジェクト ID
   * @return 画面キー
   */
  public static String projectNewsScreenKey(Long projectId) {
    return SCREEN_PROJECT_NEWS_PREFIX + projectId;
  }

  /**
   * ロードマップ画面用のプロジェクト単位画面キーを生成します。
   *
   * @param projectId プロジェクト ID
   * @return 画面キー
   */
  public static String roadmapScreenKey(Long projectId) {
    return SCREEN_ROADMAP_PREFIX + projectId;
  }

  /**
   * リクエストが明示的なリセット操作（{@code reset} パラメータあり）かを判定します。
   *
   * @param request HTTP リクエスト
   * @return リセット要求であれば {@code true}
   */
  public static boolean isResetRequest(HttpServletRequest request) {
    return request != null && request.getParameter("reset") != null;
  }

  /**
   * リクエストに指定された検索パラメータ名のいずれかが含まれているか判定します。
   *
   * @param request HTTP リクエスト
   * @param paramNames 判定対象のパラメータ名群
   * @return 1 つでも含まれていれば {@code true}
   */
  public static boolean hasAnyParam(HttpServletRequest request, Collection<String> paramNames) {
    if (request == null || paramNames == null) {
      return false;
    }
    Map<String, String[]> parameterMap = request.getParameterMap();
    for (String name : paramNames) {
      if (parameterMap.containsKey(name)) {
        return true;
      }
    }
    return false;
  }

  /**
   * 指定画面の検索条件をセッションへ保存します。
   *
   * @param session HTTP セッション
   * @param screenKey 画面識別子
   * @param params 正規化済みパラメータマップ（空値・null は除外して保存）
   */
  public static void save(HttpSession session, String screenKey, Map<String, List<String>> params) {
    if (session == null || screenKey == null || screenKey.isBlank()) {
      return;
    }
    Map<String, List<String>> cleaned = new LinkedHashMap<>();
    if (params != null) {
      for (Map.Entry<String, List<String>> entry : params.entrySet()) {
        if (entry.getKey() == null || entry.getValue() == null) {
          continue;
        }
        List<String> values = new ArrayList<>();
        for (String v : entry.getValue()) {
          if (v != null && !v.isBlank()) {
            values.add(v);
          }
        }
        if (!values.isEmpty()) {
          cleaned.put(entry.getKey(), List.copyOf(values));
        }
      }
    }
    Map<String, Map<String, List<String>>> store = getOrCreateStore(session);
    if (cleaned.isEmpty()) {
      store.remove(screenKey);
    } else {
      store.put(screenKey, Map.copyOf(cleaned));
    }
  }

  /**
   * 指定画面の保存済み検索条件をセッションから読み込みます。
   *
   * @param session HTTP セッション
   * @param screenKey 画面識別子
   * @return 保存済み検索条件マップ（未保存時は空マップ）
   */
  public static Map<String, List<String>> load(HttpSession session, String screenKey) {
    if (session == null || screenKey == null) {
      return Map.of();
    }
    Map<String, Map<String, List<String>>> store = getStoreOrNull(session);
    if (store == null) {
      return Map.of();
    }
    Map<String, List<String>> saved = store.get(screenKey);
    return saved != null ? saved : Map.of();
  }

  /**
   * 指定画面の保存済み検索条件をセッションから削除します。
   *
   * @param session HTTP セッション
   * @param screenKey 画面識別子
   */
  public static void clear(HttpSession session, String screenKey) {
    if (session == null || screenKey == null) {
      return;
    }
    Map<String, Map<String, List<String>>> store = getStoreOrNull(session);
    if (store != null) {
      store.remove(screenKey);
    }
  }

  /**
   * セッション内の全画面の保存済み検索条件を削除します（ログアウト・セッション切れ時に呼び出し）。
   *
   * @param session HTTP セッション
   */
  public static void clearAll(HttpSession session) {
    if (session != null) {
      session.removeAttribute(SESSION_FILTERS_KEY);
    }
  }

  /** 単一値パラメータを安全にマップへ追加するヘルパー。 */
  public static void putSingle(Map<String, List<String>> target, String key, Object value) {
    if (value == null) {
      return;
    }
    String str = value.toString();
    if (!str.isBlank()) {
      target.put(key, List.of(str));
    }
  }

  /** 保存済みマップから文字列値を取得します。 */
  public static String getString(Map<String, List<String>> saved, String key) {
    List<String> values = saved.get(key);
    return (values != null && !values.isEmpty()) ? values.get(0) : null;
  }

  /** 保存済みマップから {@link Long} 値を取得します。 */
  public static Long getLong(Map<String, List<String>> saved, String key) {
    String raw = getString(saved, key);
    if (raw == null) {
      return null;
    }
    try {
      return Long.valueOf(raw);
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  /** 保存済みマップから {@link Integer} 値を取得します。 */
  public static Integer getInteger(Map<String, List<String>> saved, String key) {
    String raw = getString(saved, key);
    if (raw == null) {
      return null;
    }
    try {
      return Integer.valueOf(raw);
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  /** 保存済みマップから {@link Boolean} 値を取得します。 */
  public static Boolean getBoolean(Map<String, List<String>> saved, String key) {
    String raw = getString(saved, key);
    if (raw == null) {
      return null;
    }
    if ("true".equalsIgnoreCase(raw)) {
      return Boolean.TRUE;
    }
    if ("false".equalsIgnoreCase(raw)) {
      return Boolean.FALSE;
    }
    return null;
  }

  /** 保存済みマップから {@link LocalDate} 値を取得します。 */
  public static LocalDate getLocalDate(Map<String, List<String>> saved, String key) {
    String raw = getString(saved, key);
    if (raw == null) {
      return null;
    }
    try {
      return LocalDate.parse(raw);
    } catch (DateTimeParseException ex) {
      return null;
    }
  }

  /** 保存済みマップから複数文字列リストを取得します。 */
  public static List<String> getStringList(Map<String, List<String>> saved, String key) {
    List<String> values = saved.get(key);
    return (values != null && !values.isEmpty()) ? List.copyOf(values) : null;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Map<String, List<String>>> getStoreOrNull(HttpSession session) {
    Object attr = session.getAttribute(SESSION_FILTERS_KEY);
    if (attr instanceof Map<?, ?> map) {
      return (Map<String, Map<String, List<String>>>) map;
    }
    return null;
  }

  private static Map<String, Map<String, List<String>>> getOrCreateStore(HttpSession session) {
    Map<String, Map<String, List<String>>> existing = getStoreOrNull(session);
    if (existing != null) {
      return existing;
    }
    Map<String, Map<String, List<String>>> created = new ConcurrentHashMap<>();
    session.setAttribute(SESSION_FILTERS_KEY, created);
    return created;
  }
}
