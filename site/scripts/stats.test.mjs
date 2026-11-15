import assert from 'node:assert/strict';
import { test } from 'node:test';
import { knownGapBudget, landingStats, refusalCategories } from '../src/lib/stats.mjs';

test('the known-gap budget is read as a whole number', () => {
  assert.equal(knownGapBudget('62\n'), 62);
  assert.throws(() => knownGapBudget('many'));
});

test('the refusal category count comes from the guide summary', () => {
  assert.equal(refusalCategories('## Summary\n\nThe enum has 10 categories.\n'), 10);
  assert.throws(() => refusalCategories('no summary'));
});

test('every landing number is a positive integer with a label and a source', () => {
  const stats = landingStats();
  assert.ok(stats.length >= 5);
  for (const { value, label, source } of stats) {
    assert.ok(Number.isInteger(value) && value > 0, label);
    assert.ok(label && source);
  }
});
