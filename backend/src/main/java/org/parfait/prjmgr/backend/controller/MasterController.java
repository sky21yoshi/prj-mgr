package org.parfait.prjmgr.backend.controller;

import org.parfait.prjmgr.backend.dto.MasterResponse;
import org.parfait.prjmgr.backend.service.MasterService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** マスタデータ参照用エンドポイント。 */
@RestController
@RequestMapping("/api/masters")
public class MasterController {

  private final MasterService masterService;

  public MasterController(MasterService masterService) {
    this.masterService = masterService;
  }

  /**
   * システムで使用する各種マスタデータ一覧を取得します。
   *
   * @return 全マスタデータを含むレスポンス
   */
  @GetMapping
  public ResponseEntity<MasterResponse> getMasters() {
    return ResponseEntity.ok(masterService.getAllMasters());
  }
}
