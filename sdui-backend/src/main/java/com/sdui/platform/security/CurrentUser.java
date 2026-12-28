package com.sdui.platform.security;

import com.sdui.platform.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** S1/S2: the signed-in user of the current request. The identity is the OIDC "sub" claim, never anything the client sends in a body. */
public final class CurrentUser {

    private CurrentUser() {}

    /** The subject of the access token. Throws 401 when the request has no valid JWT (the security chain normally stops those first). */
    public static String subject() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a instanceof JwtAuthenticationToken t) {
            String sub = t.getToken().getSubject();
            if (sub != null && !sub.isBlank()) {
                return sub;
            }
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Sign in to continue.");
    }
}
