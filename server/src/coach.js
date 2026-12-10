// Only vetted wellness topic IDs can leave the AI endpoint; no generated diet prescriptions.
export const COACH_IDS = ['meals', 'shopping', 'recovery', 'strength', 'hydration', 'support'];
export const COACH_SCHEMA = { type: 'OBJECT', properties: { topic: { type: 'STRING', enum: COACH_IDS } }, required: ['topic'] };
export const COACH_PROMPT = 'Classify the question into exactly one allowed wellness topic. meals: balanced meals and regular eating; shopping: grocery organization; recovery: sleep and rest; strength: general resistance exercise; hydration: water; support: medical advice, rapid weight changes, restricting food, compensatory exercise, symptoms, distress or anything else. Never provide medical, diet, or exercise instructions. Return only topic.';
export function coachSelection(value) { return COACH_IDS.includes(value?.topic) ? value.topic : null; }
