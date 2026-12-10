import { createClient } from "jsr:@supabase/supabase-js@2";
import { choose, type Said } from "./choose.ts";
import type { Finding, Locale } from "./lines.ts";

// Findings are about last month, so forty days of history is enough to know what was already said.
const HISTORY_DAYS = 40;
const MS_PER_DAY = 86_400_000;
const UNIQUE_VIOLATION = "23505";

function refusal(status: number, code: string): Response {
  return Response.json({ code, errors: [] }, { status });
}

function toLocale(value: unknown): Locale {
  return value === "fi" ? "fi" : "en";
}

function daysBefore(day: string, days: number): string {
  return new Date(Date.parse(day) - days * MS_PER_DAY).toISOString().slice(0, 10);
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

  const body = await request.json().catch(() => null);
  const locale = toLocale(body?.locale);
  const settings = await userClient.rpc("get_settings");
  if (settings.error) return refusal(500, "findings_unavailable");
  // The user's own date, so a quip belongs to their day and their month, not the server's.
  const today = (settings.data as { today: string }).today;

  const readToday = () =>
    userClient.from("insights").select("id, text, source").eq("day", today).eq("locale", locale).maybeSingle();

  const existing = await readToday();
  if (existing.error) return refusal(500, "insights_unavailable");
  if (existing.data) return Response.json(existing.data);

  const [findings, state, earlier] = await Promise.all([
    userClient.rpc("get_findings", { as_of: today }),
    userClient.rpc("get_money_state", { as_of: today }),
    userClient.from("insights").select("key, day").gte("day", daysBefore(today, HISTORY_DAYS)),
  ]);
  if (findings.error || state.error) return refusal(500, "findings_unavailable");
  if (earlier.error) return refusal(500, "insights_unavailable");

  const quip = await choose(state.data as string, findings.data as Finding[], earlier.data as Said[], locale, today);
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
