import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import {
    I18nProvider, createApiClient, getCapabilities,
    registerDefaultComponents, type ApiClient,
} from '@sdui/react';
import { App } from './App';
import { config } from './config/env';
import { ensureSignedIn, getAccessToken } from './auth/oidc';
import en from './i18n/en.json';

registerDefaultComponents();

async function createApi(): Promise<ApiClient> {
    if (config.useMock) {
        // dynamic import: mock code and JSON stay out of non-mock bundles. The mock needs no sign-in.
        const { createMock } = await import('./mock/createMock');
        return createMock();
    }
    await ensureSignedIn();   // S1: redirects to Keycloak when there is no valid session
    return createApiClient({
        baseUrl: config.apiUrl,
        getToken: getAccessToken,
        capabilities: getCapabilities,
    });
}

createApi()
    .then((api) =>
        createRoot(document.getElementById('root')!).render(
            <StrictMode>
                <I18nProvider locale={config.locale} messages={en as Record<string, string>}>
                    <App api={api} />
                </I18nProvider>
            </StrictMode>,
        ))
    .catch((e: unknown) => {
        document.getElementById('root')!.textContent =
            `Sign-in is not available: ${e instanceof Error ? e.message : 'unknown error'}`;
    });
