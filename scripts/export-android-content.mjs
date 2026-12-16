import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { CATEGORIES, WORD_BANK } from '../src/data/wordBank.js';
import { WORD_PAIRS } from '../src/data/wordPairs.js';
import { LANGUAGES, translations } from '../src/i18n/translations.js';

export const SCHEMA_VERSION = 1;
export const SUPPORTED_LOCALE_CODES = ['ar', 'fr', 'en', 'it'];

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
export const REPO_ROOT = path.resolve(__dirname, '..');
export const DEFAULT_OUTPUT_PATH = path.join(
  REPO_ROOT,
  'android-course',
  'app',
  'src',
  'main',
  'assets',
  'word_packs.json',
);

function assert(condition, message) {
  if (!condition) {
    throw new Error(message);
  }
}

function assertNonEmptyString(value, message) {
  assert(typeof value === 'string' && value.trim().length > 0, message);
}

function formatEntryId(categoryId, kind, zeroBasedIndex) {
  return `${categoryId}:${kind}:${String(zeroBasedIndex + 1).padStart(3, '0')}`;
}

export function buildAndroidContentPayload() {
  const languageCodes = LANGUAGES.map((lang) => lang.code);
  assert(
    languageCodes.length === SUPPORTED_LOCALE_CODES.length &&
      SUPPORTED_LOCALE_CODES.every((code, idx) => languageCodes[idx] === code),
    `Expected locales [${SUPPORTED_LOCALE_CODES.join(', ')}], got [${languageCodes.join(', ')}]`,
  );

  for (const code of SUPPORTED_LOCALE_CODES) {
    assert(translations[code], `Missing translations for locale '${code}'`);
    assert(translations[code].categories, `Missing category translations for locale '${code}'`);
  }

  const globalCategory = CATEGORIES.find((item) => item.id === 'global');
  assert(globalCategory, "Missing 'global' entry in CATEGORIES");

  const categoryMetaMap = new Map();
  for (const item of CATEGORIES) {
    assertNonEmptyString(item.id, 'Category id must be non-empty');
    assertNonEmptyString(item.emoji, `Category '${item.id}' emoji must be non-empty`);
    assert(!categoryMetaMap.has(item.id), `Duplicate category id '${item.id}' in CATEGORIES`);
    categoryMetaMap.set(item.id, item);
  }

  const orderedCategoryIds = CATEGORIES.map((item) => item.id).filter((id) => id !== 'global');
  const bankKeys = Object.keys(WORD_BANK);
  const pairKeys = Object.keys(WORD_PAIRS);

  assert(
    orderedCategoryIds.length === bankKeys.length &&
      bankKeys.every((id) => orderedCategoryIds.includes(id)),
    'CATEGORIES and WORD_BANK keys do not match',
  );
  assert(
    orderedCategoryIds.length === pairKeys.length &&
      pairKeys.every((id) => orderedCategoryIds.includes(id)),
    'CATEGORIES and WORD_PAIRS keys do not match',
  );

  const buildLabels = (categoryId) => {
    const labels = {};
    for (const code of SUPPORTED_LOCALE_CODES) {
      const label = translations[code].categories[categoryId];
      assertNonEmptyString(label, `Missing label for category '${categoryId}' in locale '${code}'`);
      labels[code] = label;
    }
    return labels;
  };

  const categories = orderedCategoryIds.map((categoryId) => {
    const meta = categoryMetaMap.get(categoryId);
    const bank = WORD_BANK[categoryId];
    const pairs = WORD_PAIRS[categoryId];

    assert(bank && typeof bank === 'object', `Missing WORD_BANK entry for '${categoryId}'`);
    assert(Array.isArray(pairs) && pairs.length > 0, `Missing WORD_PAIRS entries for '${categoryId}'`);

    const lengths = SUPPORTED_LOCALE_CODES.map((code) => {
      assert(Array.isArray(bank[code]), `Missing word array for '${categoryId}.${code}'`);
      return bank[code].length;
    });
    assert(lengths[0] > 0, `Empty classic word list in '${categoryId}'`);
    assert(
      lengths.every((len) => len === lengths[0]),
      `Mismatched classic word counts in '${categoryId}': ${lengths.join(', ')}`,
    );

    const classicWords = [];
    for (let i = 0; i < lengths[0]; i += 1) {
      const words = {};
      for (const code of SUPPORTED_LOCALE_CODES) {
        const word = bank[code][i];
        assertNonEmptyString(word, `Empty classic word at '${categoryId}.${code}[${i}]'`);
        words[code] = word;
      }
      classicWords.push({
        id: formatEntryId(categoryId, 'classic', i),
        words,
      });
    }

    const undercoverPairs = pairs.map((pair, i) => {
      const first = {};
      const second = {};
      for (const code of SUPPORTED_LOCALE_CODES) {
        const tuple = pair[code];
        assert(
          Array.isArray(tuple) && tuple.length === 2,
          `Invalid undercover pair tuple at '${categoryId}.${code}[${i}]'`,
        );
        const [firstWord, secondWord] = tuple;
        assertNonEmptyString(firstWord, `Empty first pair word at '${categoryId}.${code}[${i}]'`);
        assertNonEmptyString(secondWord, `Empty second pair word at '${categoryId}.${code}[${i}]'`);
        assert(
          firstWord !== secondWord,
          `Identical pair words at '${categoryId}.${code}[${i}]': '${firstWord}'`,
        );
        first[code] = firstWord;
        second[code] = secondWord;
      }
      return {
        id: formatEntryId(categoryId, 'pair', i),
        first,
        second,
      };
    });

    return {
      id: categoryId,
      emoji: meta.emoji,
      labels: buildLabels(categoryId),
      classicWords,
      undercoverPairs,
    };
  });

  return {
    schemaVersion: SCHEMA_VERSION,
    locales: LANGUAGES.map(({ code, label }) => ({ code, label })),
    allCategory: {
      id: globalCategory.id,
      emoji: globalCategory.emoji,
      labels: buildLabels(globalCategory.id),
    },
    categories,
  };
}

export function serializeAndroidContent(payload = buildAndroidContentPayload()) {
  return `${JSON.stringify(payload, null, 2)}\n`;
}

function parseArgs(argv) {
  let outPath = DEFAULT_OUTPUT_PATH;
  let checkOnly = false;
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--check') {
      checkOnly = true;
    } else if (arg === '--out') {
      const next = argv[i + 1];
      if (!next) throw new Error('Missing path after --out');
      outPath = path.resolve(process.cwd(), next);
      i += 1;
    } else {
      throw new Error(`Unknown argument: ${arg}`);
    }
  }
  return { outPath, checkOnly };
}

function main() {
  const { outPath, checkOnly } = parseArgs(process.argv.slice(2));
  const payload = buildAndroidContentPayload();
  const json = serializeAndroidContent(payload);

  if (checkOnly) {
    if (!fs.existsSync(outPath)) {
      throw new Error(`Exported file does not exist: ${outPath}`);
    }
    const existing = fs.readFileSync(outPath, 'utf8');
    if (existing !== json) {
      throw new Error(`Exported file is out of date: ${outPath}`);
    }
    console.log(`Verified up-to-date Android content asset at ${outPath}`);
    return;
  }

  fs.mkdirSync(path.dirname(outPath), { recursive: true });
  fs.writeFileSync(outPath, json, 'utf8');

  const classicCount = payload.categories.reduce((sum, cat) => sum + cat.classicWords.length, 0);
  const pairCount = payload.categories.reduce((sum, cat) => sum + cat.undercoverPairs.length, 0);
  console.log(
    `Exported ${payload.categories.length} categories (${classicCount} classic words, ${pairCount} undercover pairs) to ${outPath}`,
  );
}

const isDirectExecution = process.argv[1] && path.resolve(process.argv[1]) === __filename;
if (isDirectExecution) {
  main();
}
