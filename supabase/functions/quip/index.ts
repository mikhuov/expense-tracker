import { createClient } from "jsr:@supabase/supabase-js@2";

type Finding = {
  kind: string;
  type: string;
  this_month_cents: number;
  usual_cents: number;
};

type Facts = {
  type: string;
  this_month_euros: number;
  usual_euros: number;
  difference_euros: number;
  percent_above_usual: number;
};

type Locale = "en" | "fi";

const GROQ_URL = "https://api.groq.com/openai/v1/chat/completions";
const DEFAULT_MODEL = "openai/gpt-oss-120b";
const MODEL_TIMEOUT_MS = 8000;
// The default is a reasoning model: its thinking counts against the output limit.
const MAX_OUTPUT_TOKENS = 600;
const MAX_QUIP_LENGTH = 200;
const NARROW_SPACES = /[\u2009\u202f]/g;
const NO_BREAK_SPACE = "\u00a0";
const REASONING_MODEL_PREFIX = "openai/gpt-oss";
const NUMBER_WITH_UNIT = /(\d+(?:[.,]\d+)?)(\s*(?:%|percent|prosent))?/gi;
const CENTS_PER_EURO = 100;
const LANGUAGE_NAMES: Record<Locale, string> = { en: "English", fi: "Finnish" };

function refusal(status: number, code: string): Response {
  return Response.json({ code, errors: [] }, { status });
}

function toLocale(value: unknown): Locale {
  return value === "fi" ? "fi" : "en";
}

function toFacts(finding: Finding): Facts {
  const thisMonth = Math.round(finding.this_month_cents / CENTS_PER_EURO);
  const usual = Math.round(finding.usual_cents / CENTS_PER_EURO);
  const percent = usual === 0 ? 0 : Math.round(((thisMonth - usual) / usual) * 100);
  return {
    type: finding.type,
    this_month_euros: thisMonth,
    usual_euros: usual,
    difference_euros: Math.abs(thisMonth - usual),
    percent_above_usual: percent,
  };
}

function templateQuip(facts: Facts, locale: Locale): string {
  if (locale === "fi") {
    return `${facts.type}: ${facts.this_month_euros} € tässä kuussa. Tavallisesti ${facts.usual_euros} €.`;
  }
  return `${facts.type} is at ${facts.this_month_euros} € this month. Your usual is ${facts.usual_euros} €.`;
}

// The model may only repeat numbers it was given, each with its own unit, so a made-up figure never reaches the app.
function usesOnlyGivenNumbers(quip: string, facts: Facts): boolean {
  const amounts = new Set([
    String(facts.this_month_euros),
    String(facts.usual_euros),
    String(facts.difference_euros),
  ]);
  const percent = String(Math.abs(facts.percent_above_usual));
  return [...quip.matchAll(NUMBER_WITH_UNIT)].every(([, number, percentSign]) =>
    percentSign ? number === percent : amounts.has(number)
  );
}

async function askModel(facts: Facts, locale: Locale, apiKey: string): Promise<string | null> {
  const instructions = [
    "You are the dry-witted face in a personal expense tracker, teasing a friend about their spending.",
    `Write in ${LANGUAGE_NAMES[locale]}.`,
    "One sentence, at most 25 words, with a light joke in it. Amounts are in euros.",
    "Mention at most two numbers, and only numbers that appear in the facts. Do not give advice.",
    'Reply as JSON: {"quip": "..."}.',
  ].join(" ");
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
          { role: "user", content: JSON.stringify(facts) },
        ],
      }),
    });
    if (!response.ok) {
      console.error("model_request_failed", response.status);
      return null;
    }
    const completion = await response.json();
    const quip = JSON.parse(completion.choices[0].message.content).quip;
    return typeof quip === "string" ? quip.replace(NARROW_SPACES, NO_BREAK_SPACE).trim() : null;
  } catch (error) {
    console.error("model_request_failed", error instanceof Error ? error.name : "unknown");
    return null;
  }
}

async function writeQuip(facts: Facts, locale: Locale): Promise<{ text: string; source: string }> {
  const apiKey = Deno.env.get("GROQ_API_KEY");
  const fromModel = apiKey ? await askModel(facts, locale, apiKey) : null;
  const isUsable = fromModel !== null &&
    fromModel.length > 0 &&
    fromModel.length <= MAX_QUIP_LENGTH &&
    usesOnlyGivenNumbers(fromModel, facts);
  if (isUsable) return { text: fromModel, source: "model" };
  return { text: templateQuip(facts, locale), source: "template" };
}

Deno.serve(async (request) => {
  if (request.method !== "POST") return refusal(405, "method_not_allowed");
  const authorization = request.headers.get("Authorization");
  if (!authorization) return refusal(401, "not_signed_in");

  const url = Deno.env.get("SUPABASE_URL")!;
  const userClient = createClient(url, Deno.env.get("SUPABASE_ANON_KEY")!, {
    global: { headers: { Authorization: authorization } },
  });
  const { data: signedIn, error: signInError } = await userClient.auth.getUser();
  if (signInError || !signedIn.user) return refusal(401, "not_signed_in");

  const body = await request.json().catch(() => ({}));
  const locale = toLocale(body.locale);
  const today = new Date().toISOString().slice(0, 10);

  const readToday = () =>
    userClient.from("insights").select("id, text, source").eq("day", today).eq("locale", locale).maybeSingle();

  const existing = await readToday();
  if (existing.error) return refusal(500, "insights_unavailable");
  if (existing.data) return Response.json(existing.data);

  const findings = await userClient.rpc("get_findings");
  if (findings.error) return refusal(500, "findings_unavailable");
  const finding = (findings.data as Finding[])[0];
  if (!finding) return new Response(null, { status: 204 });

  const quip = await writeQuip(toFacts(finding), locale);
  const admin = createClient(url, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const saved = await admin.from("insights").insert({
    user_id: signedIn.user.id,
    day: today,
    locale,
    finding,
    text: quip.text,
    source: quip.source,
  });
  if (saved.error && saved.error.code !== "23505") return refusal(500, "insights_unavailable");

  const stored = await readToday();
  if (stored.error || !stored.data) return refusal(500, "insights_unavailable");
  return Response.json(stored.data);
});
