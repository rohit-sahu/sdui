import type { MouseEvent } from 'react';
import type { I18nText } from '../../schema/types';
import { useI18n } from '../../i18n/I18nProvider';
import { fieldId } from '../../utils';
import { focusField } from '../../utils/focus';

export function ErrorSummary({ errors }: { errors: Record<string, I18nText> }) {
  const { t } = useI18n();
  const entries = Object.entries(errors);
  if (!entries.length) return null;
  return (
    <div className="sdui-alert sdui-alert--error sdui-error-summary" role="alert">
      <strong>{t({ key: 'validation.summary', default: 'Please fix {n} error(s)', params: { n: entries.length } })}</strong>
      <ul>
        {entries.map(([path, msg]) => (
          <li key={path}>
            {/* A3: focus the field (also inside a radio group, checkbox group or repeater). Without a match the plain anchor still works. */}
            <a href={`#${fieldId(path)}`} onClick={(e: MouseEvent<HTMLAnchorElement>) => { if (focusField(path)) e.preventDefault(); }}>{t(msg)}</a>
          </li>
        ))}
      </ul>
    </div>
  );
}
