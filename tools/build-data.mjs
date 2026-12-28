// Tạo data.js (10.000 mục từ) từ các nguồn mở. Xem README để biết cách chạy lại.
// node tools/build-data.mjs <node_modules> <tatoeba.en-vi.csv>
import fs from "node:fs";
import path from "node:path";

const [, , NM, TATOEBA] = process.argv;
const here = path.dirname(new URL(import.meta.url).pathname);
const L = f => JSON.parse(fs.readFileSync(`${NM}/@langle/${f}`, "utf8"));
const TOTAL = 10000, PHRASES = 900;

const dict = { ...L("en-vi/dict-1.json"), ...L("en-vi/dict-2.json") };
const freq = L("en/freq.json"), ipa = L("en/ipa.json"), lemmas = L("en/lemmas.json");
const names = L("en/names.json"), upper = new Set(L("en/uppercase.json")), phr = L("en/phrases.json");
const spoken = JSON.parse(fs.readFileSync(`${NM}/subtlex-word-frequencies/index.json`, "utf8"));

// ---- Nghĩa sửa tay: "từ|loại|nghĩa"
const fixFile = `${here}/meanings.txt`;
const fix = new Map();
if (fs.existsSync(fixFile)) for (const l of fs.readFileSync(fixFile, "utf8").split("\n")) {
  const [w, p, m] = l.split("|");
  if (m) fix.set(w, [p, m]);
}
const blocked = new Set(fs.readFileSync(`${here}/blocked.txt`, "utf8").split(/\s+/).filter(Boolean));
const PREFIX = /fuck|shit|nigg|porn|whore|slut|cunt|bitch|asshole|dildo|rapist|orgasm|masturbat|penis|vagina/;

// ---- WordNet: nghĩa số 1 theo từng loại từ
const POSF = { noun: "n", verb: "v", adj: "a", adv: "r" }, syn = {}, idx = {};
for (const [f, p] of Object.entries(POSF)) {
  syn[p] = new Map();
  for (const l of fs.readFileSync(`${NM}/wordnet-db/dict/data.${f}`, "utf8").split("\n")) {
    if (!l || l[0] === " ") continue;
    const bar = l.indexOf(" | "), t = l.slice(0, bar).split(" ");
    const n = parseInt(t[3], 16), words = [];
    for (let i = 0; i < n; i++) words.push(t[4 + i * 2].toLowerCase());
    let k = 4 + n * 2, c = +t[k++]; const ptr = [];
    for (; c--; k += 4) ptr.push([t[k], t[k + 1], t[k + 2], t[k + 3]]);
    syn[p].set(t[0], { lex: +t[1], words, ptr, gloss: l.slice(bar + 3).trim() });
  }
  idx[p] = new Map();
  for (const l of fs.readFileSync(`${NM}/wordnet-db/dict/index.${f}`, "utf8").split("\n")) {
    if (!l || l[0] === " ") continue;
    const t = l.trim().split(" "), n = +t[2];
    idx[p].set(t[0], t.slice(-n));
  }
}
const first = (w, p) => { const o = idx[p].get(w.replace(/ /g, "_")); return o && { ...syn[p].get(o[0]), off: o[0] }; };
const ancestors = off => {
  const seen = new Set(), q = [off];
  while (q.length) {
    const o = q.pop(), s = syn.n.get(o);
    if (!s) continue;
    for (const x of s.words) seen.add(x);
    for (const [k, t, p] of s.ptr) if (k[0] === "@" && p === "n") q.push(t);
  }
  return seen;
};

// ---- Chủ đề
const LEX = { 3: "chung", 4: "hoatdong", 5: "dongvat", 6: "maymoc", 7: "tinhchat", 8: "cothe", 9: "suynghi", 10: "ngonngu", 11: "sukien", 12: "camxuc", 13: "anuong", 14: "xahoi", 15: "diadiem", 16: "suynghi", 17: "thiennhien", 18: "connguoi", 19: "thiennhien", 20: "thiennhien", 21: "tienbac", 22: "sukien", 23: "soluong", 24: "tinhchat", 25: "tinhchat", 26: "trangthai", 27: "chatlieu", 28: "thoigian",
  29: "v-sinhhoat", 30: "v-thaydoi", 31: "v-suynghi", 32: "v-noi", 33: "v-xahoi", 34: "anuong", 35: "v-taychan", 36: "v-taora", 37: "camxuc", 38: "v-dichuyen", 39: "giacquan", 40: "v-chonhan", 41: "v-xahoi", 42: "v-trangthai", 43: "thiennhien" };
const RULES = [
  ["giadinh", "relative kinsman family_unit spouse kinship offspring marital_status"],
  ["nghenghiep", "worker professional skilled_worker leader businessperson employee performer artist scientist creator serviceman health_professional occupation educator entertainer official lawgiver"],
  ["suckhoe", "ill_health symptom medicine drug medical_institution medical_procedure medical_instrument medical_science medical_care injury medical_practice pain pharmaceutical therapy physiological_state"],
  ["anuong", "food foodstuff beverage meal nutriment edible_fruit cookery dish eating_place kitchen_utensil cookware tableware restaurant herb"],
  ["quanao", "clothing footwear jewelry garment fabric headdress hairdressing cosmetic adornment fashion"],
  ["giaothong", "vehicle road way transportation_system travel motor_vehicle craft public_transport navigation"],
  ["giaoduc", "school educational_institution education academic_degree student writing_implement discipline course_of_study"],
  ["nhacua", "furniture room dwelling housing home_appliance furnishing bedding container door window bathroom_fixture lamp cleaning_implement area house household wall"],
  ["congnghe", "computer electronic_equipment software computer_science telephone communication_system electronic_device computer_network web_site"],
  ["luatphap", "crime weapon military_unit law legal_document legal_action military_action military_officer lawbreaker criminal wrongdoer punishment war military_operation legal_power law_enforcement_agency lawyer weaponry"],
  ["thethao", "sport game athlete music musical_instrument diversion plaything show dance contest player musical_composition movie art_form equipment picture musical_organization artistic_production"],
  ["diadiem", "building structure geographical_area point workplace"],
  ["thoitiet", "atmospheric_phenomenon weather precipitation wind storm season"],
];
const topicFix = new Map(fs.readFileSync(`${here}/topics.txt`, "utf8").split("\n").flatMap(l => { const [t, ws] = l.split(":"); return ws ? ws.trim().split(/\s+/).map(w => [w, t]) : []; }));
const FUNC = new Set(["pronoun", "preposition", "determiner", "conjunction", "numeral", "article", "particle", "auxiliary", "contraction"]);
function topicOfNoun(s) {
  const a = ancestors(s.off);
  if (s.lex === 5 || s.lex === 8) return LEX[s.lex];
  for (const [t, roots] of RULES) if (roots.split(" ").some(r => a.has(r))) return t;
  return LEX[s.lex] || "chung";
}
function topicOf(w, pos) {
  if (topicFix.has(w)) return topicFix.get(w);
  if (pos === "numeral") return "soluong";
  if (pos === "interjection") return "giaotiep";
  if (FUNC.has(pos)) return "nentang";
  if (pos === "adverb") return "trangtu";
  if (pos === "adjective") {
    const o = idx.a.get(w);
    for (const off of (o || []).slice(0, 1)) for (const [k, t, p] of syn.a.get(off).ptr) if ((k === "+" || k === "=") && p === "n") {
      const lex = syn.n.get(t).lex, a = ancestors(t);
      if (lex === 12) return "camxuc";
      if (a.has("color") || a.has("visual_property")) return "mausac";
      if (a.has("trait") || a.has("nature") || a.has("ability")) return "tinhcach";
      if (a.has("time") || lex === 28) return "thoigian";
      if (a.has("ill_health") || a.has("physical_condition")) return "suckhoe";
      break;
    }
    return "tinhtu";
  }
  const s = first(w, pos === "verb" ? "v" : "n");
  if (!s) return pos === "verb" ? "v-xahoi" : "chung";
  return pos === "verb" ? LEX[s.lex] || "v-xahoi" : topicOfNoun(s);
}

// ---- Tần suất: trộn hạng chung với hạng văn nói (phụ đề phim)
const sc = new Map();
for (const { word, count } of spoken) { const w = word.toLowerCase(), l = Object.hasOwn(lemmas, w) ? lemmas[w] : w; sc.set(l, (sc.get(l) || 0) + count); }
const srank = new Map([...sc].sort((a, b) => b[1] - a[1]).map(([w], i) => [w, i + 1]));
const score = (w, i) => Math.log(i + 20) * 0.45 + Math.log((srank.get(w) || 40000) + 20) * 0.55;

const VN = /^[\p{Script=Latin}\d\s,;.()'’/\-–!?…"%&+]+$/u;
const cleanIpa = s => s && s.replace(/^\[(.*)\]$/, "/$1/").replace(/ʔ/g, "t").replace(/ɹ/g, "r").replace(/[\u0361\u032F\u0329]/g, m => m === "\u0329" ? m : "").replace(/ɡ/g, "g").replace(/ɾ/g, "t").replace(/\./g, "");
function meaning(w) {
  if (fix.has(w)) return fix.get(w);
  const e = dict[w]; if (!e) return;
  const ok = e[0].filter(s => VN.test(s[1]) && !/^\((họ|tên|thành phố|bang|hãng|thương hiệu|nước|tiểu bang)|tên (nam|nữ|riêng|họ|người)|viết tắt|chữ cái/.test(s[1]));
  if (!ok.length) return;
  const pos = ok[0][0], out = [];
  if (pos === "proper noun" || pos === "name") return;
  for (const s of ok) for (const m of s[0] === pos || out.length < 2 ? [s[1]] : [])
    if (!out.some(o => o.toLowerCase() === m.toLowerCase()) && out.join("; ").length + m.length < 70) out.push(m);
  // bỏ các nghĩa lặp lại giữa các nhóm
  const seen = new Set();
  const groups = out.map(g => g.split(/,\s*/).filter(x => { const k = x.toLowerCase().trim(); return g.includes("(") || !seen.has(k) && seen.add(k); }).join(", ")).filter(Boolean);
  return groups.length ? [pos, groups.join("; ")] : undefined;
}

const have = new Set(freq);
const variant = w => { // bỏ chính tả Anh–Anh khi đã có bản Anh–Mỹ
  for (const [a, b] of [[/is(e|er|ation|ing|ed)$/, "iz$1"], [/our/, "or"], [/tre$/, "ter"], [/ogue$/, "og"], [/yse$/, "yze"], [/ence$/, "ense"], [/lling$/, "ling"], [/ller$/, "ler"]])
    if (a.test(w)) { const v = w.replace(a, b); if (v !== w && have.has(v) && dict[v]) return true; }
  return ["grey", "programme", "tyre", "cheque", "pyjamas", "mum", "mummy", "mom's", "aeroplane", "aluminium", "jewellery", "sceptical", "plough", "mould", "moustache", "ageing"].includes(w);
};
const words = [];
freq.forEach((w, i) => {
  if (!/^[a-z]+(-[a-z]+)?$/.test(w) || (w.length < 2 && w !== "i" && w !== "a") || blocked.has(w) || PREFIX.test(w) || variant(w)) return;
  if (w.length < 4 && !ipa[w] && !fix.has(w)) return;
  if (upper.has(w) && w.length < 4 && i > 400) return;
  const m = meaning(w); if (!m) return;
  // tên riêng: chỉ giữ khi từ điển có nghĩa thường và WordNet cũng có
  if (Object.hasOwn(names, w) && i > 600 && !["n", "v", "a", "r"].some(p => idx[p].has(w))) return;
  if (/^[A-ZĐ]/.test(m[1]) && !["i", "tv", "english"].includes(w)) return;
  words.push({ w, p: m[0], m: m[1], s: score(w, i) });
});
words.sort((a, b) => a.s - b.s);
// cụm giao tiếp soạn tay lên đầu, rồi theo thứ tự nguồn
const orderMap = new Map([...[...fix.keys()].filter(k => k.includes(" ")), ...phr.common, ...Object.keys(phr.more)].reverse().map((k, i) => [k, -i]));
const order = k => orderMap.get(k);
const phrases = [], seenP = new Set();
for (const w of [...phr.common, ...fix.keys(), ...Object.keys(phr.more)].sort((a, b) => (order(a) - order(b)))) {
  if (phrases.length >= PHRASES || !w.includes(" ") || seenP.has(w) || !/^[a-z' -]+$/.test(w) || blocked.has(w) || PREFIX.test(w)) continue;
  seenP.add(w);
  const m = meaning(w); if (!m || w.split(" ").length > 6) continue;
  phrases.push({ w, p: m[0], m: m[1], phrase: true });
}

// ---- Câu ví dụ
const pairs = []; {
  const txt = fs.readFileSync(TATOEBA, "utf8"), re = /(?:"((?:[^"]|"")*)"|([^",\n]*)),(?:"((?:[^"]|"")*)"|([^\n]*))\n/g;
  let x; while ((x = re.exec(txt))) { const f = (q, r) => (q ?? r ?? "").replace(/""/g, '"').trim(); pairs.push([f(x[1], x[2]), f(x[3], x[4])]); }
}
const tok = s => s.toLowerCase().replace(/’/g, "'").match(/[a-z]+(?:[-'][a-z]+)*/g) || [];
const byLemma = new Map();
pairs.forEach(([en, vi], i) => {
  if (en.length < 12 || en.length > 90 || !vi || /\b(sex|kill|suicide|fuck|shit|damn|rape|Hitler)/i.test(en) || /mày|tụi bây|thằng|địt|đéo/i.test(vi)) return;
  for (const t of new Set(tok(en).flatMap(t => [t, Object.hasOwn(lemmas, t) ? lemmas[t] : t]))) (byLemma.get(t) || byLemma.set(t, []).get(t)).push(i);
});
const used = new Map();
function example(o) {
  const c = o.phrase
    ? (byLemma.get(o.w.split(" ")[0]) || []).filter(i => ` ${tok(pairs[i][0]).join(" ")} `.includes(` ${o.w} `))
    : byLemma.get(o.w) || [];
  let best, bs = Infinity;
  for (const i of c) { const s = (used.get(i) || 0) * 40 + Math.abs(pairs[i][0].length - 32); if (s < bs) bs = s, best = i; }
  if (best !== undefined) { used.set(best, (used.get(best) || 0) + 1); return pairs[best]; }
  const p = { noun: "n", verb: "v", adjective: "a", adverb: "r" }[o.p], s = p && first(o.w, p);
  if (s) {
    const stem = o.w.slice(0, Math.max(3, o.w.length - 2));
    const q = (s.gloss.match(/"[^"]+"/g) || []).map(x => x.slice(1, -1)).find(x => x.toLowerCase().includes(stem) && x.length < 100);
    if (q) return [q];
  }
}

// ---- Xuất: từ xếp theo tần suất, cụm từ rải đều vào lộ trình
const base = words.slice(0, TOTAL - phrases.length), out = [];
const step = base.length / phrases.length;
let pi = 0;
base.forEach((o, i) => { out.push(o); if (i + 1 >= (pi + 1) * step && pi < phrases.length) out.push(phrases[pi++]); });
while (pi < phrases.length) out.push(phrases[pi++]);
const PSHORT = { noun: "n", verb: "v", adjective: "adj", adverb: "adv", preposition: "prep", pronoun: "pron", conjunction: "conj", determiner: "det", interjection: "int", numeral: "num", auxiliary: "aux", phrase: "phr" };
const stat = {}, st = { ipa: 0, vi: 0, en: 0 };
const rows = out.map(o => {
  const t = o.phrase ? (o.p === "verb" ? "cumdongtu" : "giaotiep") : topicOf(o.w, o.p);
  stat[t] = (stat[t] || 0) + 1;
  const sp = cleanIpa(ipa[o.w]) || (o.phrase ? "" : "");
  const ex = example(o) || [];
  if (sp) st.ipa++; if (ex[1]) st.vi++; else if (ex[0]) st.en++;
  const r = [o.w.replace(/^i(?= |'|$)/, "I"), PSHORT[o.p] || "phr", sp || "", o.m, t, ex[0] || "", ex[1] || ""];
  while (!r.at(-1)) r.pop();
  return r;
});
if (new Set(rows.map(r => r[0])).size !== rows.length) throw new Error("trùng từ");
// Độ phủ hội thoại: các từ đầu danh sách chiếm bao nhiêu % lượt từ trong phụ đề phim
// (không tính mảnh viết tắt như 's, 'll, didn và tên riêng ngoài danh sách)
const FRAG = new Set("s t m re ll ve d don didn doesn isn wasn aren weren couldn wouldn shouldn hasn haven hadn ain won gonna wanna gotta".split(" ")), inList = new Set(rows.map(r => r[0].toLowerCase()));
let total = 0; for (const [w, c] of sc) if (!FRAG.has(w) && (inList.has(w) || !Object.hasOwn(names, w))) total += c;
const COVER = []; { let sum = 0; rows.forEach((r, i) => { sum += sc.get(r[0].toLowerCase()) || 0; if ((i + 1) % 500 === 0) COVER.push(+(sum / total * 100).toFixed(1)); }); }
console.log("cover", COVER.join(" "));
fs.writeFileSync(`${here}/../data.js`, "// Tạo bởi tools/build-data.mjs — nguồn và giấy phép: xem README\n// [từ, loại, IPA, nghĩa, chủ đề, câu ví dụ, bản dịch]\nwindow.VOCAB=[\n" + rows.map(r => JSON.stringify(r)).join(",\n") + "\n];\n// % lượt từ trong phụ đề phim được phủ sau mỗi 500 mục\nwindow.COVER=" + JSON.stringify(COVER) + ";\n");
console.log(rows.length, st, stat);
if (process.env.DUMP) fs.writeFileSync(process.env.DUMP, base.filter(o => !fix.has(o.w) && dict[o.w][1] === 1).map(o => o.w).join(" ") + "\n");
