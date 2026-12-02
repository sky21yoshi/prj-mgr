package org.parfait.prjmgr.frontend.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.client.RestClient;

/** フロントエンドのトップページ表示を担当するコントローラ。 */
@Controller
public class HomeController {

  private final RestClient restClient;

  public HomeController(
      @Value("${backend.api.base-url:http://localhost:8080}") String backendBaseUrl) {
    this.restClient = RestClient.builder().baseUrl(backendBaseUrl).build();
  }

  /**
   * トップページを表示し、バックエンド API の疎通状態を取得します。
   *
   * @param model 画面テンプレートへ渡すモデル
   * @return テンプレート名
   */
  @GetMapping("/")
  public String index(Model model) {
    String backendStatus = fetchBackendStatus();
    model.addAttribute("appName", "prj-mgr");
    model.addAttribute("backendStatus", backendStatus);
    return "index";
  }

  private String fetchBackendStatus() {
    try {
      Map<String, Object> response =
          restClient
              .get()
              .uri("/api/health")
              .retrieve()
              .body(new ParameterizedTypeReference<Map<String, Object>>() {});
      if (response != null && response.get("status") != null) {
        return String.valueOf(response.get("status"));
      }
      return "UNKNOWN";
    } catch (Exception ex) {
      return "DOWN";
    }
  }
}
