import { createElement, type ReactElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import axe from 'axe-core';
import { afterEach, describe, expect, it } from 'vitest';
import type { ComponentDef } from '../schema/types';
import { Checkbox, CheckboxGroup, RadioGroup } from './inputs/choices';
import { TextInput } from './inputs/TextInput';
import { OPTIONS, rendererProps } from './testSupport';

afterEach(() => { document.body.innerHTML = ''; });

// A deliberately small rule set. These are the rules that work in jsdom and describe labels, ids and ARIA correctness.
// Colour contrast and layout rules need a real browser (Playwright, still open under F15).
const RULES = ['duplicate-id', 'duplicate-id-aria', 'label', 'aria-valid-attr', 'aria-valid-attr-value',
  'aria-allowed-attr', 'aria-required-attr', 'aria-roles', 'button-name'];

async function violationsOf(el: ReactElement): Promise<string[]> {
  document.body.innerHTML = renderToStaticMarkup(el);
  const r = await axe.run(document.body, { runOnly: { type: 'rule', values: RULES } });
  return r.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html).join(' | ')}`);
}

const def = (type: string, bind: string) => ({ id: bind.replace(/\W/g, ''), type, bind }) as ComponentDef;

describe('F15/V10: input components have no label, id or ARIA violations', () => {
  it('text input, with and without an error', async () => {
    expect(await violationsOf(createElement(TextInput, rendererProps(def('text', 'a.name'))))).toEqual([]);
    expect(await violationsOf(createElement(TextInput,
      rendererProps(def('text', 'a.name'), { error: 'Required', helpText: 'Your legal name', required: true })))).toEqual([]);
  });

  it('currency input', async () => {
    expect(await violationsOf(createElement(TextInput, rendererProps(def('currency', 'loan.amount'), { value: 200000 })))).toEqual([]);
  });

  it('radio group, with and without an error', async () => {
    expect(await violationsOf(createElement(RadioGroup, rendererProps(def('radio', 'a.kind'), { options: OPTIONS })))).toEqual([]);
    expect(await violationsOf(createElement(RadioGroup,
      rendererProps(def('radio', 'a.kind'), { options: OPTIONS, error: 'Required', helpText: 'Pick one' })))).toEqual([]);
  });

  it('checkbox group, with and without an error', async () => {
    expect(await violationsOf(createElement(CheckboxGroup, rendererProps(def('checkboxGroup', 'a.tags'), { options: OPTIONS })))).toEqual([]);
    expect(await violationsOf(createElement(CheckboxGroup,
      rendererProps(def('checkboxGroup', 'a.tags'), { options: OPTIONS, error: 'Pick one' })))).toEqual([]);
  });

  it('single checkbox, with and without an error', async () => {
    expect(await violationsOf(createElement(Checkbox, rendererProps(def('checkbox', 'c.terms'))))).toEqual([]);
    expect(await violationsOf(createElement(Checkbox, rendererProps(def('checkbox', 'c.terms'), { error: 'You must agree', required: true })))).toEqual([]);
  });

  it('the harness itself catches a real problem (an input with no label)', async () => {
    document.body.innerHTML = '<input id="x" type="text" />';
    const r = await axe.run(document.body, { runOnly: { type: 'rule', values: RULES } });
    expect(r.violations.map((v) => v.id)).toContain('label');
  });
});
