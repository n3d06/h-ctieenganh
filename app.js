"use strict";
{
// ---------- Dữ liệu ----------
const W = window.VOCAB.map((r, i) => ({ i, w: r[0], pos: r[1], ipa: r[2], vi: r[3], t: r[4] }));
const byWord = new Map(W.map(o => [o.w, o]));
const POS = { n: "danh từ", v: "động từ", adj: "tính từ", adv: "trạng từ", prep: "giới từ", pron: "đại từ", conj: "liên từ", det: "từ hạn định", int: "thán từ", num: "số từ", aux: "trợ động từ", phr: "cụm từ" };
const GROUPS = [
  ["Nói được ngay", { nentang: "Từ nền tảng", giaotiep: "Cụm giao tiếp", cumdongtu: "Cụm động từ", trangtu: "Trạng từ", soluong: "Số và lượng", thoigian: "Thời gian" }],
  ["Con người", { giadinh: "Gia đình", connguoi: "Người quanh ta", cothe: "Cơ thể", suckhoe: "Sức khỏe", camxuc: "Cảm xúc", tinhcach: "Tính cách", quanao: "Quần áo, làm đẹp" }],
  ["Đời sống", { anuong: "Ăn uống", nhacua: "Nhà cửa", tienbac: "Tiền bạc, mua bán", giaothong: "Đi lại, giao thông", thethao: "Thể thao, giải trí", giaoduc: "Học hành", nghenghiep: "Nghề nghiệp", congnghe: "Công nghệ", maymoc: "Đồ vật, dụng cụ" }],
  ["Thế giới", { diadiem: "Địa điểm", thiennhien: "Thiên nhiên", thoitiet: "Thời tiết, mùa", dongvat: "Động vật", chatlieu: "Chất liệu", mausac: "Màu sắc" }],
  ["Hành động", { "v-dichuyen": "Di chuyển", "v-taychan": "Thao tác tay chân", "v-noi": "Nói và truyền đạt", "v-suynghi": "Suy nghĩ, quyết định", "v-chonhan": "Cho, nhận, sở hữu", "v-sinhhoat": "Sinh hoạt hằng ngày", "v-taora": "Tạo ra, biểu diễn", "v-thaydoi": "Thay đổi", "v-xahoi": "Làm việc với người khác", "v-trangthai": "Tồn tại, trạng thái", giacquan: "Nhìn, nghe, cảm nhận" }],
  ["Xã hội và ý tưởng", { tinhtu: "Tính từ miêu tả", tinhchat: "Tính chất, đặc điểm", trangthai: "Tình trạng", suynghi: "Ý nghĩ, khái niệm", ngonngu: "Ngôn ngữ, thông tin", hoatdong: "Hoạt động", sukien: "Sự kiện", xahoi: "Tổ chức, cộng đồng", luatphap: "Luật pháp, quân sự", chung: "Từ chung" }],
];
const TNAME = Object.assign({}, ...GROUPS.map(g => g[1]));
const byTopic = {};
for (const o of W) (byTopic[TNAME[o.t] ? o.t : (o.t = "chung")] ??= []).push(o);
const STAGES = [["1.000 từ đầu", 0, 1000], ["Đến 3.000", 1000, 3000], ["Đến 6.000", 3000, 6000], ["Đến 10.000", 6000, 10000]];

// ---------- Trạng thái ----------
const KEY = "vantu30", GAP = [0, 1, 2, 4, 8, 16, 30, 60], KNOWN = 6;
const blank = () => ({ w: {}, log: {}, meta: { target: 10000, days: 30, start: "", rate: 0.9, voice: "", auto: true, typing: true, theme: "auto", upd: 0 } });
let S = blank();
const now = () => Math.floor(Date.now() / 1000);
const dstr = (d = new Date()) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
const dnum = (s = dstr()) => { const [y, m, d] = s.split("-"); return Math.round(Date.UTC(y, m - 1, d) / 864e5); };

function merge(o) { // gộp tiến độ từ nơi khác: từ nào sửa sau thì giữ
  if (!o || typeof o !== "object") return;
  for (const [w, v] of Object.entries(o.w || {}))
    if (byWord.has(w) && Array.isArray(v) && v.length === 3 && v.every(Number.isFinite) && (!S.w[w] || v[2] > S.w[w][2])) S.w[w] = [Math.min(7, Math.max(0, v[0])), v[1], v[2]];
  for (const [d, v] of Object.entries(o.log || {})) if (/^\d{4}-\d\d-\d\d$/.test(d)) {
    const l = S.log[d] ??= { n: 0, r: 0, s: 0 };
    for (const k of ["n", "r", "s"]) l[k] = Math.max(l[k], +v?.[k] || 0);
  }
  const m = o.meta;
  if (m && (+m.upd || 0) > S.meta.upd) {
    const b = blank().meta;
    S.meta = {
      target: [1000, 3000, 5000, 10000].includes(m.target) ? m.target : b.target,
      days: m.days >= 7 && m.days <= 365 ? Math.round(m.days) : b.days,
      start: /^\d{4}-\d\d-\d\d$/.test(m.start) ? m.start : "",
      rate: m.rate >= .5 && m.rate <= 1.2 ? m.rate : b.rate,
      voice: String(m.voice || ""), auto: m.auto !== false, typing: m.typing !== false, theme: ["light", "dark"].includes(m.theme) ? m.theme : "auto", upd: +m.upd,
    };
  }
}
try { merge(JSON.parse(localStorage.getItem(KEY) || "null")); } catch { }

let timer, lsBroken = false;
function writeLocal() { clearTimeout(timer); timer = 0; try { localStorage.setItem(KEY, JSON.stringify(S)); } catch { lsBroken = true; } }
const shard = w => { let h = 0; for (const c of w) h = (h * 31 + c.charCodeAt(0)) >>> 0; return "p" + h % 16; };
const dirty = new Set();
function save(...ids) { ids.forEach(i => dirty.add(i)); timer ||= setTimeout(writeLocal, 400); pushSoon(); }
addEventListener("pagehide", () => { writeLocal(); push(); });
document.addEventListener("visibilitychange", () => { if (document.hidden) { writeLocal(); push(); } });

// Đồng bộ giữa các thiết bị khi trang chạy trên claude.ai; nơi khác thì bỏ qua
let col = null, synced = "local", pushT, pushing = false;
function pushSoon() { if (col) pushT ||= setTimeout(() => { pushT = 0; push(); }, 4000); }
async function push() {
  if (!col || pushing) return;
  pushing = true;
  try {
    while (dirty.size) {
      const id = dirty.values().next().value; dirty.delete(id);
      const data = id === "meta" ? { json: JSON.stringify({ meta: S.meta, log: S.log }) }
        : { json: JSON.stringify({ w: Object.fromEntries(Object.entries(S.w).filter(([w]) => shard(w) === id)) }) };
      try { await col.doc(id).set(data); synced = "ok"; } catch { dirty.add(id); synced = "err"; break; }
    }
  } finally { pushing = false; }
}
(async () => {
  try {
    if (!window.claude?.use) return;
    const [db, user] = await Promise.all([claude.use("db"), claude.use("user")]);
    const id = await user?.id();
    if (!db || !id) return;
    const c = db.collection("data/users/" + id), snap = await c.get();
    const remote = new Map();
    for (const d of snap.docs) try { const o = JSON.parse(d.data().json); remote.set(d.id, d.data().json); merge(o); } catch { }
    col = c; synced = "ok"; writeLocal();
    const ids = new Set(Object.keys(S.w).map(shard)); if (S.meta.upd) ids.add("meta");
    const parts = {}; for (const [w, v] of Object.entries(S.w)) (parts[shard(w)] ??= {})[w] = v;
    for (const i of ids) { const r = remote.get(i); if (!r || i === "meta" || Object.keys(JSON.parse(r).w || {}).length !== Object.keys(parts[i] || {}).length || Object.entries(JSON.parse(r).w).some(([w, v]) => parts[i][w]?.[2] !== v[2])) dirty.add(i); }
    push();
    if (!session && !document.activeElement?.matches("input,textarea,select")) render();
  } catch { }
})();

const today = () => S.log[dstr()] ??= { n: 0, r: 0, s: 0 };
function setWord(o, box) {
  const old = S.w[o.w], was = old && old[0] >= 1;
  S.w[o.w] = [box, dnum() + GAP[box], now()];
  if (box >= 1 && !was) today().n++;
  if (!S.meta.start) { S.meta.start = dstr(); S.meta.upd = now(); }
  save(shard(o.w), "meta");
}
const learned = o => S.w[o.w]?.[0] >= 1;
const countLearned = a => a.reduce((n, o) => n + (learned(o) ? 1 : 0), 0);
const fresh = a => a.filter(o => !S.w[o.w]);
const due = (a = W) => { const d = dnum(); return a.filter(o => S.w[o.w] && S.w[o.w][1] <= d).sort((a, b) => S.w[a.w][0] - S.w[b.w][0] || a.i - b.i); };
function plan() {
  const list = W.slice(0, S.meta.target), done = countLearned(list), day = S.meta.start ? Math.max(0, dnum() - dnum(S.meta.start)) : 0;
  const n = today().n, over = day >= S.meta.days, base = Math.ceil(S.meta.target / S.meta.days);
  const left = Math.max(0, S.meta.target - Math.max(0, done - n));
  const quota = Math.min(left, over ? base : Math.ceil(left / (S.meta.days - day)));
  return { list, done, day, over, n, quota, need: Math.max(0, quota - n) };
}

// ---------- Tiện ích ----------
const $ = (s, r = document) => r.querySelector(s);
const esc = s => String(s).replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
const fmt = n => Number(n).toLocaleString("vi-VN");
const pct = (a, b) => b ? a / b * 100 : 0;
const shuffle = a => { a = [...a]; for (let i = a.length; i > 1;) { const j = Math.random() * i-- | 0;[a[i], a[j]] = [a[j], a[i]]; } return a; };
const svg = d => `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${d}"/></svg>`;
const ICON = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 9v6h4l5 4V5L8 9z"/><path class="w1" d="M16.5 8.5a5 5 0 0 1 0 7"/><path class="w2" d="M19 6a8.5 8.5 0 0 1 0 12"/></svg>';
const TICK = svg("M5 12.5l5 5L19.5 7"), CROSS = svg("M6 6l12 12M18 6L6 18"), BACK = svg("M19 12H5M11 6l-6 6 6 6");
const sayBtn = t => `<button class="say" data-say="${esc(t)}" aria-label="Nghe: ${esc(t)}">${ICON}</button>`;
const bar = p => `<div class="bar"><i style="width:${p > 0 ? Math.max(p, .7).toFixed(1) : 0}%"></i></div>`;
const count = n => `<span data-n="${n}">${fmt(n)}</span>`;
let toastT;
function toast(t) { const b = $("#toast"); b.textContent = t; b.classList.add("on"); clearTimeout(toastT); toastT = setTimeout(() => b.classList.remove("on"), 3500); }

// ---------- Chuyển động (tắt hết khi máy bật giảm chuyển động) ----------
const calm = matchMedia("(prefers-reduced-motion: reduce)"), EASE = "cubic-bezier(.2,.8,.2,1)";
const move = (el, frames, ms = 400, o = {}) => el && !calm.matches ? el.animate(frames, { duration: ms, easing: EASE, fill: "backwards", ...o }) : null;
const cascade = (els, frames, gap = 40, ms = 400, most = 16) => [...els].slice(0, most).forEach((el, i) => move(el, frames, ms, { delay: i * gap }));
const RISE = [{ opacity: 0, transform: "translateY(16px)" }, { opacity: 1, transform: "none" }];
const SHAKE = [0, -10, 9, -6, 4, 0].map(x => ({ transform: `translateX(${x}px)` }));
const POP = [{ transform: "scale(.6)", opacity: 0 }, { transform: "scale(1.08)", opacity: 1, offset: .6 }, { transform: "none", opacity: 1 }];
function countUp(root) {
  if (!calm.matches) for (const el of root.querySelectorAll("[data-n]")) {
    const n = +el.dataset.n, t0 = performance.now(), ms = 800;
    if (n) (function tick(t) { const k = Math.min(1, Math.max(0, t - t0) / ms); el.textContent = fmt(Math.round(n * (1 - (1 - k) ** 3))); if (k < 1 && el.isConnected) requestAnimationFrame(tick); })(t0);
  }
}
function enter(root, dir = 0) { // cả trang trượt vào, số đếm lên, thanh chạy dài ra
  move(root, [{ opacity: 0, transform: dir ? `translateX(${dir * 32}px)` : "translateY(16px)" }, { opacity: 1, transform: "none" }], 350);
  cascade(root.querySelectorAll(".bar i"), [{ transform: "scaleX(0)" }, { transform: "none" }], 30, 700, 24);
  cascade(root.querySelectorAll(".days i"), [{ transform: "scaleY(0)" }, { transform: "none" }], 25, 500, 30);
  cascade(root.querySelectorAll(".days span"), [{ opacity: 0, transform: "scale(.7)" }, { opacity: 1, transform: "none" }], 12, 300, 30);
  cascade(root.querySelectorAll(".topics button, .words li, .hist div"), RISE, 25);
  countUp(root);
}
function confetti() {
  if (calm.matches) return;
  for (let i = 0; i < 40; i++) {
    const b = document.createElement("i"), x = (Math.random() - .5) * Math.min(innerWidth, 720), y = -innerHeight * (.25 + Math.random() * .4);
    b.className = "bit"; b.style.cssText = `left:50%;top:70%;background:${["#1d5fd1", "#8ab6ff", "#2f9e62", "#e8a317"][i % 4]}`;
    study.append(b);
    b.animate([{ transform: "none", easing: "cubic-bezier(.1,.7,.4,1)" }, { transform: `translate(${x}px,${y}px) rotate(${x}deg)`, offset: .4, easing: "cubic-bezier(.5,0,.9,.6)" }, { transform: `translate(${x * 1.3}px,${innerHeight * .4}px) rotate(${x * 4}deg)` }], { duration: 1600 + Math.random() * 900 }).onfinish = () => b.remove();
  }
}

// Đọc thành tiếng: dùng giọng trình duyệt, nếu im lặng thì dùng giọng Claude (khi có)
const synth = window.speechSynthesis;
const voices = () => (synth?.getVoices() || []).filter(v => /^en/i.test(v.lang));
let cloud = null, useCloud = !synth, sayN = 0, utter = null;
(async () => { try { cloud = await window.claude?.use?.("tts") || null; } catch { } })();
const noVoice = () => toast("Không phát được tiếng ở đây. Hãy dùng app Android hoặc mở trang bằng Chrome.");
function hush() { sayN++; synth?.cancel(); try { cloud?.stop(); } catch { } }
async function sayCloud(text) {
  if (!cloud) return noVoice();
  const n = sayN;
  try { await cloud.speak(text, { language: "en", rate: Math.max(.7, S.meta.rate) }); }
  catch (e) { if (n === sayN && /not_granted|unavailable|rate_limited/.test(e?.code)) noVoice(); }
}
function say(text) {
  hush(); wave(text); chat();
  const n = sayN;
  if (useCloud) return void sayCloud(text);
  const u = utter = new SpeechSynthesisUtterance(text), vs = voices(); // giữ tham chiếu để Chrome không hủy giữa chừng
  const v = vs.find(v => v.name === S.meta.voice) || vs.find(v => v.lang === "en-US" && /google|samantha|natural|aria|jenny/i.test(v.name)) || vs.find(v => /en.US/i.test(v.lang)) || vs[0];
  if (v) u.voice = v;
  u.lang = v?.lang || "en-US"; u.rate = S.meta.rate;
  let started = false;
  const fail = () => { if (started || n !== sayN) return; started = true; synth.cancel(); if (cloud) useCloud = true; sayCloud(text); };
  u.onstart = u.onend = () => started = true;
  u.onerror = e => { if (e.error !== "not-allowed" && e.error !== "canceled" && e.error !== "interrupted") fail(); else started = true; };
  // Chrome bỏ qua câu đọc nếu gọi ngay sau cancel()
  setTimeout(() => { if (n !== sayN) return; synth.resume(); synth.speak(u); setTimeout(fail, 2500); }, 60);
}
document.addEventListener("click", e => { const b = e.target.closest("[data-say]"); if (b) say(b.dataset.say); });
const wave = text => document.querySelectorAll(".say").forEach(b => { if (b.dataset.say === text) { b.classList.remove("on"); void b.offsetWidth; b.classList.add("on"); } });

// ---------- Nghé ----------
const guide = (mood, text) => `<div class="guide"><button class="pet" aria-label="Nghé">${nghe(mood)}</button><p>${text}</p></div>`;
function mood(m, root = study) { const n = $(".nghe", root); if (n) n.setAttribute("class", "nghe " + m); }
function bubble(m, html, cls = "") { mood(m); const p = $(".guide p", study); if (!p) return; p.className = cls; p.innerHTML = html; move(p, POP, 320); }
let chatT;
function chat() { const n = document.querySelector("#study:not([hidden]) .nghe") || $(".nghe", main); if (!n || !/idle|think/.test(n.getAttribute("class"))) return; clearTimeout(chatT); n.classList.add("talk"); chatT = setTimeout(() => n.classList.remove("talk"), 800); }
document.addEventListener("click", e => { const b = e.target.closest(".pet"); if (!b) return; const n = $(".nghe", b), old = n.getAttribute("class"); if (/happy/.test(old)) return; n.setAttribute("class", "nghe happy"); setTimeout(() => n.isConnected && n.classList.contains("happy") && n.setAttribute("class", old.replace(" talk", "")), 1100); });
function streak() { let n = 0; for (let d = new Date(), i = 0; ; d.setDate(d.getDate() - 1), i++) { const l = S.log[dstr(d)]; if (l && l.n + l.r + l.s) n++; else if (i) return n; } }
function greet(p, d) {
  const k = streak();
  if (!p.done && !p.n) return ["idle", "Chào bạn, mình là Nghé. Bắt đầu với 20 từ nhé?"];
  if (!p.need) return ["happy", d ? `Đủ từ mới rồi! Còn ${fmt(d)} từ cần ôn nữa thôi.` : "Đủ chỉ tiêu hôm nay rồi, nghỉ chút đi!"];
  if (d) return ["think", `Có ${fmt(d)} từ cần ôn, ôn trước cho đỡ quên nhé.`];
  if (p.n) return ["idle", `Hôm nay đã thêm ${fmt(p.n)} từ, học tiếp nào!`];
  return ["idle", k > 1 ? `${fmt(k)} ngày liên tiếp rồi, giữ nhịp nhé!` : "Hôm nay học tiếp nhé!"];
}

const reviewBtns = (at, d, pool) => `<div class="pair"><button data-act="review${at}" ${d ? "" : "disabled"}>Ôn ${fmt(d)} từ</button><button data-act="quiz${at}" ${pool.some(learned) ? "" : "disabled"}>Trắc nghiệm</button></div>`;

// ---------- Trang ----------
let view = "hom-nay", topic = null, query = "", shown = 60, filter = "all";
const main = $("#main");
const pages = {
  "hom-nay"() {
    const p = plan(), d = due().length, l = today();
    const first = S.meta.start ? dnum(S.meta.start) : dnum(), from = Math.max(0, Math.min(p.day - 14, S.meta.days - 30)), base = Math.ceil(S.meta.target / S.meta.days);
    const cells = Array.from({ length: Math.min(30, Math.max(S.meta.days, p.day + 1) - from) }, (_, i) => {
      const k = from + i, key = new Date((first + k) * 864e5).toISOString().slice(0, 10), n = S.log[key]?.n || 0, f = Math.min(1, n / base);
      return `<span class="${f >= 1 ? "full" : f ? "some" : ""}${k === p.day ? " now" : ""}" title="Ngày ${k + 1}: ${fmt(n)} từ mới"><i style="height:${f && Math.max(12, f * 100)}%"></i><b>${k + 1}</b></span>`;
    });
    main.innerHTML = `
    <div class="today">
      <div>${guide(...greet(p, d))}<section class="panel task" aria-label="Nhiệm vụ hôm nay">
        <h1>${p.over ? `Ngày ${p.day + 1}` : `Ngày ${p.day + 1} trên ${S.meta.days}`}</h1>
        <div class="count"><div class="big">${count(p.need || p.n)}</div><p>${p.need ? "từ mới còn lại hôm nay" : p.done >= S.meta.target ? "từ mới hôm nay, đã hết danh sách" : "từ mới hôm nay, đủ chỉ tiêu rồi"}</p></div>
        <div class="meter">${bar(Math.min(100, pct(p.n, p.quota)))}<p class="note">Đã học ${fmt(p.n)} trên ${fmt(p.quota)} từ, ôn ${fmt(l.r)} lượt</p></div>
        <div class="acts">${fresh(p.list).length ? `<button class="go" data-act="learn">Học ${Math.min(20, fresh(p.list).length)} từ tiếp theo</button>` : ""}
        ${reviewBtns("", d, W)}</div>
      </section></div>
      <div class="side">
        <section><h2>Lịch học</h2><div class="days">${cells.join("")}</div><p class="note">Ô đầy là ngày học đủ ${fmt(base)} từ mới. Ô có viền là hôm nay.</p></section>
        <section><h2>Đã học ${fmt(p.done)} trên ${fmt(S.meta.target)} từ</h2>
          ${STAGES.filter(s => s[1] < S.meta.target).map(([n, a, b]) => { const s = W.slice(a, b), k = countLearned(s); return `<div class="stage"><span>${n}</span>${bar(pct(k, s.length))}<span class="num">${fmt(k)}</span></div>`; }).join("")}
          <p class="note">3.000 mục đầu phủ khoảng ${Math.floor(COVER[5])}% số từ người ta nói trong phim, nên hãy học chắc phần này trước.</p></section>
      </div>
    </div>`;
  },
  "chu-de"() {
    if (topic) return topicPage();
    main.innerHTML = `<h1>${Object.keys(byTopic).length} chủ đề</h1>
      <p class="soft">Trong mỗi chủ đề, từ thông dụng đứng trước.</p>
      <div class="tools"><input id="q" type="search" placeholder="Tìm từ tiếng Anh hoặc nghĩa tiếng Việt" aria-label="Tìm từ" value="${esc(query)}"></div>
      <div id="found"></div>`;
    list();
  },
  "tien-do"() {
    const p = plan(), all = countLearned(W), firm = W.filter(o => S.w[o.w]?.[0] >= 4).length, m = S.meta;
    const days = Array.from({ length: 14 }, (_, i) => { const d = new Date(); d.setDate(d.getDate() - i); return [d, S.log[dstr(d)] || { n: 0, r: 0 }]; });
    const top = Math.max(1, ...days.map(([, l]) => l.n));
    main.innerHTML = `<h1>Tiến độ</h1>
      <div class="figs">${[[all, "từ đã học"], [firm, "từ nhớ chắc"], [due().length, "từ cần ôn hôm nay"], [streak(), "ngày học liên tiếp"]].map(([n, t]) => `<div><b>${count(n)}</b><span>${t}</span></div>`).join("")}</div>
      <div class="cols">
        <section><div class="set"><h2>Từ mới 14 ngày gần đây</h2><div class="hist">${days.map(([d, l]) => `<div><span class="num">${d.getDate()}/${d.getMonth() + 1}</span>${bar(pct(l.n, top))}<span class="num">${fmt(l.n)}</span></div>`).join("")}</div></div></section>
        <section><div class="set"><h2>Cài đặt</h2>
          <form id="set">
            <label>Giao diện<select id="theme">${[["auto", "Theo máy"], ["light", "Sáng"], ["dark", "Tối"]].map(([v, t]) => `<option value="${v}" ${v === m.theme ? "selected" : ""}>${t}</option>`).join("")}</select></label>
            <label>Mục tiêu<select id="target">${[1000, 3000, 5000, 10000].map(n => `<option value="${n}" ${n === m.target ? "selected" : ""}>${fmt(n)} từ</option>`).join("")}</select></label>
            <label>Số ngày<input id="days" type="number" min="7" max="365" value="${m.days}"></label>
            ${!voices().length ? "" : `<label>Giọng đọc<select id="voice"><option value="">Tự chọn</option>${voices().map(v => `<option ${v.name === m.voice ? "selected" : ""} value="${esc(v.name)}">${esc(v.name)} (${esc(v.lang)})</option>`).join("")}</select></label>`}
            <label>Tốc độ đọc<select id="rate">${[[.7, "Chậm"], [.9, "Vừa"], [1, "Bình thường"], [1.15, "Nhanh"]].map(([v, t]) => `<option value="${v}" ${v === m.rate ? "selected" : ""}>${t}</option>`).join("")}</select></label>
            <button type="button" data-act="test">Nghe thử</button>
            <label class="check"><input id="auto" type="checkbox" ${m.auto ? "checked" : ""}>Tự đọc từ khi mở thẻ</label>
            <label class="check"><input id="typing" type="checkbox" ${m.typing ? "checked" : ""}>Kiểm tra bằng cách gõ từ</label>
          </form></div>
          <div class="set"><h2>Sao lưu</h2>
          <p class="note">${synced === "ok" ? "Tiến độ đang được lưu vào tài khoản Claude của bạn và đồng bộ giữa các thiết bị." : synced === "err" ? "Chưa đồng bộ được. Tiến độ vẫn được giữ trên máy này và sẽ gửi lại sau." : lsBroken ? "Trình duyệt đang chặn lưu dữ liệu. Hãy sao chép mã tiến độ trước khi đóng trang." : "Tiến độ chỉ nằm trên trình duyệt này. Sao chép mã để chuyển sang máy khác."}</p>
          <div class="acts"><button data-act="export">Sao chép mã tiến độ</button><button class="risk" data-act="reset">Xóa tiến độ</button></div>
          <label>Dán mã để khôi phục<textarea id="code" rows="3"></textarea></label>
          <div class="acts"><button data-act="import">Khôi phục</button></div></div>
        </section>
      </div>
      <p class="note src">Nghĩa và phiên âm: <a href="https://en.wiktionary.org/">Wiktionary</a> qua bộ dữ liệu <a href="https://www.npmjs.com/package/@langle/en-vi">Langle</a> (CC BY-SA 4.0), một phần nghĩa do AI soạn. Chủ đề: WordNet 3.1. Tần suất văn nói: SUBTLEX-US. Thấy nghĩa lạ, hãy tra thêm từ điển.</p>`;
  },
};
const ORDER = Object.keys(pages);
function slidePip() { const a = $("nav a[aria-current]"), p = $(".pip"); if (a) { p.style.width = a.offsetWidth + "px"; p.style.transform = `translateX(${a.offsetLeft}px)`; } }
addEventListener("resize", slidePip); document.fonts?.ready.then(slidePip);
const hostTheme = document.documentElement.dataset.theme; // nơi nhúng trang có thể đã chọn sẵn
let painted = "auto";
function paint() {
  const t = S.meta.theme, d = document.documentElement.dataset;
  if (t === painted) return;
  painted = t;
  if (t !== "auto") d.theme = t; else if (hostTheme) d.theme = hostTheme; else delete d.theme;
}
function render() {
  paint();
  const h = location.hash.slice(1) || "hom-nay"; view = pages[h] ? h : "hom-nay";
  document.querySelectorAll("nav a").forEach(a => a.getAttribute("href") === "#" + view ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current"));
  slidePip(); pages[view]();
}
addEventListener("hashchange", () => { const old = ORDER.indexOf(view); topic = null; query = ""; render(); scrollTo(0, 0); enter(main, Math.sign(ORDER.indexOf(view) - old)); });

const RING = svg("M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16"), HALF = svg("M12 4a8 8 0 1 0 0 16zM12 4a8 8 0 0 1 0 16"), TWICE = svg("M2 13l5 5L16 7M12 17l1 1L22 7");
const status = o => { const b = S.w[o.w]?.[0]; const [c, i, t] = b === undefined ? ["", RING, "Chưa học"] : b < 1 ? ["", HALF, "Đang học"] : b >= 4 ? [" done", TWICE, "Nhớ chắc"] : [" done", TICK, "Đã học"]; return `<span class="mark${c}">${i}${t}</span>`; };
const rows = a => `<ul class="words">${a.map(o => `<li>${sayBtn(o.w)}<div><b lang="en">${esc(o.w)}</b><small><span class="ipa">${esc(o.ipa)}</span> ${POS[o.pos] || ""}</small></div><span>${esc(o.vi)}</span>${status(o)}</li>`).join("")}</ul>`;
const strip = s => s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/đ/g, "d");
function list() {
  const box = $("#found"), q = query.trim().toLowerCase();
  if (q) {
    const plain = strip(q), acc = plain !== q;
    const hit = W.map(o => { const v = o.vi.toLowerCase(), t = acc ? v : strip(v), k = acc ? q : plain; return [o.w === q ? 0 : o.w.startsWith(q) ? 1 : (" " + t.replace(/[,;()]/g, " ") + " ").includes(" " + k + " ") ? 2 : o.w.includes(q) ? 3 : 9, o]; }).filter(x => x[0] < 9).sort((a, b) => a[0] - b[0] || a[1].i - b[1].i).slice(0, 60).map(x => x[1]);
    box.innerHTML = hit.length ? rows(hit) : `<div class="none">${nghe("sad")}<p>Nghé không tìm thấy “${esc(query)}”. Thử dạng gốc của từ, ví dụ “go” thay cho “went”.</p></div>`;
    return;
  }
  box.innerHTML = GROUPS.map(([g, ts]) => `<section class="group"><h2>${g}</h2><div class="topics">${Object.entries(ts).filter(([k]) => byTopic[k]).map(([k, n]) => { const a = byTopic[k], c = countLearned(a); return `<button data-topic="${k}"><span>${n}</span><span class="num">${fmt(c)} / ${fmt(a.length)}</span>${bar(pct(c, a.length))}</button>`; }).join("")}</div></section>`).join("");
}
function topicPage() {
  const a = byTopic[topic], c = countLearned(a), d = due(a).length, f = fresh(a).length;
  const L = filter === "new" ? a.filter(o => !learned(o)) : filter === "done" ? a.filter(learned) : a;
  main.innerHTML = `<div class="top"><button class="plain" data-act="topics">${BACK}Tất cả chủ đề</button><h1>${TNAME[topic]}</h1>
    <p class="soft">Đã học ${fmt(c)} trên ${fmt(a.length)} từ</p>
    <div class="acts">${f ? `<button class="go" data-act="learn-topic">Học ${Math.min(20, f)} từ tiếp theo</button>` : ""}${reviewBtns("-topic", d, a)}
      <select id="filter" aria-label="Lọc từ" style="width:auto">${[["all", "Tất cả từ"], ["new", "Chưa học xong"], ["done", "Đã học"]].map(([v, t]) => `<option value="${v}" ${v === filter ? "selected" : ""}>${t}</option>`).join("")}</select></div></div>
    ${L.length ? rows(L.slice(0, shown)) : "<p>Chưa có từ nào ở mục này.</p>"}
    ${L.length > shown ? `<button data-act="more">Xem thêm ${Math.min(60, L.length - shown)} từ</button>` : ""}`;
}

main.addEventListener("input", e => {
  if (e.target.id === "q") { query = e.target.value; list(); }
});
main.addEventListener("change", e => {
  const id = e.target.id, m = S.meta;
  if (id === "filter") { filter = e.target.value; shown = 60; return topicPage(); }
  if (!["target", "days", "voice", "rate", "auto", "typing", "theme"].includes(id)) return;
  if (id === "days") { m.days = Math.min(365, Math.max(7, Math.round(+e.target.value) || 30)); e.target.value = m.days; }
  else m[id] = e.target.type === "checkbox" ? e.target.checked : id === "voice" || id === "theme" ? e.target.value : +e.target.value;
  m.upd = now(); save("meta"); if (id === "theme") paint(); toast("Đã lưu");
  if (id === "voice" || id === "rate") say("Nice to meet you.");
});
let armed = 0;
main.addEventListener("click", async e => {
  const t = e.target.closest("[data-topic]"); if (t) { topic = t.dataset.topic; shown = 60; filter = "all"; topicPage(); enter(main, 1); return scrollTo(0, 0); }
  const b = e.target.closest("[data-act]"); if (!b) return;
  const act = {
    learn: () => startLearn(plan().list), review: () => startReview(W),
    "learn-topic": () => startLearn(byTopic[topic]), "review-topic": () => startReview(byTopic[topic]), quiz: () => startQuiz(W), "quiz-topic": () => startQuiz(byTopic[topic]),
    test: () => say("Hello, nice to meet you."), topics: () => { topic = null; render(); enter(main, -1); }, more: () => { shown += 60; topicPage(); },
    async export() {
      const code = JSON.stringify(S);
      try { await navigator.clipboard.writeText(code); toast("Đã sao chép mã tiến độ"); }
      catch { $("#code").value = code; $("#code").select(); toast("Mã nằm trong ô bên dưới, hãy sao chép thủ công"); }
    },
    import() {
      let o; try { o = JSON.parse($("#code").value); if (!o.w) throw 0; } catch { return toast("Mã không đúng. Hãy dán toàn bộ mã đã sao chép."); }
      merge(o); save("meta", ...Object.keys(S.w).map(shard)); render(); toast(`Đã khôi phục, hiện có ${fmt(countLearned(W))} từ`);
    },
    reset() {
      if (Date.now() - armed > 5000) { armed = Date.now(); b.textContent = "Bấm lần nữa để xóa hết"; return; }
      armed = 0; const ids = new Set(Object.keys(S.w).map(shard)); S = blank(); S.meta.upd = now(); save("meta", ...ids); render(); enter(main); toast("Đã xóa tiến độ");
    },
  }[b.dataset.act]; act?.();
});

// ---------- Phiên học ----------
const study = $("#study");
let session = null, opener = null;
function startLearn(pool) {
  const f = fresh(pool), a = f.slice(0, 20);
  if (!a.length) return toast("Đã học hết từ ở mục này");
  const q = [];
  for (let i = 0; i < a.length; i += 5) { const g = a.slice(i, i + 5); g.forEach(o => q.push({ o, k: "new" })); shuffle(g).forEach(o => q.push({ o, k: "pick" })); }
  shuffle(a).forEach(o => q.push({ o, k: "type" }));
  open({ q, spare: f.slice(20), total: q.length, done: 0, learned: 0, known: 0, got: [], pct: 0, wrong: new Set(), again: () => startLearn(pool), pool });
}
function startReview(pool) {
  const a = due(pool).slice(0, 40);
  if (!a.length) return toast("Không có từ nào cần ôn lúc này");
  open({ q: a.map(o => ({ o, k: "flip" })), total: a.length, done: 0, learned: 0, known: 0, got: [], pct: 0, wrong: new Set(), again: () => startReview(pool), pool, review: true });
}
// Trắc nghiệm 20 từ, xen kẽ chọn nghĩa và chọn từ. Ưu tiên từ đến hạn, còn chỗ thì lấy thêm từ đã học
function startQuiz(pool) {
  const d = due(pool), has = new Set(d), a = [...d, ...shuffle(pool.filter(o => learned(o) && !has.has(o)))].slice(0, 20);
  if (!a.length) return toast("Hãy học vài từ trước đã");
  open({ q: shuffle(a).map((o, i) => ({ o, k: i % 2 ? "pickEn" : "pick" })), total: a.length, done: 0, learned: 0, known: 0, got: [], pct: 0, wrong: new Set(), again: () => startQuiz(pool), pool, review: true, quiz: true });
}
function record(o, ok) {
  const box = S.w[o.w]?.[0] ?? 0, failed = session.wrong.has(o.w);
  if (!ok) { S.w[o.w] = [Math.min(box, 1), dnum(), now()]; return save(shard(o.w)); } // vẫn tính là đã học, chỉ ôn lại từ đầu
  today().r++;
  if (!failed && S.w[o.w]?.[1] > dnum()) return save("meta"); // làm trước hạn thì không đẩy lịch ôn ra xa hơn
  setWord(o, failed ? 1 : Math.min(7, Math.max(1, box + 1)));
}
function open(s) { if (!session) opener = document.activeElement; session = s; study.hidden = false; document.body.style.overflow = "hidden"; study.innerHTML = ""; move(study, [{ opacity: 0, transform: "translateY(48px)" }, { opacity: 1, transform: "none" }], 350); step(); }
function close() { session = null; hush(); study.hidden = true; study.innerHTML = ""; document.body.style.overflow = ""; render(); enter(main); (opener?.isConnected ? opener : main).focus(); }
let leaving = "";
function next(ok) {
  const it = session.q.shift(); leaving ||= ok ? "done" : "back";
  if (ok) session.done++; else { session.wrong.add(it.o.w); session.q.splice(Math.min(3, session.q.length), 0, it); }
  step();
}
const head = o => `<div class="kind">${TNAME[o.t]}</div><div class="body">`;
const wordHtml = o => `<div class="word" lang="en">${esc(o.w)}</div><div class="line">${sayBtn(o.w)}<span class="ipa">${esc(o.ipa)}</span><span>${POS[o.pos] || ""}</span></div>`;
function distract(o, f) {
  const near = W.slice(Math.max(0, o.i - 400), o.i + 400), a = [], seen = new Set([f(o)]), first = new Set(o.vi.split(/[,;]\s*/));
  for (const x of [...shuffle(near.filter(x => x.pos === o.pos)), ...shuffle(near)]) {
    if (seen.has(f(x)) || x.vi.split(/[,;]\s*/).some(v => first.has(v))) continue;
    seen.add(f(x)); a.push(x); if (a.length === 3) break;
  }
  return shuffle([o, ...a]);
}
function step() {
  const s = session, it = s.q[0];
  if (!it) return finish();
  const o = it.o;
  let card, ctrl, kind = it.k;
  if (kind === "type" && !S.meta.typing) kind = "pickEn";
  if (kind === "new") {
    card = head(o) + wordHtml(o) + `<p class="mean">${esc(o.vi)}</p>`;
    ctrl = `<div class="ctrl"><button data-k="known">Biết rồi <kbd>1</kbd></button><button class="go" data-k="study">Học từ này <kbd>Enter</kbd></button></div>`;
  } else if (kind === "flip") {
    card = head(o) + wordHtml(o) + `<p class="mean ans" hidden>${esc(o.vi)}</p>`;
    ctrl = `<div class="ctrl one"><button class="go" data-k="reveal">Xem nghĩa <kbd>Enter</kbd></button></div>`;
  } else if (kind === "type") {
    const mask = o.w.split(" ").map(p => p[0] + p.slice(1).replace(/[a-z]/gi, " _")).join("   ");
    card = head(o) + `<div class="word mid">${esc(o.vi)}</div><p class="line">${POS[o.pos] || ""}, gợi ý: ${esc(mask)}</p><form id="tf"><input id="ti" lang="en" autocomplete="off" autocapitalize="off" autocorrect="off" spellcheck="false" aria-label="Từ tiếng Anh"></form><div class="ans" hidden></div>`;
    ctrl = `<div class="ctrl"><button data-k="giveup">Không nhớ</button><button class="go" data-k="check">Kiểm tra <kbd>Enter</kbd></button></div>`;
  } else {
    const en = kind === "pickEn", op = distract(o, x => en ? x.w : x.vi); it.op = op;
    card = head(o) + (en ? `<div class="word mid">${esc(o.vi)}</div>` : wordHtml(o)) + `<div class="ans" hidden></div>`;
    ctrl = `<div class="opts">${op.map((x, i) => `<button data-o="${i}"><kbd>${i + 1}</kbd><span>${esc(en ? x.w : x.vi)}</span></button>`).join("")}</div>`;
  }
  s.state = kind; s.lock = false;
  const ask = { new: ["idle", "Từ mới đây, nghe thử nhé"], flip: ["think", "Còn nhớ từ này không?"], type: ["think", "Gõ từ tiếng Anh nào"], pick: ["think", "Từ này nghĩa là gì?"], pickEn: ["think", "Từ này tiếng Anh là gì?"] }[kind];
  const old = $(".card", study), box = old && { top: old.offsetTop, height: old.offsetHeight }, was = s.pct; s.pct = pct(s.done, s.total);
  study.innerHTML = `<div class="bartop"><button data-k="exit">${CROSS}Thoát</button>${bar(s.pct)}<span class="num">${s.done}/${s.total}</span></div>
    <div class="desk">${guide(...ask)}<section class="panel card">${card}</div></section><div id="ctrl">${ctrl}</div></div>`;
  move($(".bartop i", study), [{ width: was + "%" }, { width: s.pct + "%" }], 500);
  if (old && !calm.matches) { // thuộc thì thẻ bay đi, biết rồi thì bay sang phải, sai thì rơi lại xuống chồng bài
    old.classList.add("ghost"); old.style.height = box.height + "px"; old.style.top = box.top + "px"; old.inert = true; old.querySelectorAll("[id]").forEach(e => e.removeAttribute("id"));
    $(".desk", study).append(old);
    const to = { done: "translate(-110%,-24px) rotate(-8deg)", known: "translate(110%,-24px) rotate(8deg)", back: "translateY(64px) scale(.85)" }[leaving] || "none";
    move(old, [{ opacity: 1, transform: "none" }, { opacity: 0, transform: to }], 380, { easing: "ease-in", fill: "forwards" }).onfinish = () => old.remove();
  }
  leaving = "";
  move($(".card", study), [{ opacity: 0, transform: "translateY(24px) scale(.94)" }, { opacity: 1, transform: "none" }], 420, { delay: old ? 90 : 0 });
  move($(".guide p", study), POP, 320);
  cascade($(".body", study).children, RISE, 60, 360);
  cascade(study.querySelectorAll(".opts button"), RISE, 50, 320);
  study.scrollTop = 0;
  if (kind === "type") $("#ti").focus({ preventScroll: true }); else ($(".go", study) || $(".opts button", study)).focus({ preventScroll: true });
  if (S.meta.auto && kind !== "type" && kind !== "pickEn") say(o.w);
}
function settle(ok) { // chấm xong một câu gõ hoặc chọn từ
  const s = session, it = s.q[0], o = it.o;
  s.lock = true; s.ok = ok;
  const a = $(".ans", study), typed = $("#ti");
  if (typed) typed.readOnly = true;
  bubble(ok ? "happy" : "sad", ok ? TICK + ["Đúng rồi!", "Chuẩn luôn!", "Giỏi quá!"][s.done % 3] : CROSS + "Chưa đúng, lát nữa mình hỏi lại nhé", "verdict" + (ok ? " ok" : ""));
  if (it.k === "type" && !ok) { a.hidden = false; a.innerHTML = `<p class="mean" lang="en">${esc(o.w)}</p>`; move(a, POP, 350); }
  if (!ok) move($(".card", study), SHAKE, 420, { easing: "linear" });
  say(o.w);
  if (s.review) record(o, ok);
  else if (it.k === "pick") { if (!S.w[o.w]) setWord(o, 0); }
  else if (ok) { setWord(o, 1); s.learned++; s.got.push(o); }
  else setWord(o, 0);
  if (ok) s.auto = setTimeout(() => { if (session === s && s.lock && s.q[0] === it) next(true); }, 750);
  else { if (it.k !== "pick") $("#ctrl .ctrl")?.remove(); $("#ctrl").insertAdjacentHTML("beforeend", `<div class="ctrl one"><button class="go" data-k="next">Tiếp tục <kbd>Enter</kbd></button></div>`); $("[data-k=next]", study).focus(); }
}
function finish() {
  const s = session, p = plan(), wrong = [...s.wrong].map(w => byWord.get(w));
  s.state = "end";
  const more = s.review ? due(s.pool).length : fresh(s.pool).length;
  const was = s.pct, total = s.review ? s.total : s.learned + s.known;
  study.innerHTML = `<div class="bartop"><button data-k="exit">${BACK}Về trang chính</button>${bar(100)}<span></span></div>
    <div class="desk fit"><section class="panel card"><div class="kind">Xong một lượt</div><div class="body">${nghe("cheer", 128)}
    <div class="count"><div class="big">${count(total)}</div><p>${s.review ? "từ đã ôn" : "từ thêm vào vốn từ"}</p></div>
    <p>${s.quiz ? `Đúng ngay lần đầu ${s.total - s.wrong.size} trên ${s.total} từ. ` : ""}${s.review ? (more ? `Còn ${fmt(more)} từ cần ôn.` : "Hết từ cần ôn hôm nay.") : `Trong đó ${fmt(s.known)} từ bạn đã biết. ${p.need ? `Còn ${fmt(p.need)} từ nữa là đủ hôm nay.` : "Bạn đã đủ số từ của hôm nay."}`}</p>
    ${s.got.length ? `<div><h2>Từ vừa học</h2><div class="got">${s.got.map(o => `<button data-say="${esc(o.w)}" lang="en">${esc(o.w)}</button>`).join("")}</div></div>` : ""}
    ${wrong.length ? `<div><h2>Từ hay sai</h2><div class="miss">${wrong.map(o => `<div class="line">${sayBtn(o.w)}<span><b>${esc(o.w)}</b> ${esc(o.vi)}</span></div>`).join("")}</div></div>` : ""}</div></section>
    <div id="ctrl"><div class="ctrl one">${more || s.quiz ? `<button class="go" data-k="again">${s.quiz ? "Làm tiếp" : s.review ? "Ôn tiếp" : "Học tiếp"} <kbd>Enter</kbd></button>` : ""}</div></div></div>`;
  move($(".bartop i", study), [{ width: was + "%" }, { width: "100%" }], 500);
  move($(".card", study), [{ opacity: 0, transform: "translateY(48px) scale(.94)" }, { opacity: 1, transform: "none" }], 500);
  cascade(study.querySelectorAll(".got button, .miss .line"), POP, 45, 350, 40);
  countUp(study); if (total) confetti();
  study.scrollTop = 0;
  ($(".go", study) || $("[data-k=exit]", study)).focus({ preventScroll: true });
}
function act(k) {
  const s = session; if (!s) return;
  const it = s.q[0], o = it?.o;
  if (k === "exit") return close();
  if (k === "again") return s.again();
  if (k === "next" && s.lock) return next(false);
  if (s.lock) return;
  if (k === "study") return next(true);
  if (k === "known") {
    setWord(o, KNOWN); s.known++; leaving = "known";
    const sub = s.known <= 60 && s.spare.shift();
    if (sub) { s.q.forEach(x => { if (x.o === o) x.o = sub; }); s.q.unshift({ o, k: "new" }); s.done--; }
    else { const n = s.q.length; s.q = [it, ...s.q.filter(x => x.o !== o)]; s.total -= n - s.q.length; }
    return next(true);
  }
  if (k === "reveal") {
    const card = $(".card", study), ans = $(".ans", study); s.state = "grade";
    const turn = move(card, [{ transform: "none" }, { transform: "rotateY(90deg)" }], 160, { easing: "ease-in" }), show = () => ans.hidden = false;
    if (turn) turn.onfinish = () => { show(); move(card, [{ transform: "rotateY(-90deg)" }, { transform: "none" }], 280); }; else show();
    bubble("idle", "Bạn có nhớ đúng không?");
    $("#ctrl").innerHTML = `<div class="ctrl"><button data-k="bad">Quên <kbd>1</kbd></button><button class="go" data-k="good">Nhớ <kbd>2</kbd></button></div>`;
    cascade(study.querySelectorAll(".ctrl button"), RISE, 50, 280);
    return $("[data-k=good]", study).focus();
  }
  if (k === "bad" || k === "good") {
    record(o, k === "good");
    return next(k === "good");
  }
  if (k === "check") { const v = $("#ti").value.trim(); if (!v) return $("#ti").focus(); const n = x => x.toLowerCase().replace(/[^a-z]/g, ""); return settle(n(v) === n(o.w)); }
  if (k === "giveup") return settle(false);
}
study.addEventListener("click", e => {
  const b = e.target.closest("button"); if (!b) return;
  if (b.dataset.k) return act(b.dataset.k);
  if (b.dataset.o !== undefined && !session.lock) pick(+b.dataset.o);
});
function pick(i) {
  const it = session.q[0], b = document.querySelectorAll(".opts button"), good = it.op.indexOf(it.o);
  if (!b[i]) return;
  b[good].classList.add("ok"); b[good].insertAdjacentHTML("beforeend", TICK); move(b[good], [{ transform: "none" }, { transform: "scale(1.03)" }, { transform: "none" }], 350);
  if (i !== good) { b[i].classList.add("no"); b[i].insertAdjacentHTML("beforeend", CROSS); }
  settle(i === good);
}
study.addEventListener("submit", e => { e.preventDefault(); act("check"); });
addEventListener("keydown", e => {
  if (!session || e.ctrlKey || e.metaKey || e.altKey) return;
  if (e.key === "Escape") return close();
  if (e.key === "Tab") { const f = [...study.querySelectorAll("button:not(:disabled):not(.pet),input")].filter(x => !x.closest(".ghost")), i = f.indexOf(document.activeElement); if (e.shiftKey ? i <= 0 : i === f.length - 1) { e.preventDefault(); f.at(e.shiftKey ? -1 : 0).focus(); } return; }
  if (e.target.tagName === "INPUT") return;
  const s = session.state;
  if (/^[1-4]$/.test(e.key) && !session.lock) {
    const n = +e.key;
    if (s === "new" && n === 1) act("known"); else if (s === "grade" && n < 3) act(n === 1 ? "bad" : "good"); else if (s === "pick" || s === "pickEn") pick(n - 1);
  }
});

if (synth) synth.onvoiceschanged = () => { if (view === "tien-do" && !main.contains(document.activeElement)) render(); };

render(); enter(main);
}
