import { type Finding, type Locale, toFacts, writtenLine } from "./lines.ts";
import { encouragement, ribbing } from "./model.ts";

export type Quip = { key: string; finding: unknown; text: string; source: "model" | "template" };
export type Said = { key: string; day: string };

const SPLURGE_KINDS = ["above_usual", "record_high", "rising_streak"];
const QUIET_DAYS_WHEN_TIGHT = 2;
const MS_PER_DAY = 86_400_000;
const HEADS_UP = "heads_up";

function isSplurge(finding: Finding): boolean {
  return finding.is_indulgence && SPLURGE_KINDS.includes(finding.kind);
}

function headsUpKey(finding: Finding): string {
  return `${finding.key.split(":")[0]}:${HEADS_UP}`;
}

export function spokeRecently(said: Said[], today: string): boolean {
  const earliest = new Date(Date.parse(today) - QUIET_DAYS_WHEN_TIGHT * MS_PER_DAY).toISOString().slice(0, 10);
  return said.some((entry) => entry.day >= earliest);
}

function headsUp(finding: Finding, locale: Locale): Quip {
  const text = writtenLine(HEADS_UP, toFacts(finding, locale), locale, finding.key);
  return { key: headsUpKey(finding), finding, text, source: "template" };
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

// In a tight month the face speaks at most every third day: one plain heads-up a month about a splurge, otherwise cheering.
function chooseWhenTight(unsaid: Finding[], said: Said[], locale: Locale, today: string): Promise<Quip | null> {
  if (spokeRecently(said, today)) return Promise.resolve(null);
  const saidKeys = new Set(said.map((entry) => entry.key));
  const splurge = unsaid.find((finding) => isSplurge(finding) && !saidKeys.has(headsUpKey(finding)));
  if (splurge) return Promise.resolve(headsUp(splurge, locale));
  return cheerUp(locale, today);
}

export function choose(
  state: string,
  findings: Finding[],
  said: Said[],
  locale: Locale,
  today: string,
): Promise<Quip | null> {
  const saidKeys = new Set(said.map((entry) => entry.key));
  const unsaid = findings.filter((finding) => !saidKeys.has(finding.key));
  if (state === "tight") return chooseWhenTight(unsaid, said, locale, today);
  if (unsaid.length === 0) return Promise.resolve(null);
  return remark(unsaid[0], locale);
}
