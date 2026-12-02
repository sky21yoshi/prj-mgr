package org.parfait.prjmgr.frontend.web;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.springframework.stereotype.Component;

/** HTTP セッション上の認証情報（JWT およびユーザー情報）を管理するヘルパー。 */
@Component
public class SessionAuthHelper {

  public static final String SESSION_TOKEN_KEY = "PRJ_MGR_ACCESS_TOKEN";
  public static final String SESSION_USER_KEY = "PRJ_MGR_CURRENT_USER";

  public void saveAuth(HttpSession session, AuthResponse auth) {
    session.setAttribute(SESSION_TOKEN_KEY, auth.accessToken());
    session.setAttribute(SESSION_USER_KEY, auth.user());
  }

  public void clear(HttpSession session) {
    session.removeAttribute(SESSION_TOKEN_KEY);
    session.removeAttribute(SESSION_USER_KEY);
  }

  public String getTokenOrNull(HttpSession session) {
    Object token = session.getAttribute(SESSION_TOKEN_KEY);
    return token instanceof String str && !str.isBlank() ? str : null;
  }

  public String requireToken(HttpSession session) {
    String token = getTokenOrNull(session);
    if (token == null) {
      throw new UnauthorizedSessionException();
    }
    return token;
  }

  public UserDto getCurrentUser(HttpSession session) {
    Object user = session.getAttribute(SESSION_USER_KEY);
    return user instanceof UserDto dto ? dto : null;
  }
}
