import type { I18nText } from '../../schema/types';
import { useI18n } from '../../i18n/I18nProvider';
import { fieldId } from '../../utils';

export function ErrorSummary({ errors }: { errors: Record<string, I18nText> }) {
  const { t } = useI18n();
  const entries = Object.entries(errors);
  if (!entries.length) return null;
  return (
    <div className="sdui-alert sdui-alert--error sdui-error-summary" role="alert">
      <strong>{t({ key: 'validation.summary', default: 'Please fix {n} error(s)', params: { n: entries.length } })}</strong>
      <ul>{entries.map(([path, msg]) => <li key={path}><a href={`#${fieldId(path)}`}>{t(msg)}</a></li>)}</ul>
    </div>
  );
}
