import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

import {
  DEFAULT_OUTPUT_PATH,
  SCHEMA_VERSION,
  SUPPORTED_LOCALE_CODES,
  buildAndroidContentPayload,
  serializeAndroidContent,
} from './export-android-content.mjs';
import { CATEGORIES, WORD_BANK } from '../src/data/wordBank.js';
import { WORD_PAIRS } from '../src/data/wordPairs.js';
import { translations } from '../src/i18n/translations.js';

test('exported payload includes all categories and valid schema', () => {
  const payload = buildAndroidContentPayload();
  const expectedCategories = CATEGORIES.filter((item) => item.id !== 'global');

  assert.equal(payload.schemaVersion, SCHEMA_VERSION);
  assert.deepEqual(
    payload.locales.map((locale) => locale.code),
    SUPPORTED_LOCALE_CODES,
  );
  assert.equal(payload.allCategory.id, 'global');
  assert.equal(payload.categories.length, expectedCategories.length);
  assert.deepEqual(
    payload.categories.map((cat) => cat.id),
    expectedCategories.map((cat) => cat.id),
  );

  const seenEntryIds = new Set();
  for (const category of payload.categories) {
    assert.deepEqual(Object.keys(category.labels).sort(), [...SUPPORTED_LOCALE_CODES].sort());
    for (const code of SUPPORTED_LOCALE_CODES) {
      assert.equal(category.labels[code], translations[code].categories[category.id]);
    }

    const expectedClassicCount = WORD_BANK[category.id].ar.length;
    assert.equal(category.classicWords.length, expectedClassicCount);
    category.classicWords.forEach((entry, index) => {
      assert.ok(!seenEntryIds.has(entry.id), `Duplicate entry id ${entry.id}`);
      seenEntryIds.add(entry.id);
      assert.deepEqual(Object.keys(entry.words).sort(), [...SUPPORTED_LOCALE_CODES].sort());
      for (const code of SUPPORTED_LOCALE_CODES) {
        assert.equal(entry.words[code], WORD_BANK[category.id][code][index]);
      }
    });

    const expectedPairs = WORD_PAIRS[category.id];
    assert.equal(category.undercoverPairs.length, expectedPairs.length);
    category.undercoverPairs.forEach((pair, index) => {
      assert.ok(!seenEntryIds.has(pair.id), `Duplicate entry id ${pair.id}`);
      seenEntryIds.add(pair.id);
      assert.deepEqual(Object.keys(pair.first).sort(), [...SUPPORTED_LOCALE_CODES].sort());
      assert.deepEqual(Object.keys(pair.second).sort(), [...SUPPORTED_LOCALE_CODES].sort());
      for (const code of SUPPORTED_LOCALE_CODES) {
        assert.equal(pair.first[code], expectedPairs[index][code][0]);
        assert.equal(pair.second[code], expectedPairs[index][code][1]);
        assert.notEqual(pair.first[code], pair.second[code]);
      }
    });
  }
});

test('content export is deterministic and matches committed Android asset', () => {
  const firstRun = serializeAndroidContent(buildAndroidContentPayload());
  const secondRun = serializeAndroidContent(buildAndroidContentPayload());
  assert.equal(firstRun, secondRun);

  const assetText = fs.readFileSync(DEFAULT_OUTPUT_PATH, 'utf8');
  assert.equal(assetText, firstRun);
});
