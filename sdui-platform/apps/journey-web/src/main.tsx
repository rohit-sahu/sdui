import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import {
  I18nProvider, createApiClient, createMockApiClient,
  getCapabilities, registerDefaultComponents, type ScreenDef,
} from '@sdui/react';
import { App } from './App';
import en from './i18n/en.json';
import personalDetails from './mock/personal-details.json';
import review from './mock/review.json';

registerDefaultComponents();
// registerComponent('vehicleSelector', VehicleSelector); // product-specific plugin (escape hatch)

const useMock = import.meta.env.VITE_USE_MOCK !== 'false';

const api = useMock
  ? createMockApiClient([personalDetails, review] as unknown as ScreenDef[], {
      states: ({ country }) => country === 'IN'
        ? [{ value: 'KA', label: 'Karnataka' }, { value: 'MH', label: 'Maharashtra' }]
        : [{ value: 'CA', label: 'California' }],
    })
  : createApiClient({
      baseUrl: import.meta.env.VITE_API_URL ?? '',
      getToken: async () => sessionStorage.getItem('access_token') ?? undefined,
      capabilities: getCapabilities,
    });

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <I18nProvider locale="en-IN" messages={en as Record<string, string>}>
      <App api={api} />
    </I18nProvider>
  </StrictMode>,
);
