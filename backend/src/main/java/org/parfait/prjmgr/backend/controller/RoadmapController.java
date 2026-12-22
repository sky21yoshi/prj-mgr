package org.parfait.prjmgr.backend.controller;

import org.parfait.prjmgr.backend.dto.RoadmapResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.RoadmapService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** プロジェクト単位のロードマップ集約データを提供する REST API コントローラ。 */
@RestController
@RequestMapping("/api/projects/{projectId}/roadmap")
public class RoadmapController {

  private final RoadmapService roadmapService;

  public RoadmapController(RoadmapService roadmapService) {
    this.roadmapService = roadmapService;
  }

  /**
   * 指定プロジェクトのバージョン別進捗・達成状況・工数予実・配下チケット一覧を取得します。
   *
   * @param projectId プロジェクト ID
   * @param includeClosed 完了済み（CLOSED）バージョンを含めるか（既定 {@code false}）
   * @param trackerId 絞り込み対象トラッカー ID（任意）
   * @param principal 認証済みユーザー情報
   * @return ロードマップ集約レスポンス
   */
  @GetMapping
  public ResponseEntity<RoadmapResponse> getRoadmap(
      @PathVariable Long projectId,
      @RequestParam(defaultValue = "false") boolean includeClosed,
      @RequestParam(required = false) Long trackerId,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(
        roadmapService.getRoadmap(projectId, principal.getId(), includeClosed, trackerId));
  }
}
