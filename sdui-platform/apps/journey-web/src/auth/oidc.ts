// F11 (part): sign-in with the OIDC authorization code flow and PKCE (Keycloak). Tokens live in sessionStorage:
// they survive a reload but not a closed tab. That is readable by any script on the page, so the CSP matters (S9).
import { UserManager, WebStorageStateStore } from 'oidc-client-ts';
import { config } from '../config/env';

const RETURN_KEY = 'sdui.returnSearch';
let userManager: UserManager | undefined;

function manager(): UserManager {
  if (!config.oidcAuthority) {
    throw new Error('VITE_OIDC_AUTHORITY is not set, so sign-in is not configured');
  }
  userManager ??= new UserManager({
    authority: config.oidcAuthority,
    client_id: config.oidcClientId,
    redirect_uri: `${location.origin}/`,
    post_logout_redirect_uri: `${location.origin}/`,
    response_type: 'code',
    scope: 'openid profile',
    userStore: new WebStorageStateStore({ store: window.sessionStorage }),
    automaticSilentRenew: true,
  });
  return userManager;
}

/** Resolves when a valid user exists. Otherwise the page navigates to Keycloak and this never resolves. */
export async function ensureSignedIn(): Promise<void> {
  const m = manager();
  const params = new URLSearchParams(location.search);
  if (params.has('code') && params.has('state')) {
    await m.signinRedirectCallback();
    // Put ?product= and ?journeyId= back, and remove the one-time code from the address bar.
    const back = sessionStorage.getItem(RETURN_KEY) ?? '';
    sessionStorage.removeItem(RETURN_KEY);
    history.replaceState({}, '', `${location.pathname}${back}`);
    return;
  }
  const user = await m.getUser();
  if (user && !user.expired) return;
  sessionStorage.setItem(RETURN_KEY, location.search);
  await m.signinRedirect();
  await new Promise<never>(() => undefined);
}

export async function getAccessToken(): Promise<string | undefined> {
  const user = await manager().getUser();
  return user && !user.expired ? user.access_token : undefined;
}

export async function signOut(): Promise<void> {
  await manager().signoutRedirect();
}
