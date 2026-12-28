import { useCallback, useEffect, useRef, useState } from 'react';
import type { ActionDef, JourneyResponse, Values } from '../schema/types';
import { ApiError, type ApiClient } from '../api/client';
import { FormProvider, useForm } from '../form/FormContext';
import { RuntimeProvider, type Runtime } from '../runtime/RuntimeContext';
import { useI18n } from '../i18n/I18nProvider';
import { clearDataSourceCache } from '../data/useDataSource';
import { evalRule, isLogic } from '../rules/ruleEngine';
import { ScreenRenderer } from './ScreenRenderer';
import { AlertBox } from '../ui/shared/AlertBox';
import { Button } from '../ui/shared/Button';
import { Spinner } from '../ui/shared/Spinner';
import { ConfirmDialog } from '../ui/shared/ConfirmDialog';

// B5: stop polling a background step after this long and offer a retry
const PROCESSING_TIMEOUT_MS = 60000;
const UPDATE_REQUIRED = { key: 'error.updateRequired', default: 'Your app version cannot show this step. Please update the app and try again.' };

export interface JourneyContainerProps {
  api: ApiClient;
  productCode: string;
  channel?: string;
  journeyId?: string;   // resume
  context?: Values;     // e.g. campaign, prefill hints
  onComplete?(r: JourneyResponse): void;
  onExit?(): void;
  isAllowedRedirect?(url: string): boolean;
}

export function JourneyContainer(props: JourneyContainerProps) {
  const { api, productCode, channel = 'WEB', journeyId, context, onComplete, isAllowedRedirect } = props;
  const { locale, t } = useI18n();
  const [resp, setResp] = useState<JourneyResponse>();
  const [fatal, setFatal] = useState<string>();
  const started = useRef(false);
  const journeyRef = useRef<string>();      // B5: Retry resumes THIS journey instead of starting a new one
  const processingSince = useRef<number>(); // B5: when we began waiting for a background step

  const load = useCallback(async () => {
    setFatal(undefined);
    try {
      const id = journeyId ?? journeyRef.current;
      setResp(id ? await api.current(id) : await api.start({ productCode, channel, locale, context }));
    } catch (e) {
      setFatal(e instanceof ApiError && e.status === 426 ? t(UPDATE_REQUIRED) : t({ key: 'error.load', default: 'We could not load your application. Please try again.' }));
    }
  }, [api, journeyId, productCode, channel, locale]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => { if (!started.current) { started.current = true; void load(); } }, [load]);

  // async backend step → poll (replace with SSE when available). B5: give up after PROCESSING_TIMEOUT_MS.
  useEffect(() => {
    journeyRef.current = resp?.journey.id ?? journeyRef.current;
    if (resp?.status !== 'PROCESSING') { processingSince.current = undefined; return; }
    processingSince.current ??= Date.now();
    if (Date.now() - processingSince.current > PROCESSING_TIMEOUT_MS) {
      processingSince.current = undefined;
      setFatal(t({ key: 'journey.processingTimeout', default: 'This is taking longer than expected. Please try again.' }));
      return;
    }
    const h = setTimeout(() => api.current(resp.journey.id).then(setResp).catch(() => setFatal(t('error.generic'))), resp.pollAfterMs ?? 1500);
    return () => clearTimeout(h);
  }, [resp, api]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (resp?.status === 'REDIRECT' && resp.redirectUrl && (isAllowedRedirect?.(resp.redirectUrl) ?? false)) {
      window.location.assign(resp.redirectUrl); // allow-list prevents open redirects
    }
    if (resp?.status === 'COMPLETED') onComplete?.(resp);
  }, [resp]); // eslint-disable-line react-hooks/exhaustive-deps

  if (fatal) return <AlertBox severity="error" title={fatal}><Button onClick={() => void load()}>{t('common.retry')}</Button></AlertBox>;
  if (!resp || (resp.status === 'PROCESSING' && !resp.screen)) {
    return <div className="sdui-processing"><Spinner /><p>{t(resp?.message ?? { key: 'journey.processing', default: 'Please wait…' })}</p></div>;
  }
  // B5/B7: a background step failed for good (the server set the journey to ERROR)
  if (resp.status === 'ERROR') {
    return <AlertBox severity="error">{t(resp.message ?? { key: 'journey.error', default: 'We could not complete this step. Please contact support.' })}</AlertBox>;
  }
  if (!resp.screen) return null;

  return (
    // key = taskId → new Flowable task resets form state; same task merges (422 errors)
    <FormProvider key={resp.screen.taskId} screen={resp.screen} serverErrors={resp.errors}>
      <JourneyScreen response={resp} api={api} onResponse={setResp} onExit={props.onExit} />
    </FormProvider>
  );
}

const focusFirstError = () =>
  requestAnimationFrame(() => document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus());

function JourneyScreen({ response, api, onResponse, onExit }: {
  response: JourneyResponse; api: ApiClient; onResponse(r: JourneyResponse): void; onExit?(): void;
}) {
  const screen = response.screen!;
  const journeyId = response.journey.id;
  const form = useForm();
  const formRef = useRef(form);
  formRef.current = form;
  const { t, locale } = useI18n();
  const [dsVersion, setDsVersion] = useState(0);
  const [banner, setBanner] = useState<{ severity: 'error' | 'success'; text: string }>();
  const [pending, setPending] = useState<{ action: ActionDef; resolve(ok: boolean): void }>();

  // autosave
  useEffect(() => {
    const sec = screen.meta?.autosaveSec;
    if (!sec) return;
    const h = setInterval(() => void api.saveDraft(journeyId, formRef.current.values).catch(() => undefined), sec * 1000);
    return () => clearInterval(h);
  }, [screen.taskId]); // eslint-disable-line react-hooks/exhaustive-deps

  const call = async (fn: () => Promise<JourneyResponse>) => {
    formRef.current.setSubmitting(true);
    setBanner(undefined);
    try {
      onResponse(await fn());
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) { onResponse(await api.current(journeyId)); return; } // stale step
      if (e instanceof ApiError && e.status === 426) { setBanner({ severity: 'error', text: t(UPDATE_REQUIRED) }); return; }
      setBanner({ severity: 'error', text: t({ key: 'error.generic', default: 'Something went wrong. Please try again.' }) });
    } finally {
      formRef.current.setSubmitting(false);
    }
  };

  const execute = async (action: ActionDef) => {
    const f = formRef.current;
    switch (action.type) {
      case 'SUBMIT':
      case 'NAVIGATE':
        if (action.validate !== false && !f.validate()) { focusFirstError(); return; }
        return call(() => api.submit(journeyId, screen.taskId, screen.stepToken,
          { actionId: action.id, target: action.target, data: f.getSubmitData() }));
      case 'BACK':
        return call(() => api.back(journeyId, screen.taskId, screen.stepToken));
      case 'CALL_API':
        return call(() => api.action(journeyId, screen.taskId, screen.stepToken, action.id,
          { ...action.payload, data: f.getSubmitData() }));
      case 'SAVE_DRAFT':
        try {
          await api.saveDraft(journeyId, f.values);
          setBanner({ severity: 'success', text: t({ key: 'journey.draftSaved', default: 'Your progress has been saved.' }) });
        } catch { setBanner({ severity: 'error', text: t('error.generic') }); }
        return;
      case 'VALIDATE': f.validate(); return;
      case 'SET_VALUE':
        if (action.target) f.setValue(action.target, isLogic(action.value) ? evalRule(action.value, f.values, undefined) : action.value);
        return;
      case 'CLEAR_VALUE': if (action.target) f.setValue(action.target, undefined); return;
      case 'REFRESH_DATASOURCE': clearDataSourceCache(action.target); setDsVersion((v) => v + 1); return;
      case 'OPEN_URL': if (action.url) window.open(action.url, '_blank', 'noopener,noreferrer'); return;
      case 'CANCEL':
      case 'EXIT': onExit?.(); return;
    }
  };

  const runtime: Runtime = {
    journeyId, locale, dsVersion,
    dispatch: async (action) => {
      if (action.confirm) {
        const ok = await new Promise<boolean>((resolve) => setPending({ action, resolve }));
        setPending(undefined);
        if (!ok) return;
      }
      await execute(action);
    },
    upload: (file, docType) => api.upload(journeyId, file, docType),
    validateAsync: (ref, value, values) => api.validateAsync(journeyId, ref, value, values),
    getDataSource: (ref, params) => api.getDataSource(ref, params),
  };

  return (
    <RuntimeProvider value={runtime}>
      <ScreenRenderer screen={screen} banner={banner && <AlertBox severity={banner.severity}>{banner.text}</AlertBox>} />
      {pending?.action.confirm && (
        <ConfirmDialog
          open
          title={t(pending.action.confirm.title)}
          message={t(pending.action.confirm.message)}
          okLabel={t(pending.action.confirm.ok ?? 'common.ok')}
          cancelLabel={t(pending.action.confirm.cancel ?? 'common.cancel')}
          onClose={pending.resolve}
        />
      )}
    </RuntimeProvider>
  );
}
