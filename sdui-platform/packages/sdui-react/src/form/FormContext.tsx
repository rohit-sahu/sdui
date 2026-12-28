import { createContext, useContext, useEffect, useMemo, useReducer, useRef, type ReactNode } from 'react';
import type { ComponentDef, I18nText, ScreenDef, ServerFieldError, Values } from '../schema/types';
import { deepMerge, getIn, joinPath, setIn } from '../utils';
import { collectSubmitData, validateTree } from '../validation';

interface FormState {
  values: Values;
  errors: Record<string, I18nText>;
  touched: Record<string, true>;
  submitting: boolean;
  submitAttempts: number;
}
type Act =
  | { type: 'SET_VALUE'; path: string; value: unknown }
  | { type: 'SET_FIELD_ERROR'; path: string; error: I18nText | null }
  | { type: 'SET_ERRORS'; errors: Record<string, I18nText>; attempt?: boolean }
  | { type: 'TOUCH'; path: string }
  | { type: 'MERGE_SERVER'; values?: Values; errors?: Record<string, I18nText> }
  | { type: 'SUBMITTING'; value: boolean };

function reducer(s: FormState, a: Act): FormState {
  switch (a.type) {
    case 'SET_VALUE': return { ...s, values: setIn(s.values, a.path, a.value) };
    case 'SET_FIELD_ERROR': {
      const errors = { ...s.errors };
      if (a.error) errors[a.path] = a.error; else delete errors[a.path];
      return { ...s, errors };
    }
    case 'SET_ERRORS': return { ...s, errors: a.errors, submitAttempts: s.submitAttempts + (a.attempt ? 1 : 0) };
    case 'TOUCH': return s.touched[a.path] ? s : { ...s, touched: { ...s.touched, [a.path]: true } };
    case 'MERGE_SERVER':
      return { ...s, values: a.values ? deepMerge(s.values, a.values) : s.values, errors: a.errors ?? s.errors };
    case 'SUBMITTING': return { ...s, submitting: a.value };
  }
}

const toErrorMap = (e?: ServerFieldError[]) =>
  e ? Object.fromEntries(e.map((x) => [x.path, x.message])) as Record<string, I18nText> : undefined;

function buildInitialValues(screen: ScreenDef): Values {
  let values: Values = structuredClone(screen.data ?? {});
  const visit = (defs: ComponentDef[] = [], prefix = '') => defs.forEach((def) => {
    const path = def.bind ? joinPath(prefix, def.bind) : undefined;
    if (path && getIn(values, path) === undefined) {
      if (def.type === 'repeater') {
        const min = Number(def.props?.minItems ?? 0);
        if (min) values = setIn(values, path, Array.from({ length: min }, () => structuredClone(def.props?.itemDefault ?? {})));
      } else if (def.defaultValue !== undefined) {
        values = setIn(values, path, def.defaultValue);
      }
    }
    if (def.type !== 'repeater') visit(def.components, prefix);
  });
  visit(screen.sections);
  return values;
}

export interface FormApi extends FormState {
  screen: ScreenDef;
  setValue(path: string, value: unknown): void;
  setFieldError(path: string, error: I18nText | null): void;
  touch(path: string): void;
  setSubmitting(v: boolean): void;
  validate(): boolean;
  getSubmitData(): Values;
}

const Ctx = createContext<FormApi | null>(null);

export function FormProvider({ screen, serverErrors, children }: { screen: ScreenDef; serverErrors?: ServerFieldError[]; children: ReactNode }) {
  const [state, dispatch] = useReducer(reducer, undefined, (): FormState => ({
    values: buildInitialValues(screen), errors: toErrorMap(serverErrors) ?? {}, touched: {}, submitting: false, submitAttempts: 0,
  }));
  const ref = useRef(state);
  ref.current = state;

  // Same task re-rendered by server (422 errors, recalculation) → merge, keep user input
  const first = useRef(true);
  useEffect(() => {
    if (first.current) { first.current = false; return; }
    dispatch({ type: 'MERGE_SERVER', values: screen.data, errors: toErrorMap(serverErrors) });
  }, [screen, serverErrors]);

  const api = useMemo<FormApi>(() => ({
    ...state,
    screen,
    setValue: (path, value) => dispatch({ type: 'SET_VALUE', path, value }),
    setFieldError: (path, error) => dispatch({ type: 'SET_FIELD_ERROR', path, error }),
    touch: (path) => dispatch({ type: 'TOUCH', path }),
    setSubmitting: (value) => dispatch({ type: 'SUBMITTING', value }),
    validate: () => {
      const errors = validateTree(screen.sections, ref.current.values);
      dispatch({ type: 'SET_ERRORS', errors, attempt: true });
      return Object.keys(errors).length === 0;
    },
    getSubmitData: () => collectSubmitData(screen.sections, ref.current.values),
  }), [state, screen]);

  return <Ctx.Provider value={api}>{children}</Ctx.Provider>;
}

export function useForm(): FormApi {
  const f = useContext(Ctx);
  if (!f) throw new Error('useForm must be used inside <FormProvider>');
  return f;
}
