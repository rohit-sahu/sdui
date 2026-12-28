import { afterEach, describe, expect, it } from 'vitest';
import { focusField } from './focus';

afterEach(() => { document.body.innerHTML = ''; });

describe('A3: focusField', () => {
  it('focuses a control that carries the id', () => {
    document.body.innerHTML = '<input id="f-name" />';
    expect(focusField('name')).toBe(true);
    expect(document.activeElement).toBe(document.getElementById('f-name'));
  });

  it('focuses the first control inside a wrapper', () => {
    document.body.innerHTML = '<div id="f-a-kind"><input id="x1" type="radio" /><input id="x2" type="radio" /></div>';
    expect(focusField('a.kind')).toBe(true);
    expect(document.activeElement).toBe(document.getElementById('x1'));
  });

  it('skips disabled controls', () => {
    document.body.innerHTML = '<div id="f-g"><input id="x1" disabled /><input id="x2" /></div>';
    expect(focusField('g')).toBe(true);
    expect(document.activeElement).toBe(document.getElementById('x2'));
  });

  it('focuses a wrapper that has no control and makes it focusable', () => {
    document.body.innerHTML = '<fieldset id="f-nominees"><p>no controls</p></fieldset>';
    expect(focusField('nominees')).toBe(true);
    const el = document.getElementById('f-nominees');
    expect(el?.getAttribute('tabindex')).toBe('-1');
    expect(document.activeElement).toBe(el);
  });

  it('returns false when no element has the id', () => {
    document.body.innerHTML = '<input id="f-other" />';
    expect(focusField('missing.path')).toBe(false);
  });
});
