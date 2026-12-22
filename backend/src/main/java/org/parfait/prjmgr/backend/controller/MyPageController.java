package org.parfait.prjmgr.backend.controller;

import org.parfait.prjmgr.backend.dto.MyPageResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.MyPageService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** マイページ（ダッシュボード）集約データを提供する REST API コントローラ。 */
@RestController
@RequestMapping("/api/mypage")
public class MyPageController {

  private final MyPageService myPageService;

  public MyPageController(MyPageService myPageService) {
    this.myPageService = myPageService;
  }

  /**
   * ログインユーザー向けのマイページ集約データ（サマリー件数および担当・期限間近・ウォッチ中チケット一覧）を取得します。
   *
   * @param principal 認証済みユーザー情報
   * @return マイページ集約レスポンス
   */
  @GetMapping
  public ResponseEntity<MyPageResponse> getMyPage(
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(myPageService.getMyPage(principal.getId()));
  }
}
