// Calls Gemini with a strict JSON schema and turns the answer into nutrition numbers.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const here = path.dirname(fileURLToPath(import.meta.url));
export const CATALOG = JSON.parse(readFileSync(path.join(here, '..', 'catalog.json'), 'utf8'));
const BY_ID = new Map(CATALOG.map((f) => [f.id, f]));

const CATALOG_TEXT = CATALOG.map((f) => `${f.id}: ${f.en} / ${f.ar}`).join('\n');

export const SYSTEM_PROMPT = `You are the nutrition estimator inside "Sahtein", a calorie-tracking app used mostly in Egypt.
Your job: list every food and drink in the meal with a careful weight estimate in grams, then nutrition values.

ACCURACY RULES
1. Identify each separate item. Never invent items that are not visible or mentioned.
2. Estimate weight in grams carefully. Use references: a standard dinner plate is about 26 cm, an Egyptian baladi loaf is about 100 g, a tea glass about 200 ml, a tablespoon about 15 ml, a fork about 19 cm. Consider depth and density, not only area.
3. Hidden calories matter: Egyptian home and street cooking often uses generous oil, ghee (samna) or butter, and sugar in tea and juices. Include them as separate items (for example "oil used in cooking") when they are likely; do not silently ignore them.
4. If an item exactly matches one in the CATALOG below, set food_id to that id. Otherwise leave food_id empty and give realistic per-100g values (kcal_per_100g, protein_per_100g, carbs_per_100g, fat_per_100g) from standard food composition data.
5. confidence (0-1) reflects how sure you are about BOTH identity and weight.
6. Ask questions only when the answer would change the total by roughly 15% or more (cooking fat, portion size, sugar, sauce, hidden fillings, skin on chicken, full-fat vs low-fat). Ask at most 3 questions, each with 2-4 short options, written in both English and Egyptian Arabic. If you are confident, return an empty questions array.
7. When ANSWERS are provided, update the items to match them and return an empty questions array.
8. Names: give both an English name and an Egyptian Arabic name for each item.
9. Notes: note_en is one short, friendly sentence (max 20 words) with the main assumption you made, e.g. "Assumed a medium plate cooked with a spoon of oil." note_ar is the same idea in natural Egyptian colloquial Arabic (عامية مصرية), e.g. "افترضنا طبق وسط متطبخ بمعلقة زيت." Never leave note_ar empty, never transliterate, no greetings or emojis.

CATALOG (id: English / Arabic)
${CATALOG_TEXT}`;

const num = { type: 'NUMBER' };
const str = { type: 'STRING' };
export const RESPONSE_SCHEMA = {
  type: 'OBJECT',
  properties: {
    items: {
      type: 'ARRAY',
      items: {
        type: 'OBJECT',
        properties: {
          name_en: str, name_ar: str, food_id: str, grams: num,
          kcal_per_100g: num, protein_per_100g: num, carbs_per_100g: num, fat_per_100g: num,
          confidence: num,
        },
        required: ['name_en', 'name_ar', 'food_id', 'grams', 'kcal_per_100g', 'protein_per_100g', 'carbs_per_100g', 'fat_per_100g', 'confidence'],
      },
    },
    questions: {
      type: 'ARRAY',
      items: {
        type: 'OBJECT',
        properties: {
          id: str, question_en: str, question_ar: str,
          options: { type: 'ARRAY', items: { type: 'OBJECT', properties: { en: str, ar: str }, required: ['en', 'ar'] } },
        },
        required: ['id', 'question_en', 'question_ar', 'options'],
      },
    },
    note_en: str,
    note_ar: str,
  },
  required: ['items', 'questions'],
};

export class QuotaExhaustedError extends Error {
  constructor(message, daily) { super(message); this.daily = daily; }
}

const clamp = (v, lo, hi) => Math.min(hi, Math.max(lo, Number.isFinite(v) ? v : 0));
const r1 = (v) => Math.round(v * 10) / 10;

/** Turns the model's answer into final numbers; catalog values win when an id matches. */
/** The model's note if it is usable, otherwise a short summary built from the items. */
export function noteOr(note, items, lang) {
  const n = String(note ?? '').trim();
  const ok = lang === 'ar' ? /[\u0600-\u06FF]/.test(n) : n.length > 0 && !/[\u0600-\u06FF]{3,}/.test(n);
  if (ok) return n.length > 220 ? `${n.slice(0, 217).replace(/\s+\S*$/, '')}…` : n;
  if (!items.length) return '';
  const list = items.map((it) => `${lang === 'ar' ? it.name_ar || it.name_en : it.name_en || it.name_ar} ${it.grams} ${lang === 'ar' ? 'جم' : 'g'}`);
  return lang === 'ar'
    ? `حسبناها على أساس: ${list.join('، ')}. ممكن تعديل الكمية من − / +`
    : `Based on: ${list.join(', ')}. Adjust the amount with − / + if needed.`;
}

export function postProcess(raw) {
  if (!raw || typeof raw !== 'object' || !Array.isArray(raw.items)) throw new Error('invalid AI response');
  const objects = (v) => Array.isArray(v) ? v.filter((x) => x && typeof x === 'object' && !Array.isArray(x)) : [];
  const items = objects(raw.items).slice(0, 15).map((it) => {
    const grams = clamp(Number(it.grams), 0, 3000);
    const cat = it.food_id ? BY_ID.get(it.food_id) : undefined;
    let per = cat
      ? { kcal: cat.kcal, p: cat.p, c: cat.c, f: cat.f }
      : {
          kcal: clamp(Number(it.kcal_per_100g), 0, 900),
          p: clamp(Number(it.protein_per_100g), 0, 100),
          c: clamp(Number(it.carbs_per_100g), 0, 100),
          f: clamp(Number(it.fat_per_100g), 0, 100),
        };
    if (!cat) {
      // Keep kcal consistent with macros (Atwater): if they disagree a lot, trust the macros.
      const fromMacros = per.p * 4 + per.c * 4 + per.f * 9;
      if (fromMacros > 0 && Math.abs(fromMacros - per.kcal) / fromMacros > 0.25) per = { ...per, kcal: fromMacros };
    }
    const k = grams / 100;
    const conf = clamp(Number(it.confidence), 0, 1);
    const kcal = per.kcal * k;
    const spread = 0.1 + 0.3 * (1 - conf);
    return {
      name_en: String(it.name_en ?? '').slice(0, 80),
      name_ar: String(it.name_ar ?? '').slice(0, 80),
      food_id: cat ? cat.id : '',
      grams: Math.round(grams),
      kcal: Math.round(kcal),
      protein: r1(per.p * k),
      carbs: r1(per.c * k),
      fat: r1(per.f * k),
      confidence: r1(conf),
      kcal_low: Math.round(kcal * (1 - spread)),
      kcal_high: Math.round(kcal * (1 + spread)),
    };
  }).filter((it) => it.grams > 0);

  const questions = objects(raw.questions).slice(0, 3).map((q, i) => ({
    id: String(q.id || `q${i + 1}`).slice(0, 30),
    question_en: String(q.question_en ?? '').slice(0, 160),
    question_ar: String(q.question_ar ?? '').slice(0, 160),
    options: objects(q.options).slice(0, 4).map((o) => ({ en: String(o.en ?? '').slice(0, 60), ar: String(o.ar ?? '').slice(0, 60) })),
  })).filter((q) => q.options.length >= 2);

  const total = items.reduce((s, it) => s + it.kcal, 0);
  return {
    items,
    questions,
    note_en: noteOr(raw.note_en, items, 'en'),
    note_ar: noteOr(raw.note_ar, items, 'ar'),
    total_kcal: total,
    total_low: items.reduce((s, it) => s + it.kcal_low, 0),
    total_high: items.reduce((s, it) => s + it.kcal_high, 0),
  };
}

export const LABEL_INSTRUCTIONS = `This photo shows the nutrition facts label of a packaged product (it may be in Arabic or English).
Read the numbers exactly as printed; do not estimate from the food's appearance.
Return ONE item: the product (name it from the package if visible, otherwise "Packaged product").
Use per-100 g values when printed; otherwise use the per-serving values and the printed serving size.
Set grams to the amount the user ate if their note says it (e.g. "half the pack", "2 pieces", "30 g"); otherwise use one printed serving and ask ONE question about the amount with options such as one serving, half the pack and the whole pack (put the gram amount in each option).
Compute kcal, protein, carbs and fat for those grams from the label. If kJ only, divide by 4.184.
If the label is unreadable or not a nutrition label, return no items and one question asking for a clearer, closer photo of the label.`;

export function buildUserText({ mode, text, mealName, answers, previous, kind }) {
  const lines = [];
  if (mode === 'photo' && kind === 'label') lines.push(LABEL_INSTRUCTIONS);
  else lines.push(mode === 'photo' ? 'Analyse the meal in this photo.' : `The user described their meal: "${text}"`);
  if (mode === 'photo' && text) lines.push(`The user added this note: "${text}"`);
  if (mealName) lines.push(`Meal: ${mealName}.`);
  if (previous && answers?.length) {
    lines.push(`Your previous estimate was: ${JSON.stringify(previous)}`);
    lines.push('ANSWERS from the user:');
    for (const a of answers) lines.push(`- ${a.question}: ${a.answer}`);
    lines.push('Update the items to match these answers and return an empty questions array.');
  }
  return lines.join('\n');
}

/**
 * Thinking settings to try, fastest first. Newer models take thinkingLevel, older ones thinkingBudget;
 * if a model rejects one (HTTP 400 about thinking) we try the next, ending with the model default.
 */
export const THINKING_OPTIONS = [{ thinkingLevel: 'minimal' }, { thinkingLevel: 'low' }, { thinkingBudget: 0 }, null];

/** Index of the first thinking option the model accepted; remembered so later calls skip the rejected ones. */
const thinkingStart = new Map(); // per model
export function resetThinkingCache() { thinkingStart.clear(); }

export class GeminiTimeoutError extends Error {}

/** Calls the Gemini REST API. Throws QuotaExhaustedError on 429. */
export async function callGemini({ apiKey, model, userText, imageBase64, fetchImpl = fetch, timeoutMs = 55000, systemPrompt = SYSTEM_PROMPT, responseSchema = RESPONSE_SCHEMA }) {
  const started = Date.now();
  const parts = [{ text: userText }];
  if (imageBase64) parts.push({ inline_data: { mime_type: 'image/jpeg', data: imageBase64 } });
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`;
  const deadline = Date.now() + timeoutMs;
  let res;
  let used = null;
  for (let i = thinkingStart.get(model) || 0; i < THINKING_OPTIONS.length; i++) {
    const thinking = THINKING_OPTIONS[i];
    const generationConfig = { temperature: 0.2, responseMimeType: 'application/json', responseSchema };
    if (thinking) generationConfig.thinkingConfig = thinking;
    const body = {
      system_instruction: { parts: [{ text: systemPrompt }] },
      contents: [{ role: 'user', parts }],
      generationConfig,
    };
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), Math.max(1000, deadline - Date.now()));
    try {
      res = await fetchImpl(url, {
        method: 'POST',
        headers: { 'content-type': 'application/json', 'x-goog-api-key': apiKey },
        body: JSON.stringify(body),
        signal: ctrl.signal,
      });
    } catch (e) {
      if (e?.name === 'AbortError') throw new GeminiTimeoutError(`Gemini timed out after ${Date.now() - started} ms`);
      throw e;
    } finally {
      clearTimeout(timer);
    }
    if (res.status === 400 && i < THINKING_OPTIONS.length - 1) {
      const detail = await res.clone().text();
      if (/thinking/i.test(detail)) { thinkingStart.set(model, i + 1); continue; } // not accepted by this model: try the next
    }
    used = thinking;
    break;
  }
  if (res.status === 402) {
    // Billing/prepaid credits are used up: treat like the daily limit, so users get "come back tomorrow".
    throw new QuotaExhaustedError('Gemini billing credits depleted', true);
  }
  if (res.status === 429) {
    const detail = await res.text();
    // Daily quota -> AI rests until tomorrow; per-minute quota -> just busy, try again shortly.
    throw new QuotaExhaustedError('Gemini quota exhausted', /PerDay|per day/i.test(detail));
  }
  if (!res.ok) throw new Error(`Gemini HTTP ${res.status}: ${(await res.text()).slice(0, 300)}`);
  const json = await res.json();
  const text = json?.candidates?.[0]?.content?.parts?.map((p) => p.text ?? '').join('') ?? '';
  if (!text) throw new Error('Gemini returned no content');
  console.log('gemini_ok', model, `${Date.now() - started}ms`, JSON.stringify(used), imageBase64 ? 'photo' : 'text');
  return JSON.parse(text);
}
