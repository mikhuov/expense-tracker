import { type Facts, type Finding, type Locale, toFacts } from "./lines.ts";

const GROQ_URL = "https://api.groq.com/openai/v1/chat/completions";
const DEFAULT_MODEL = "openai/gpt-oss-120b";
const REASONING_MODEL_PREFIX = "openai/gpt-oss";
const MODEL_TIMEOUT_MS = 8000;
// The default is a reasoning model: its thinking counts against the output limit.
const MAX_OUTPUT_TOKENS = 600;
const MAX_QUIP_LENGTH = 200;
const NARROW_SPACES = /[  ]/g;
const NO_BREAK_SPACE = " ";
const NUMBER_WITH_UNIT = /(€[\s\u00a0]?)?(\d+(?:[.,]\d+)?)(?:[\s\u00a0\u2011-]*(%|percent|prosent|€|euro|eur\b|day|päiv|month|kuukau))?/gi;
const LANGUAGE_NAMES: Record<Locale, string> = { en: "English", fi: "Finnish" };
// Finnish ribbing from the current model came out wrong or garbled in testing, so Finnish uses the written lines.
const RIBBING_LOCALES: Locale[] = ["en"];
const RECORD_KINDS = ["record_high", "record_low"];
const RECORD_CLAIM = /\b(records?|ever|all[\s-]time|personal best|biggest|highest|lowest|smallest)\b|ennätys/i;
const MULTIPLE_CLAIM = /\b(double[sd]?|twice|triple[sd]?|half|halved|times (as|more|less|longer|bigger|over))\b/i;

type Unit = "percent" | "euro" | "day" | "month";
const UNIT_OF_FACT: Record<string, Unit> = {
  percent: "percent",
  amount: "euro",
  usual: "euro",
  previous: "euro",
  difference: "euro",
  days: "day",
  usual_days: "day",
  months: "month",
};
const REPLY_FORMAT = 'Reply as JSON: {"quip": "..."}.';

// The model gets the finding as a true sentence, not bare numbers, so it cannot mistake what a number means.
const WHAT_HAPPENED: Record<string, string> = {
  above_usual: "Last month they spent {amount} euros on {type}. Their usual month is {usual} euros, so {difference} euros more.",
  below_usual: "Last month they spent {amount} euros on {type}. Their usual month is {usual} euros, so {difference} euros less.",
  record_high: "Last month they spent {amount} euros on {type}, their highest month ever. The previous record was {previous} euros.",
  record_low: "Last month they spent {amount} euros on {type}, their lowest in {months} months. The previous low was {previous} euros.",
  rising_streak: "Their spending on {type} has gone up {months} months in a row. Last month it was {amount} euros.",
  weekday_habit: "{percent} percent of last month's spending on {type} fell on {weekday}.",
  dry_run: "Last month they went {days} days in a row without buying any {type}, a much longer break than they normally take.",
};

function describe(kind: string, facts: Facts): string | null {
  const sentence = WHAT_HAPPENED[kind];
  if (!sentence) return null;
  return sentence.replace(/\{(\w+)\}/g, (_, name) => String(facts[name] ?? ""));
}

const MONEY_WORDS: Record<Locale, string[]> = {
  en: [
    "money", "spend", "spent", "budget", "broke", "debt", "cash", "euro", "dollar", "penny", "coin", "sav", "afford",
    "wallet", "rent", "bill", "pay", "cost", "price", "tight", "bank", "loan", "financ", "income", "salary", "buy", "shop",
  ],
  fi: [
    "raha", "kulu", "budjet", "velka", "velat", "säästö", "säästä", "euro", "sentti", "lasku", "vuokra", "maks", "palkka",
    "tiuk", "hinta", "lompak", "pankki", "laina", "talous", "tulot", "osta", "kauppa",
  ],
};

async function ask(instructions: string, message: string): Promise<string | null> {
  const apiKey = Deno.env.get("GROQ_API_KEY");
  if (!apiKey) return null;
  try {
    const model = Deno.env.get("GROQ_MODEL") ?? DEFAULT_MODEL;
    const reasoning = model.startsWith(REASONING_MODEL_PREFIX) ? { reasoning_effort: "low" } : {};
    const response = await fetch(GROQ_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
      signal: AbortSignal.timeout(MODEL_TIMEOUT_MS),
      body: JSON.stringify({
        model,
        max_tokens: MAX_OUTPUT_TOKENS,
        ...reasoning,
        response_format: { type: "json_object" },
        messages: [
          { role: "system", content: instructions },
          { role: "user", content: message },
        ],
      }),
    });
    if (!response.ok) {
      console.error("model_request_failed", response.status);
      return null;
    }
    const completion = await response.json();
    const quip = JSON.parse(completion.choices[0].message.content).quip;
    if (typeof quip !== "string") return null;
    const tidy = quip.replace(NARROW_SPACES, NO_BREAK_SPACE).trim();
    return tidy.length > 0 && tidy.length <= MAX_QUIP_LENGTH ? tidy : null;
  } catch (error) {
    console.error("model_request_failed", error instanceof Error ? error.name : "unknown");
    return null;
  }
}

function unitOf(prefix: string | undefined, suffix: string | undefined): Unit | null {
  if (prefix) return "euro";
  if (!suffix) return null;
  const word = suffix.toLowerCase();
  if (word === "%" || word.startsWith("perc") || word.startsWith("pros")) return "percent";
  if (word === "€" || word.startsWith("eur")) return "euro";
  if (word.startsWith("day") || word.startsWith("päiv")) return "day";
  return "month";
}

// The model may only repeat numbers it was given, each with its own unit, so a made-up figure never reaches the app.
export function usesOnlyGivenNumbers(quip: string, facts: Facts): boolean {
  const withoutType = typeof facts.type === "string" ? quip.replaceAll(facts.type, "") : quip;
  const given = Object.entries(facts)
    .filter(([, value]) => typeof value === "number")
    .map(([name, value]) => ({ unit: UNIT_OF_FACT[name], value: String(value) }));
  return [...withoutType.matchAll(NUMBER_WITH_UNIT)].every(([, prefix, number, suffix]) => {
    const unit = unitOf(prefix, suffix);
    return given.some((fact) => fact.value === number && (unit === null || fact.unit === unit));
  });
}

export function claimsOnlyWhatHappened(quip: string, finding: Finding): boolean {
  const claimsRecord = !RECORD_KINDS.includes(finding.kind) && RECORD_CLAIM.test(quip);
  return !claimsRecord && !MULTIPLE_CLAIM.test(quip);
}

export function avoidsMoney(quip: string, locale: Locale): boolean {
  const lowered = quip.toLowerCase();
  return !/\d/.test(quip) && !MONEY_WORDS[locale].some((word) => lowered.includes(word));
}

export async function ribbing(finding: Finding, facts: Facts, locale: Locale): Promise<string | null> {
  const description = describe(finding.kind, toFacts(finding, "en"));
  if (!description || !RIBBING_LOCALES.includes(locale)) return null;
  const instructions = [
    "You are the cheeky face in a personal expense tracker, ribbing a friend about their spending.",
    "The user message is a true statement about them. Turn it into one joke.",
    "Do not claim anything the statement does not say: no records, multiples or comparisons of your own.",
    finding.is_indulgence ? "They named this expense type themselves as an indulgence, so be extra tongue-in-cheek." : "",
    `Write in ${LANGUAGE_NAMES[locale]}.`,
    "One sentence, at most 25 words, with a light joke in it. Amounts are in euros.",
    "Mention at most two numbers, and only numbers that appear in the facts. Do not give advice.",
    REPLY_FORMAT,
  ].filter(Boolean).join(" ");
  const quip = await ask(instructions, description);
  if (quip === null || !usesOnlyGivenNumbers(quip, facts)) return null;
  return claimsOnlyWhatHappened(quip, finding) ? quip : null;
}

// Sent with no facts at all: the model cannot bring up a situation it was never shown.
export async function encouragement(locale: Locale): Promise<string | null> {
  const instructions = [
    "You are a cheerful friend. Write one short, warm line of encouragement.",
    `Write in ${LANGUAGE_NAMES[locale]}, at most 12 words.`,
    "Do not mention money, spending, budgets or any numbers.",
    REPLY_FORMAT,
  ].join(" ");
  const quip = await ask(instructions, "Go.");
  return quip !== null && avoidsMoney(quip, locale) ? quip : null;
}
