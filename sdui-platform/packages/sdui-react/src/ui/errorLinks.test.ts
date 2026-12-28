import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { afterEach, describe, expect, it } from 'vitest';
import type { ComponentDef } from '../schema/types';
import { fieldId } from '../utils';
import { focusField } from '../utils/focus';
import { CheckboxGroup, RadioGroup } from './inputs/choices';
import { OPTIONS, rendererProps } from './testSupport';

afterEach(() => { document.body.innerHTML = ''; });

const radio = { id: 'kind', type: 'radio', bind: 'a.kind' } as ComponentDef;
const group = { id: 'tags', type: 'checkboxGroup', bind: 'a.tags' } as ComponentDef;

describe('A3: error links reach every kind of field', () => {
  it('a radio group has an element with the field id, and focusing it reaches the first radio', () => {
    document.body.innerHTML = renderToStaticMarkup(
      createElement(RadioGroup, rendererProps(radio, { options: OPTIONS, error: 'Required' })));
    expect(document.getElementById(fieldId('a.kind'))).not.toBeNull();
    expect(focusField('a.kind')).toBe(true);
    expect(document.activeElement).toBe(document.getElementById(`${fieldId('a.kind')}-0`));
  });

  it('a checkbox group has an element with the field id, and every checkbox is marked invalid', () => {
    document.body.innerHTML = renderToStaticMarkup(
      createElement(CheckboxGroup, rendererProps(group, { options: OPTIONS, error: 'Pick one' })));
    expect(document.getElementById(fieldId('a.tags'))).not.toBeNull();
    expect(document.querySelectorAll('input[aria-invalid="true"]').length).toBe(2);
    expect(focusField('a.tags')).toBe(true);
    expect(document.activeElement).toBe(document.getElementById(`${fieldId('a.tags')}-0`));
  });

  it('without an error nothing is marked invalid', () => {
    document.body.innerHTML = renderToStaticMarkup(
      createElement(CheckboxGroup, rendererProps(group, { options: OPTIONS })));
    expect(document.querySelectorAll('[aria-invalid]').length).toBe(0);
  });
});
