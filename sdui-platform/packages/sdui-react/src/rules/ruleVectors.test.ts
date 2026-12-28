// @vitest-environment node
// This file reads a file from disk and builds a path from import.meta.url, which does not work in the jsdom environment.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';
import jsonLogic from 'json-logic-js';
import './ruleEngine'; // registers the custom operators

type Vector = { name: string; rule: unknown; data: unknown; expected: unknown };

// Same file the backend RulesTest reads. Override with SDUI_RULE_VECTORS if the repos are separate.
const file =
  process.env.SDUI_RULE_VECTORS ??
  fileURLToPath(new URL('../../../../../sdui-backend/src/test/resources/rule-vectors.json', import.meta.url));
const vectors = JSON.parse(readFileSync(file, 'utf8')) as Vector[];

describe('shared rule vectors (R1)', () => {
  for (const v of vectors) {
    it(v.name, () => {
      const actual = jsonLogic.apply(v.rule as any, v.data as any);
      if (typeof v.expected === 'number') {
        expect(actual).toBeCloseTo(v.expected, 9);
      } else {
        expect(actual).toEqual(v.expected);
      }
    });
  }
});
