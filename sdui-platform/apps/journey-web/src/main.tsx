import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import {
    I18nProvider, createApiClient, getCapabilities,
    registerDefaultComponents, type ApiClient,
} from '@sdui/react';
import { App } from './App';
import { config } from './config/env';
import en from './i18n/en.json';

registerDefaultComponents();

async function createApi(): Promise<ApiClient> {
    if (config.useMock) {
        // dynamic import: mock code and JSON stay out of non-mock bundles
        const { createMock } = await import('./mock/createMock');
        return createMock();
    }
    return createApiClient({
        baseUrl: config.apiUrl,
        getToken: async () => sessionStorage.getItem('access_token') ?? undefined,
        capabilities: getCapabilities,
    });
}

createApi().then((api) =>
    createRoot(document.getElementById('root')!).render(
        <StrictMode>
            <I18nProvider locale={config.locale} messages={en as Record<string, string>}>
                <App api={api} />
            </I18nProvider>
        </StrictMode>,
    ),
);