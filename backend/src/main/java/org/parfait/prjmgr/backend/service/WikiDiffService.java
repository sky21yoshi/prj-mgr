package org.parfait.prjmgr.backend.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.parfait.prjmgr.backend.dto.WikiDiffLine;
import org.springframework.stereotype.Service;

/** Wiki ページの 2 版間で行単位の差分（LCS ベース）を算出するサービス。 */
@Service
public class WikiDiffService {

  /** 差分行種別: 変更なし。 */
  public static final String TYPE_EQUAL = "EQUAL";

  /** 差分行種別: 追加。 */
  public static final String TYPE_ADDED = "ADDED";

  /** 差分行種別: 削除。 */
  public static final String TYPE_REMOVED = "REMOVED";

  /** DP テーブルのセル数上限（大規模ドキュメントでのメモリ枯渇防止）。 */
  private static final long MAX_DP_CELLS = 4_000_000L;

  /**
   * 比較元テキストと比較先テキストの行単位差分を算出します。
   *
   * @param fromText 比較元テキスト
   * @param toText 比較先テキスト
   * @return 行単位差分リスト
   */
  public List<WikiDiffLine> computeLineDiff(String fromText, String toText) {
    List<String> oldLines = splitLines(fromText);
    List<String> newLines = splitLines(toText);

    int m = oldLines.size();
    int n = newLines.size();
    if (m == 0 && n == 0) {
      return List.of();
    }
    if ((long) (m + 1) * (n + 1) > MAX_DP_CELLS) {
      return fallbackDiff(oldLines, newLines);
    }

    int[][] dp = new int[m + 1][n + 1];
    for (int i = m - 1; i >= 0; i--) {
      for (int j = n - 1; j >= 0; j--) {
        if (oldLines.get(i).equals(newLines.get(j))) {
          dp[i][j] = dp[i + 1][j + 1] + 1;
        } else {
          dp[i][j] = Math.max(dp[i + 1][j], dp[i][j + 1]);
        }
      }
    }

    List<WikiDiffLine> result = new ArrayList<>();
    int i = 0;
    int j = 0;
    while (i < m && j < n) {
      if (oldLines.get(i).equals(newLines.get(j))) {
        result.add(new WikiDiffLine(TYPE_EQUAL, i + 1, j + 1, oldLines.get(i)));
        i++;
        j++;
      } else if (dp[i + 1][j] >= dp[i][j + 1]) {
        result.add(new WikiDiffLine(TYPE_REMOVED, i + 1, null, oldLines.get(i)));
        i++;
      } else {
        result.add(new WikiDiffLine(TYPE_ADDED, null, j + 1, newLines.get(j)));
        j++;
      }
    }
    while (i < m) {
      result.add(new WikiDiffLine(TYPE_REMOVED, i + 1, null, oldLines.get(i)));
      i++;
    }
    while (j < n) {
      result.add(new WikiDiffLine(TYPE_ADDED, null, j + 1, newLines.get(j)));
      j++;
    }
    return result;
  }

  private List<WikiDiffLine> fallbackDiff(List<String> oldLines, List<String> newLines) {
    List<WikiDiffLine> result = new ArrayList<>(oldLines.size() + newLines.size());
    for (int i = 0; i < oldLines.size(); i++) {
      result.add(new WikiDiffLine(TYPE_REMOVED, i + 1, null, oldLines.get(i)));
    }
    for (int j = 0; j < newLines.size(); j++) {
      result.add(new WikiDiffLine(TYPE_ADDED, null, j + 1, newLines.get(j)));
    }
    return result;
  }

  private List<String> splitLines(String text) {
    if (text == null || text.isEmpty()) {
      return Collections.emptyList();
    }
    String normalized = text.replace("\r\n", "\n").replace("\r", "\n");
    String[] parts = normalized.split("\n", -1);
    List<String> lines = new ArrayList<>(parts.length);
    Collections.addAll(lines, parts);
    return lines;
  }
}
