import { useEffect, useRef, type ReactNode } from 'react';
import type { ScreenDef } from '../schema/types';
import { useForm } from '../form/FormContext';
import { useI18n } from '../i18n/I18nProvider';
import { useRuntime } from '../runtime/RuntimeContext';
import { DynamicComponent } from './DynamicComponent';
import { Grid } from '../ui/shared/Grid';
import { ActionBar } from '../ui/shared/ActionBar';
import { ProgressStepper } from '../ui/shared/ProgressStepper';
import { ErrorSummary } from '../ui/shared/ErrorSummary';
import { cx } from '../utils';

export function ScreenRenderer({ screen, banner }: { screen: ScreenDef; banner?: ReactNode }) {
  const form = useForm();
  const { t } = useI18n();
  const runtime = useRuntime();
  const headingRef = useRef<HTMLHeadingElement>(null);
  const primary = screen.actions?.find((a) => a.type === 'SUBMIT' && (a.variant ?? 'primary') === 'primary');

  useEffect(() => { headingRef.current?.focus(); }, [screen.taskId]); // announce new screen to screen readers

  return (
    <form
      className={cx('sdui-screen', screen.meta?.theme && `theme-${screen.meta.theme}`)}
      data-screen={screen.screenId}
      noValidate
      onSubmit={(e) => { e.preventDefault(); if (primary) void runtime.dispatch(primary); }}
    >
      {screen.progress && <ProgressStepper progress={screen.progress} />}
      <header className="sdui-screen__header">
        <h1 ref={headingRef} tabIndex={-1}>{t(screen.title)}</h1>
        {screen.subtitle && <p className="sdui-screen__subtitle">{t(screen.subtitle)}</p>}
      </header>
      {banner}
      {form.submitAttempts > 0 && <ErrorSummary errors={form.errors} />}
      <Grid columns={screen.layout?.columns ?? 1}>
        {screen.sections.map((s) => <DynamicComponent key={s.id} def={s} />)}
      </Grid>
      {!!screen.actions?.length && <ActionBar actions={screen.actions} primaryId={primary?.id} />}
    </form>
  );
}
