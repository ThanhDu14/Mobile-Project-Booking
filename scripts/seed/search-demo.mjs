// The explicit demo switch never falls through to the production seeder.
import { readFileSync } from "node:fs";
import { initializeApp } from "firebase-admin/app";
import { getFirestore, GeoPoint, Timestamp } from "firebase-admin/firestore";

export async function seedSearch(args, keywords) {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  if (args.project || args.reset || args["virtual-only"] ||
    (!args["dry-run"] && (!args.emulator || !/^127\.0\.0\.1:\d+$/.test(host ?? "")))) {
    throw Error("Use a fresh loopback Firestore Emulator with --emulator --search-demo");
  }
  const today = args.today ?? new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Ho_Chi_Minh" })
    .format(new Date()).replaceAll("-", "");
  const iso = today.replace(/^(\d{4})(\d{2})(\d{2})$/, "$1-$2-$3");
  const day = new Date(iso + "T00:00:00Z");
  if (!/^\d{8}$/.test(today) || day.toISOString().slice(0, 10) !== iso) throw Error("Invalid --today=yyyyMMdd");
  day.setUTCDate(day.getUTCDate() + 1);
  const tomorrow = day.toISOString().slice(0, 10).replaceAll("-", "");
  const read = file => JSON.parse(readFileSync(new URL(file, import.meta.url), "utf8"));
  const { venues } = read("./search-demo.json");
  if (venues.length !== 30) throw Error("Expected 30 venues");
  if (args.stress) {
    // Both names overflow. Only the first matches "victory" after local verification.
    for (const suffix of ["Victory", "Victorian"]) {
      const id = "demo020-long-" + suffix.toLowerCase();
      const name = "Badminton International Celebration Championship Recreation Sports " + suffix;
      const nameKeywords = keywords(name);
      if (nameKeywords.length !== 60 || !nameKeywords.includes("~")) throw Error("Missing overflow marker");
      venues.push({ ...venues[1], id, name, nameKeywords, districtId: "q10",
        courts: venues[1].courts.map((c, n) => ({ ...c, id: id + "-c" + n })) });
    }
    for (let i = 0; i < 151; i++) {
      const id = "demo020-stress-" + i;
      const name = "Stress " + i;
      venues.push({ ...venues[1], id, name, nameKeywords: keywords(name), districtId: "q10",
        courts: venues[1].courts.map((c, n) => ({ ...c, id: id + "-c" + n })) });
    }
  }
  for (const v of venues) {
    const minimum = v.priceRules.length ? Math.min(...v.priceRules.map(r => r.pricePerHour)) : null;
    if (minimum !== v.minPricePerHour || JSON.stringify(keywords(v.name)) !== JSON.stringify(v.nameKeywords)) {
      throw Error("Invalid search fixture " + v.id);
    }
  }
  console.log("demo-smashnow", venues.length, "venues, tomorrow", tomorrow);
  if (args["dry-run"]) return;
  const db = getFirestore(initializeApp({ projectId: "demo-smashnow" }));
  if (!(await db.collection("venues").limit(1).get()).empty) throw Error("Use an empty emulator");
  const writer = db.bulkWriter();
  const writes = [];
  const put = (path, data) => writes.push(writer.set(db.doc(path), data));
  for (const [group, items] of Object.entries(read("./catalog.json"))) {
    for (const { id, ...data } of items) put(group + "/" + id, { ...data, isActive: true });
  }
  for (const [n, { id, courts, priceRules, slots, ...venue }] of venues.entries()) {
    const path = "venues/" + id;
    put(path, { ...venue, location: new GeoPoint(10.77 + n / 10000, 106.66) });
    for (const { id, ...court } of courts) put(path + "/courts/" + id, court);
    for (const { id, ...rule } of priceRules) put(path + "/priceRules/" + id, rule);
    for (const slot of slots) {
      if (slot.date !== "+1") throw Error("Unexpected slot date");
      const expired = slot.status === "HELD" ? { holdExpiresAt: Timestamp.fromMillis(1) } : {};
      put("slots/" + [slot.courtId, tomorrow, slot.startTime].join("_"), { ...slot, date: tomorrow, ...expired });
    }
  }
  await Promise.all([...writes, writer.close()]);
  await db.terminate();
}
