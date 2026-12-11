package org.parfait.prjmgr.backend.controller;

import java.time.OffsetDateTime;
import java.util.Map;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** バックエンドの死活監視・疎通確認用エンドポイントを提供するコントローラ。 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

  private final UserRepository userRepository;

  /**
   * コンストラクタ。
   *
   * @param userRepository ユーザーリポジトリ
   */
  public HealthController(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  /**
   * アプリケーションの稼働状態および登録済みユーザーの有無を返却します。
   *
   * @return ステータス、現在時刻、登録済みユーザー有無を含むレスポンス
   */
  @GetMapping
  public ResponseEntity<Map<String, Object>> checkHealth() {
    boolean hasUsers = userRepository.count() > 0;
    Map<String, Object> body =
        Map.of(
            "status",
            "UP",
            "service",
            "prj-mgr-backend",
            "timestamp",
            OffsetDateTime.now().toString(),
            "hasUsers",
            hasUsers);
    return ResponseEntity.ok(body);
  }
}
