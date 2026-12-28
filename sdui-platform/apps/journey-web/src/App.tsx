import { useState } from 'react';
import { AlertBox, JourneyContainer, type ApiClient } from '@sdui/react';
import {config} from "./config/env";

export function App({ api }: { api: ApiClient }) {
  const [doneId, setDoneId] = useState<string>();
  const params = new URLSearchParams(location.search);

  if (doneId) {
    return (
      <div style={{ maxWidth: 640, margin: '48px auto', fontFamily: 'system-ui' }}>
        <AlertBox severity="success" title="Application submitted">
          Journey <code>{doneId}</code> completed. Reload the page to start again.
        </AlertBox>
      </div>
    );
  }

  return (
    <JourneyContainer
      api={api}
      productCode={params.get('product') ?? config.defaultProduct}
      journeyId={params.get('journeyId') ?? undefined}
      isAllowedRedirect={(u) => new URL(u, location.href).origin === location.origin}
      onComplete={(r) => setDoneId(r.journey.id)}
    />
  );
}
