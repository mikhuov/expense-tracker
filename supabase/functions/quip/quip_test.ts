import { assert, assertEquals, assertFalse } from "jsr:@std/assert@1";
import { choose, type Said } from "./choose.ts";
import { type Finding, toFacts, writtenLine } from "./lines.ts";
import { avoidsMoney, claimsOnlyWhatHappened, usesOnlyGivenNumbers } from "./model.ts";

Deno.env.delete("GROQ_API_KEY");

const TODAY = "2026-12-07";

const recordsUp: Finding = {
  key: "2026-11:above_usual:records",
  kind: "above_usual",
  type: "Records",
  is_indulgence: true,
  facts: { amount_cents: 9049, usual_cents: 4051, difference_cents: 4998 },
};

const groceriesLow: Finding = {
  key: "2026-11:record_low:groceries",
  kind: "record_low",
  type: "Groceries",
  is_indulgence: false,
  facts: { amount_cents: 21000, previous_cents: 24000, months: 19 },
};

const recordsStreak: Finding = {
  key: "2026-11:rising_streak:records",
  kind: "rising_streak",
  type: "Records",
  is_indulgence: true,
  facts: { months: 4, amount_cents: 9000 },
};

const pharmacyLow: Finding = {
  key: "2026-11:record_low:pharmacy",
  kind: "record_low",
  type: "Pharmacy",
  is_indulgence: false,
  facts: { amount_cents: 31337, previous_cents: 27182, months: 37 },
};

async function sentToModel(run: () => Promise<unknown>): Promise<string[]> {
  const realFetch = globalThis.fetch;
  const bodies: string[] = [];
  globalThis.fetch = ((_url: RequestInfo | URL, init?: RequestInit) => {
    bodies.push(String(init?.body));
    const content = JSON.stringify({ quip: "Living a little." });
    return Promise.resolve(Response.json({ choices: [{ message: { content } }] }));
  }) as typeof fetch;
  Deno.env.set("GROQ_API_KEY", "test-key");
  try {
    await run();
  } finally {
    globalThis.fetch = realFetch;
    Deno.env.delete("GROQ_API_KEY");
  }
  return bodies;
}

Deno.test("only the chosen finding's type name and numbers ever reach the model", async () => {
  const said: Said[] = [{ key: "2026-10:record_low:pharmacy", day: "2026-11-02" }];
  const sent = await sentToModel(async () => {
    await choose("fine", [recordsUp, pharmacyLow], said, "en", TODAY);
    await choose("tight", [pharmacyLow], [], "en", TODAY);
  });

  assertEquals(sent.length, 2);
  assert(sent[0].includes("Records") && sent[0].includes("90 euros"));
  for (const body of sent) {
    for (const secret of ["Pharmacy", "pharmacy", "313", "272", "37", "2026"]) {
      assertFalse(body.includes(secret), `${secret} reached the model`);
    }
  }
});

Deno.test("euros are rounded before the difference is taken", () => {
  assertEquals(toFacts(recordsUp, "en"), { type: "Records", amount: 90, usual: 41, difference: 49 });
});

Deno.test("a line may repeat the given numbers in their own units", () => {
  const facts = toFacts(recordsStreak, "en");
  assert(usesOnlyGivenNumbers("Records up 4 months running, now €90.", facts));
  assert(usesOnlyGivenNumbers("Four months, 90 euros, one 4-month habit.", facts));
});

Deno.test("a line is rejected for a made-up number or a number in the wrong unit", () => {
  const facts = toFacts(recordsStreak, "en");
  assertEquals(usesOnlyGivenNumbers("Records at 95 € now.", facts), false);
  assertEquals(usesOnlyGivenNumbers("Records at 4 € now.", facts), false);
  assertEquals(usesOnlyGivenNumbers("Up 90 % in 4 months.", facts), false);
});

Deno.test("a line may not claim a record or a multiple the finding does not show", () => {
  assertEquals(claimsOnlyWhatHappened("Your biggest month yet!", recordsUp), false);
  assertEquals(claimsOnlyWhatHappened("Breaking records, are we?", recordsUp), false);
  assertEquals(claimsOnlyWhatHappened("That's double your usual.", recordsUp), false);
  assert(claimsOnlyWhatHappened("Living a little, are we?", recordsUp));
  assert(claimsOnlyWhatHappened("Lowest ever. Who are you?", groceriesLow));
});

Deno.test("in a normal month the first unsaid finding gets its written line without a model key", async () => {
  const quip = await choose("fine", [recordsUp, groceriesLow], [], "en", TODAY);
  assertEquals(quip?.key, recordsUp.key);
  assertEquals(quip?.source, "template");
  assertEquals(quip?.text, writtenLine("above_usual", toFacts(recordsUp, "en"), "en", recordsUp.key));
});

Deno.test("in a tight month a second splurge gets encouragement, not another heads-up", async () => {
  const said: Said[] = [{ key: "2026-11:heads_up", day: "2026-12-01" }];
  const quip = await choose("tight", [recordsUp, recordsStreak], said, "en", TODAY);
  assertEquals(quip?.key, `encouragement:${TODAY}`);
  assert(avoidsMoney(quip?.text ?? "", "en"));
});

Deno.test("in a tight month the face stays quiet for two days after speaking", async () => {
  const twoDaysAgo: Said[] = [{ key: "encouragement:2026-12-05", day: "2026-12-05" }];
  assertEquals(await choose("tight", [recordsStreak], twoDaysAgo, "fi", TODAY), null);
  const threeDaysAgo: Said[] = [{ key: "encouragement:2026-12-04", day: "2026-12-04" }];
  assertEquals((await choose("tight", [], threeDaysAgo, "fi", TODAY))?.key, `encouragement:${TODAY}`);
});
