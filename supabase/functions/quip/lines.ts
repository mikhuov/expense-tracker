export type Locale = "en" | "fi";

export type Finding = {
  key: string;
  kind: string;
  type: string | null;
  is_indulgence: boolean;
  facts: Record<string, number>;
};

export type Facts = Record<string, string | number>;

const CENTS_PER_EURO = 100;
const CENTS_SUFFIX = "_cents";

const WEEKDAYS: Record<Locale, string[]> = {
  en: ["Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays", "Sundays"],
  fi: ["maanantaisin", "tiistaisin", "keskiviikkoisin", "torstaisin", "perjantaisin", "lauantaisin", "sunnuntaisin"],
};

// Every kind of finding has lines here, so the app has something to say without the model.
// Finnish lines keep {type} in its basic form, because the name is whatever the user typed.
const LINES: Record<Locale, Record<string, string[]>> = {
  en: {
    above_usual: [
      "{type} hit {amount} € last month. Your usual is {usual} €. Living a little.",
      "{amount} € on {type} last month, against a usual {usual} €. Noted, not judged.",
    ],
    below_usual: [
      "{type} was only {amount} € last month. Your usual is {usual} €. Who are you?",
      "{amount} € on {type} last month, down from a usual {usual} €. Smooth.",
    ],
    record_high: [
      "{amount} € on {type} last month. A new record, beating {previous} €.",
      "New personal best: {type} at {amount} €. The old record was {previous} €.",
    ],
    record_low: [
      "{type} came to {amount} € last month, the lowest in {months} months.",
      "{amount} € on {type}. Your lowest in {months} months. Suspiciously sensible.",
    ],
    rising_streak: [
      "{type} has gone up {months} months in a row. Just noting it.",
      "{months} months running, {type} keeps climbing. Now at {amount} €.",
    ],
    weekday_habit: [
      "{percent} % of last month's {type} money went on {weekday}. Consistent, at least.",
      "{type} is clearly a thing for {weekday}: {percent} % of it last month.",
    ],
    dry_run: [
      "{days} days in a row without {type} last month. Are you feeling all right?",
      "A {days}-day break from {type}. That's a long one, by your standards.",
    ],
    no_spend_days: [
      "{days} days last month without spending a cent. Suspicious.",
      "{days} no-spend days last month. Your usual is {usual_days}.",
    ],
    heads_up: [
      "{type} came to {amount} € last month, and the month ran tight. Just so you know.",
      "Heads up: {type} went up last month, and it was a tight one.",
    ],
    encouragement: [
      "You've got this, champ.",
      "One day at a time. You're doing fine.",
      "Still here, still rooting for you.",
      "Deep breath. You've handled worse.",
    ],
  },
  fi: {
    above_usual: [
      "{type}: {amount} € viime kuussa. Tavallisesti {usual} €. Elämä on lyhyt.",
      "{type}: {amount} € viime kuussa, kun yleensä menee {usual} €. Ei tuomita, todetaan vain.",
    ],
    below_usual: [
      "{type}: vain {amount} € viime kuussa. Tavallisesti {usual} €. Kuka sinä olet?",
      "{type}: {amount} € viime kuussa, kun yleensä menee {usual} €. Tyylikästä.",
    ],
    record_high: [
      "{type}: {amount} € viime kuussa. Uusi ennätys, vanha oli {previous} €.",
      "Uusi oma ennätys: {type}, {amount} €. Entinen oli {previous} €.",
    ],
    record_low: [
      "{type}: {amount} € viime kuussa, pienin summa {months} kuukauteen.",
      "{type}: {amount} €. Pienin {months} kuukauteen. Epäilyttävän järkevää.",
    ],
    rising_streak: [
      "{type} on noussut {months} kuukautta putkeen. Totean vain.",
      "{months} kuukautta putkeen nousua: {type}, nyt {amount} €.",
    ],
    weekday_habit: [
      "{type}: {percent} % viime kuun summasta meni {weekday}. Johdonmukaista.",
      "{weekday} kului {percent} % viime kuun summasta: {type}.",
    ],
    dry_run: [
      "{type}: {days} päivää putkeen ilman. Onko kaikki hyvin?",
      "{type}: {days} päivän tauko. Sinulta harvinaisen pitkä.",
    ],
    no_spend_days: [
      "{days} päivää viime kuussa ilman senttiäkään. Epäilyttävää.",
      "{days} kulutonta päivää viime kuussa. Yleensä {usual_days}.",
    ],
    heads_up: [
      "{type}: {amount} € viime kuussa, vaikka kuukausi oli tiukka. Ihan vain tiedoksi.",
      "Tiedoksi: {type} nousi viime kuussa, ja kuukausi oli tiukka.",
    ],
    encouragement: [
      "Kyllä tämä tästä.",
      "Päivä kerrallaan. Hyvin menee.",
      "Täällä ollaan ja kannustetaan.",
      "Hengitä. Olet selvinnyt pahemmastakin.",
    ],
  },
};

function factEntry(name: string, value: number, locale: Locale): [string, string | number] {
  if (name === "weekday") return [name, WEEKDAYS[locale][value - 1]];
  if (name.endsWith(CENTS_SUFFIX)) return [name.slice(0, -CENTS_SUFFIX.length), Math.round(value / CENTS_PER_EURO)];
  return [name, value];
}

// Whole euros are the only form the app shows and the only form the model is given.
// The difference is taken after rounding, so "90 against 41" never comes out as "50 more".
export function toFacts(finding: Finding, locale: Locale): Facts {
  const entries = Object.entries(finding.facts).map(([name, value]) => factEntry(name, value, locale));
  const type: [string, string][] = finding.type ? [["type", finding.type]] : [];
  const facts: Facts = Object.fromEntries([...type, ...entries]);
  const hasDifference = typeof facts.difference === "number" && typeof facts.amount === "number" &&
    typeof facts.usual === "number";
  if (hasDifference) facts.difference = Math.abs(Number(facts.amount) - Number(facts.usual));
  return facts;
}

function pick(lines: string[], seed: string): string {
  const sum = [...seed].reduce((total, character) => total + character.charCodeAt(0), 0);
  return lines[sum % lines.length];
}

export function writtenLine(kind: string, facts: Facts, locale: Locale, seed: string): string {
  const filled = pick(LINES[locale][kind], seed).replace(/\{(\w+)\}/g, (_, name) => String(facts[name] ?? ""));
  return filled.charAt(0).toUpperCase() + filled.slice(1);
}
