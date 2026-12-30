import { vietnamDateIso } from "../_shared/assistant-config.ts";
import type { Doc, Parsed, Patch } from "../_shared/assistant-models.ts";
import {
  analyzeVietnameseTimeWindow,
  normalize,
} from "../_shared/assistant-scope.ts";

type District = { id: string; name: string };

export function numberedDistrict(districts: District[], number: string) {
  const matches = districts.filter(({ name }) => {
    const result = /^(?:quan |q\.?\s*)(\d{1,2})$/.exec(normalize(name));
    return result && String(Number(result[1])) === number;
  });
  return matches.length === 1 ? matches[0].id : null;
}

// Accept only complete, non-task introductory clauses. Never truncate at the
// last "tìm sân": an earlier sentence could contain a venue, budget or date.
const introduction =
  /^(?:minh|toi|tui) (?:moi (?:dung|su dung|cai)|lan dau (?:dung|su dung)) (?:smashnow|app|ung dung)(?: lan dau)?(?: va chua quen (?:cach )?thao tac(?: tren dien thoai)?)?[.,] /;
const explanation =
  /^(?:(?:minh|toi) da (?:thu )?xem qua vai man hinh nhung )?(?:(?:van )?can ban )?giai thich(?: ngan gon)?(?: bang tieng viet)?[.,] /;
const steps =
  /^(?:neu co the thi )?huong dan tung buoc(?: giup (?:minh|toi))?[.,] /;
const area =
  /^(?:tim|kiem|goi y|de xuat) sa{1,2}n(?: cau long)?( o| tai)? (?:quan |q\.? *)([1-9]|1[0-2])(?: (.*))?$/;
const keep = /^giu (?:nguyen )?(?:location|khu vuc|quan|dia diem),? (.+)$/;
const price =
  /^(duoi|toi da) (\d{1,9}) *(k|ngan|nghin|dong|d)(?: *\/ *| )(gio|h|(?:cho )?ca buoi)$/;

function budget(text: string): Patch | null {
  const m = price.exec(text);
  if (!m) return null;
  const vnd = Number(m[2]) * (["k", "ngan", "nghin"].includes(m[3]) ? 1000 : 1);
  if (vnd > 1_000_000_000 || vnd === 0) return null;
  return {
    priceUnit: m[4].endsWith("buoi") ? "TOTAL" : "HOUR",
    priceMax: m[1] === "duoi" ? vnd - 1 : vnd,
  };
}

const when = "(hom nay|hnay|nay|ngay mai|mai)";
const clock = "\\d{1,2}(?:h(?:00|30)?|:(?:00|30))";
const range = "(?:tu )?" + clock + " *(?:den|-|–) *" + clock;
const available = new RegExp(
  "^(?:" + when + " )?(?:tim|kiem|con) san (?:trong|trog) " + range +
    "(?: khong| ko)?$",
);
const checkSlot = new RegExp(
  "^(?:check|kiem tra) slot(?: san)? (?:" + when + " )?" + range + "$",
);
const upcoming =
  /^(?:don(?: dat san)?|lich(?: dat san)?) nao(?: cua (?:toi|minh|tui))? sap (?:den|toi) gio(?: nhat)?$/;
const districtWindow = new RegExp(
  "^(?:quan |q\\.? *)([1-9]|1[0-2]) " + when + " " + range +
    " con san(?: trong)?(?: khong| ko)?$",
);

/** Narrow read-only grammar. Leave free-form requests to the normal model path. */
export function directTask(
  text: string,
  context: Doc,
  districts: District[],
  now: Date,
): Parsed | null {
  const n = normalize(text).replace(/[!?.]+$/, "").trim();
  const retained = keep.exec(n);
  if (
    retained &&
    (context.intent === "SEARCH" || context.intent === "PREPARE_BOOKING") &&
    (context.districtId || context.venueQuery)
  ) {
    const patch = budget(retained[1]);
    return patch && { intent: "SEARCH", patch };
  }
  if (
    Object.keys(context).some((k) => k !== "intent") ||
    (context.intent && context.intent !== "UNCLEAR")
  ) return null;

  if (
    /^(?:hom nay|hnay|bua nay) (?:minh|toi|tui) co (?:lich|keo)(?: nao)? (?:khong|ko|hong)$/
      .test(n)
  ) {
    return { intent: "MY_BOOKINGS", patch: { date: vietnamDateIso(now) } };
  }
  const query = introduction.test(n)
    ? n.replace(introduction, "").replace(explanation, "").replace(steps, "")
    : n;
  if (
    /^(?:chon|goi y|de xuat) (?:giup |cho )?(?:minh |toi |tui )?(?:mot|1) san(?: cau long)? de tham khao$/
      .test(query)
  ) {
    return { intent: "SEARCH", patch: {} };
  }
  if (upcoming.test(query)) {
    return { intent: "MY_BOOKINGS", patch: { period: "UPCOMING" } };
  }
  const district = area.exec(query);
  if (district) {
    const districtId = numberedDistrict(districts, district[2]);
    const price = district[3] ? budget(district[3]) : null;
    // Keep plain, short district queries on the normal interpretation path.
    if (!districtId || (district[3] ? !price : !district[1])) {
      return null;
    }
    return { intent: "SEARCH", patch: { districtId, ...price } };
  }
  const standalone = /^san(?: nao)? (.+)$/.exec(n);
  const cap = standalone && budget(standalone[1]);
  if (cap) return { intent: "SEARCH", patch: cap };

  const local = districtWindow.exec(n);
  const general = available.exec(n) ?? checkSlot.exec(n);
  if (!local && !general) return null;
  const window = analyzeVietnameseTimeWindow(n);
  if (window.kind !== "WINDOW") return null;
  // The booking grid supports a single continuous session of at most four hours.
  const minutes = (hhmm: string) =>
    Number(hhmm.slice(0, 2)) * 60 + Number(hhmm.slice(2));
  if (minutes(window.endTime) - minutes(window.startTime) > 240) return null;
  const patch: Patch = { startTime: window.startTime, endTime: window.endTime };
  if (local) {
    const districtId = numberedDistrict(districts, local[1]);
    if (!districtId) return null;
    patch.districtId = districtId;
  }
  const day = local?.[2] ?? general?.[1];
  if (!day) return { intent: "SEARCH", patch, missingField: "date" };
  patch.date = vietnamDateIso(
    day.endsWith("mai") ? new Date(now.getTime() + 86400000) : now,
  );
  return { intent: "SEARCH", patch };
}
