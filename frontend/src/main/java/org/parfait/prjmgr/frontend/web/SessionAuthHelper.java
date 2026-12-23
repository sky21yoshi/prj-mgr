package org.parfait.prjmgr.frontend.web;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.springframework.stereotype.Component;

/** HTTP セッション上の認証情報（JWT およびユーザー情報）を管理するヘルパー。 */
@Component
public class SessionAuthHelper {

  /** セッションに JWT アクセストークンを格納する属性キー。 */
  public static final String SESSION_TOKEN_KEY = "PRJ_MGR_ACCESS_TOKEN";

  /** セッションにログイン中ユーザー情報を格納する属性キー。 */
  public static final String SESSION_USER_KEY = "PRJ_MGR_CURRENT_USER";

  /**
   * バックエンドから受け取った認証情報（JWT およびユーザー情報）を HTTP セッションへ保存します。
   *
   * @param session HTTP セッション
   * @param auth 認証レスポンス
   */
  public void saveAuth(HttpSession session, AuthResponse auth) {
    session.setAttribute(SESSION_TOKEN_KEY, auth.accessToken());
    session.setAttribute(SESSION_USER_KEY, auth.user());
  }

  /**
   * HTTP セッションから認証トークンおよびユーザー情報を削除します。
   *
   * @param session HTTP セッション
   */
  public void clear(HttpSession session) {
    session.removeAttribute(SESSION_TOKEN_KEY);
    session.removeAttribute(SESSION_USER_KEY);
    SearchFilterSessionStore.clearAll(session);
  }

  /**
   * HTTP セッションから有効な JWT アクセストークンを取得します。未設定または空白のみの場合は {@code null} を返します。
   *
   * @param session HTTP セッション
   * @return JWT アクセストークン、未認証時は {@code null}
   */
  public String getTokenOrNull(HttpSession session) {
    Object token = session.getAttribute(SESSION_TOKEN_KEY);
    // 空白文字列が誤って格納されていた場合も未認証として扱う
    return token instanceof String str && !str.isBlank() ? str : null;
  }

  /**
   * 認証必須の画面処理向けに HTTP セッションから JWT アクセストークンを取得します。
   *
   * @param session HTTP セッション
   * @return JWT アクセストークン
   * @throws UnauthorizedSessionException セッションに有効なトークンが存在しない場合
   */
  public String requireToken(HttpSession session) {
    String token = getTokenOrNull(session);
    if (token == null) {
      // 例外ハンドラでセッションクリアおよびログイン画面へのリダイレクトを行うため送出する
      throw new UnauthorizedSessionException();
    }
    return token;
  }

  /**
   * HTTP セッションに保持されているログイン中のユーザー情報を更新します。
   *
   * @param session HTTP セッション
   * @param user 更新後のユーザー情報
   */
  public void updateCurrentUser(HttpSession session, UserDto user) {
    session.setAttribute(SESSION_USER_KEY, user);
  }

  /**
   * HTTP セッションに保持されているログイン中のユーザー情報を取得します。
   *
   * @param session HTTP セッション
   * @return ログイン中ユーザー情報、未ログイン時は {@code null}
   */
  public UserDto getCurrentUser(HttpSession session) {
    Object user = session.getAttribute(SESSION_USER_KEY);
    return user instanceof UserDto dto ? dto : null;
  }
}
