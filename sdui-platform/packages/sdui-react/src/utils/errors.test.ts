import { describe, expect, it } from 'vitest';
import type { ComponentDef } from '../schema/types';
import { hasErrorIn } from './errors';

const defs = (x: unknown) => x as ComponentDef[];

describe('F5: hasErrorIn', () => {
  it('finds an error on a direct child', () => {
    expect(hasErrorIn(defs([{ id: 'a', type: 'text', bind: 'x' }]), '', { x: 'bad' })).toBe(true);
  });

  it('finds an error below a container without a bind', () => {
    const tree = defs([{ id: 'c', type: 'card', components: [{ id: 'y', type: 'text', bind: 'a.y' }] }]);
    expect(hasErrorIn(tree, '', { 'a.y': 'bad' })).toBe(true);
  });

  it('ignores errors for other paths', () => {
    expect(hasErrorIn(defs([{ id: 'a', type: 'text', bind: 'x' }]), '', { z: 'bad' })).toBe(false);
  });

  it('does not match a path that only shares a prefix', () => {
    expect(hasErrorIn(defs([{ id: 'a', type: 'text', bind: 'x' }]), '', { 'xy': 'bad' })).toBe(false);
  });

  it('finds an error inside a repeater item', () => {
    const tree = defs([{ id: 'n', type: 'repeater', bind: 'nominees', components: [{ id: 'nm', type: 'text', bind: 'name' }] }]);
    expect(hasErrorIn(tree, '', { 'nominees.1.name': 'bad' })).toBe(true);
    expect(hasErrorIn(tree, '', { nominees: 'at least one' })).toBe(true);
  });

  it('respects the container prefix (a section inside a repeater item)', () => {
    const tree = defs([{ id: 'nm', type: 'text', bind: 'name' }]);
    expect(hasErrorIn(tree, 'nominees.0', { 'nominees.0.name': 'bad' })).toBe(true);
    expect(hasErrorIn(tree, 'nominees.0', { 'nominees.1.name': 'bad' })).toBe(false);
  });

  it('is false when there are no errors', () => {
    expect(hasErrorIn(defs([{ id: 'a', type: 'text', bind: 'x' }]), '', {})).toBe(false);
  });
});
