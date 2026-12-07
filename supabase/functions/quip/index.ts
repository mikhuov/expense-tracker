import { createClient } from "jsr:@supabase/supabase-js@2";
import { type Finding, type Locale, toFacts, writtenLine } from "./lines.ts";
import { encouragement, ribbing } from "./model.ts";

type Quip = { key: string; finding: unknown; text: string; source: "model" | "template" };
type Said = { key: string; day: string };

const SPLURGE_KINDS = ["above_usual", "record_high", "rising_streak"];
const QUIET_DAYS_WHEN_TIGHT = 2;
const MS_PER_DAY = 86_400_000;
const UNIQUE_VIOLATION = "23505";

function refusal(status: number, code: string): Response {
  return Response.json({ code, errors: [] }, { status });
}

function toLocale(value: unknown): Locale {
  return value === "fi" ? "fi" : "en";
}

function isSplurge(finding: Finding): boolean {
  return finding.is_indulgence && SPLURGE_KINDS.includes(finding.kind);
}

function spokeRecently(said: Said[], today: string): boolean {
  const earliest = new Date(Date.parse(today) - QUIET_DAYS_WHEN_TIGHT * MS_PER_DAY).toISOString().slice(0, 10);
  return said.some((entry) => entry.day >= earliest);
}

function headsUp(finding: Finding, locale: Locale): Quip {
  const text = writtenLine("heads_up", toFacts(finding, locale), locale, finding.key);
  return { key: finding.key, finding, text, source: "template" };
}

async function cheerUp(locale: Locale, today: string): Promise<Quip> {
  const key = `encouragement:${today}`;
  const finding = { kind: "encouragement" };
  const fromModel = await encouragement(locale);
  if (fromModel) return { key, finding, text: fromModel, source: "model" };
  return { key, finding, text: writtenLine("encouragement", {}, locale, key), source: "template" };
}

// The model words the ribbing; everything else, and every fallback, is a line written in advance.
async function remark(finding: Finding, locale: Locale): Promise<Quip> {
  const facts = toFacts(finding, locale);
  const wantsRibbing = finding.is_indulgence || finding.kind === "above_usual";
  const fromModel = wantsRibbing ? await ribbing(finding, facts, locale) : null;
  if (fromModel) return { key: finding.key, finding, text: fromModel, source: "model" };
  return { key: finding.key, finding, text: writtenLine(finding.kind, facts, locale, finding.key), source: "template" };
}

// In a tight month the app names the problem only for a splurge, and otherwise just cheers.
function chooseWhenTight(unsaid: Finding[], said: Said[], locale: Locale, today: string): Promise<Quip | null> {
  const splurge = unsaid.find(isSplurge);
  if (splurge) return Promise.resolve(headsUp(splurge, locale));
  if (spokeRecently(said, today)) return Promise.resolve(null);
  return cheerUp(locale, today);
}

function choose(state: string, unsaid: Finding[], said: Said[], locale: Locale, today: string): Promise<Quip | null> {
  if (state === "tight") return chooseWhenTight(unsaid, said, locale, today);
  if (unsaid.length === 0) return Promise.resolve(null);
  return remark(unsaid[0], locale);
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

  const [findings, state, earlier] = await Promise.all([
    userClient.rpc("get_findings"),
    userClient.rpc("get_money_state"),
    userClient.from("insights").select("key, day").eq("locale", locale),
  ]);
  if (findings.error || state.error) return refusal(500, "findings_unavailable");
  if (earlier.error) return refusal(500, "insights_unavailable");

  const said = earlier.data as Said[];
  const saidKeys = new Set(said.map((entry) => entry.key));
  const unsaid = (findings.data as Finding[]).filter((finding) => !saidKeys.has(finding.key));
  const quip = await choose(state.data as string, unsaid, said, locale, today);
  if (!quip) return new Response(null, { status: 204 });

  const admin = createClient(url, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const saved = await admin.from("insights").insert({
    user_id: signedIn.user.id,
    day: today,
    locale,
    key: quip.key,
    finding: quip.finding,
    text: quip.text,
    source: quip.source,
  });
  if (saved.error && saved.error.code !== UNIQUE_VIOLATION) return refusal(500, "insights_unavailable");

  const stored = await readToday();
  if (stored.error || !stored.data) return refusal(500, "insights_unavailable");
  return Response.json(stored.data);
});
