export function normalize(s: string): string {
  return s
    .replace(/[đĐ]/g, "d")
    .normalize("NFD")
    .replace(/\p{Mn}/gu, "")
    .toLowerCase()
    .replace(/[^a-z0-9]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

export function generateKeywords(name: string): string[] {
  const words = normalize(name).split(" ").filter(Boolean);
  const out = new Set<string>();
  for (const w of words) {
    if (w.length === 1) out.add(w);
    else {
      for (let k = 2; k <= Math.min(w.length, 15); k++) {
        out.add(w.slice(0, k));
      }
    }
  }
  // "~" cannot be a normalized prefix. Include clipped names in every keyword query.
  const sorted = [...out].sort();
  return sorted.length > 60 ? [...sorted.slice(0, 59), "~"] : sorted;
}
