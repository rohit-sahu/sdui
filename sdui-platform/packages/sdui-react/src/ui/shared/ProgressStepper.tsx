import type { ScreenDef } from '../../schema/types';
import { useI18n } from '../../i18n/I18nProvider';
import { cx } from '../../utils';

export function ProgressStepper({ progress }: { progress: NonNullable<ScreenDef['progress']> }) {
  const { t } = useI18n();
  const pct = Math.round((progress.current / Math.max(progress.total, 1)) * 100);
  return (
    <nav className="sdui-progress" aria-label={t({ key: 'progress.label', default: 'Progress' })}>
      {progress.steps?.length ? (
        <ol className="sdui-stepper">
          {progress.steps.map((s, i) => (
            <li key={i} className={cx(i + 1 < progress.current && 'is-done', i + 1 === progress.current && 'is-active')}
              aria-current={i + 1 === progress.current ? 'step' : undefined}>{t(s)}</li>
          ))}
        </ol>
      ) : (
        <div className="sdui-progressbar" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={pct}
          aria-valuetext={t({ key: 'progress.text', default: 'Step {c} of {n}', params: { c: progress.current, n: progress.total } })}>
          <span style={{ width: `${pct}%` }} />
        </div>
      )}
      {progress.label && <span className="sdui-progress__label">{t(progress.label)}</span>}
    </nav>
  );
}
