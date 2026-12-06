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
  percent_above_usual: number;
};

type Locale = "en" | "fi";

const GROQ_URL = "https://api.groq.com/openai/v1/chat/completions";
const DEFAULT_MODEL = "llama-3.3-70b-versatile";
const MODEL_TIMEOUT_MS = 8000;
const MAX_QUIP_LENGTH = 200;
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
    percent_above_usual: percent,
  };
}

function templateQuip(facts: Facts, locale: Locale): string {
  if (locale === "fi") {
    return `${facts.type}: ${facts.this_month_euros} € tässä kuussa. Tavallisesti ${facts.usual_euros} €.`;
  }
  return `${facts.type} is at ${facts.this_month_euros} € this month. Your usual is ${facts.usual_euros} €.`;
}

// The model may only repeat numbers it was given, so a made-up figure never reaches the app.
function usesOnlyGivenNumbers(quip: string, facts: Facts): boolean {
  const allowed = new Set([
    String(facts.this_month_euros),
    String(facts.usual_euros),
    String(Math.abs(facts.percent_above_usual)),
  ]);
  const mentioned = quip.match(/\d+(?:[.,]\d+)?/g) ?? [];
  return mentioned.every((number) => allowed.has(number));
}

async function askModel(facts: Facts, locale: Locale, apiKey: string): Promise<string | null> {
  const instructions = [
    "You write one short, dry, friendly remark for a personal expense tracker.",
    `Write in ${LANGUAGE_NAMES[locale]}.`,
    "One sentence, at most 25 words. Amounts are in euros.",
    "Use only numbers that appear in the facts. Do not give advice.",
    'Reply as JSON: {"quip": "..."}.',
  ].join(" ");
  try {
    const response = await fetch(GROQ_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
      signal: AbortSignal.timeout(MODEL_TIMEOUT_MS),
      body: JSON.stringify({
        model: Deno.env.get("GROQ_MODEL") ?? DEFAULT_MODEL,
        max_tokens: 120,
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
    return typeof quip === "string" ? quip.trim() : null;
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
