package org.parfait.prjmgr.backend.controller;

import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** バックエンドの死活監視・疎通確認用エンドポイントを提供するコントローラ。 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

  /**
   * アプリケーションの稼働状態を返却します。
   *
   * @return ステータスと現在時刻を含むレスポンス
   */
  @GetMapping
  public ResponseEntity<Map<String, Object>> checkHealth() {
    Map<String, Object> body =
        Map.of(
            "status", "UP",
            "service", "prj-mgr-backend",
            "timestamp", OffsetDateTime.now().toString());
    return ResponseEntity.ok(body);
  }
}
