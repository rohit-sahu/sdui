import type { ReactNode } from 'react';

export type Severity = 'info' | 'success' | 'warning' | 'error';

export function AlertBox({ severity = 'info', title, children }: { severity?: Severity; title?: ReactNode; children?: ReactNode }) {
  return (
    <div className={`sdui-alert sdui-alert--${severity}`} role={severity === 'error' ? 'alert' : 'status'}>
      {title && <strong className="sdui-alert__title">{title}</strong>}
      {children && <div className="sdui-alert__body">{children}</div>}
    </div>
  );
}
