"use strict";
{
// ---------- Dữ liệu ----------
const W = window.VOCAB.map((r, i) => ({ i, w: r[0], pos: r[1], ipa: r[2], vi: r[3], t: r[4], ex: r[5] || "", exvi: r[6] || "" }));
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
const blank = () => ({ w: {}, log: {}, meta: { target: 10000, days: 30, start: "", rate: 0.9, voice: "", auto: true, typing: true, upd: 0 } });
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
      voice: String(m.voice || ""), auto: m.auto !== false, typing: m.typing !== false, upd: +m.upd,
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
const ICON = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 9v6h4l5 4V5L8 9z"/><path d="M16.5 8.5a5 5 0 0 1 0 7M19 6a8.5 8.5 0 0 1 0 12"/></svg>';
const sayBtn = t => `<button class="say" data-say="${esc(t)}" aria-label="Nghe: ${esc(t)}">${ICON}</button>`;
const bar = p => `<div class="bar"><i style="width:${p > 0 ? Math.max(p, .7).toFixed(1) : 0}%"></i></div>`;
let toastT;
function toast(t) { $("#toast").textContent = t; clearTimeout(toastT); toastT = setTimeout(() => $("#toast").textContent = "", 3500); }

const synth = window.speechSynthesis;
const voices = () => (synth?.getVoices() || []).filter(v => /^en/i.test(v.lang));
function say(text, slow) {
  if (!synth) return toast("Trình duyệt này không đọc được thành tiếng. Hãy thử Chrome hoặc Safari.");
  synth.cancel();
  const u = new SpeechSynthesisUtterance(text), vs = voices();
  const v = vs.find(v => v.name === S.meta.voice) || vs.find(v => v.lang === "en-US" && /google|samantha|natural|aria|jenny/i.test(v.name)) || vs.find(v => /en.US/i.test(v.lang)) || vs[0];
  if (v) u.voice = v;
  u.lang = v?.lang || "en-US"; u.rate = slow ? .55 : S.meta.rate;
  synth.speak(u);
}
document.addEventListener("click", e => { const b = e.target.closest("[data-say]"); if (b) say(b.dataset.say); });

// ---------- Trang ----------
let view = "hom-nay", topic = null, query = "", shown = 60, filter = "all";
const main = $("#main");
const pages = {
  "hom-nay"() {
    const p = plan(), d = due().length, l = today(), date = new Date();
    const cover = done => { const k = Math.floor(done / 500); return k ? COVER[Math.min(k, 20) - 1] : 0; };
    const c = cover(p.done);
    main.innerHTML = `
    <div class="today">
      <section class="sheet day" aria-label="Nhiệm vụ hôm nay">
        <div class="top"><span>${date.toLocaleDateString("vi-VN", { weekday: "long" })}</span><span class="num">${date.toLocaleDateString("vi-VN")}</span></div>
        <div class="top"><span>${p.over ? "Đã qua hạn, học tiếp ngày" : "Ngày thứ"}</span><span>${p.over ? "" : `trên ${S.meta.days} ngày`}</span></div>
        <div class="big">${p.day + 1}</div>
        <p class="load">${p.need ? `Còn ${fmt(p.need)} từ mới hôm nay` : p.done >= S.meta.target ? "Đã học hết danh sách" : "Xong từ mới hôm nay"}</p>
        <p class="sub">Đã học ${fmt(p.n)} trên ${fmt(p.quota)} từ, ôn ${fmt(l.r)} lượt, nói ${fmt(l.s)} câu</p>
        ${fresh(p.list).length ? `<button class="go" data-act="learn">Học 20 từ tiếp theo</button>` : ""}
        <div class="row">
          <button data-act="review" ${d ? "" : "disabled"}>Ôn ${fmt(d)} từ</button>
          <a class="btn" href="#luyen-noi">Luyện nói</a>
        </div>
      </section>
      <div class="side">
        <section>
          <h1>Học từ hay gặp nhất trước, để nói được sớm nhất</h1>
          <p class="lead">3.000 mục đầu phủ khoảng ${Math.floor(COVER[5])}% số từ người ta nói trong phim. Phần còn lại giúp bạn nói chi tiết hơn${c ? `. Bạn đang ở mức khoảng ${Math.floor(c)}%` : ""}.</p>
        </section>
        <section>
          <h2>Mỗi tờ một ngày</h2>
          <div class="month" role="img" aria-label="Ngày ${p.day + 1} trong ${S.meta.days} ngày">${Array.from({ length: Math.min(S.meta.days, 60) }, (_, i) => `<span class="${i < p.day ? "off" : i === p.day ? "now" : ""}">${i + 1}</span>`).join("")}</div>
          <p class="cap">${S.meta.start ? "Hôm nào học ít, số từ còn thiếu được chia đều cho những ngày còn lại." : "Ngày 1 bắt đầu khi bạn học từ đầu tiên."}</p>
        </section>
        <section>
          <h2>${fmt(p.done)} trên ${fmt(S.meta.target)} từ</h2>
          ${STAGES.filter(s => s[1] < S.meta.target).map(([n, a, b]) => { const s = W.slice(a, b), k = countLearned(s); return `<div class="stage"><b>${n}</b>${bar(pct(k, s.length))}<span class="num">${fmt(k)}</span></div>`; }).join("")}
        </section>
      </div>
    </div>`;
  },
  "chu-de"() {
    if (topic) return topicPage();
    main.innerHTML = `<h1>${Object.keys(byTopic).length} chủ đề</h1>
      <p class="lead">Chọn chủ đề bạn cần nói tới. Trong mỗi chủ đề, từ thông dụng đứng trước.</p>
      <div class="tools"><input id="q" type="search" placeholder="Tìm từ tiếng Anh hoặc nghĩa tiếng Việt" aria-label="Tìm từ" value="${esc(query)}"></div>
      <div id="found"></div>`;
    list();
  },
  "luyen-noi"() { speakPage(); },
  "tien-do"() {
    const p = plan(), all = countLearned(W), firm = W.filter(o => S.w[o.w]?.[0] >= 4).length, m = S.meta;
    let streak = 0; for (let d = new Date(), i = 0; ; d.setDate(d.getDate() - 1), i++) { const l = S.log[dstr(d)]; if (l && l.n + l.r + l.s) streak++; else if (i) break; }
    const days = Array.from({ length: 14 }, (_, i) => { const d = new Date(); d.setDate(d.getDate() - i); return [d, S.log[dstr(d)] || { n: 0, r: 0 }]; });
    const top = Math.max(1, ...days.map(([, l]) => l.n));
    main.innerHTML = `<h1>Tiến độ</h1>
      <div class="figs">${[[all, "từ đã học"], [firm, "từ nhớ chắc"], [due().length, "từ cần ôn hôm nay"], [streak, "ngày học liên tiếp"]].map(([n, t]) => `<div><b>${fmt(n)}</b>${t}</div>`).join("")}</div>
      <div class="cols">
        <section><h2>Từ mới 14 ngày gần đây</h2><div class="hist">${days.map(([d, l]) => `<div><span class="num">${d.getDate()}/${d.getMonth() + 1}</span>${bar(pct(l.n, top))}<span class="num">${fmt(l.n)}</span></div>`).join("")}</div></section>
        <section><h2>Kế hoạch và giọng đọc</h2>
          <form id="set">
            <label>Mục tiêu<select id="target">${[1000, 3000, 5000, 10000].map(n => `<option value="${n}" ${n === m.target ? "selected" : ""}>${fmt(n)} từ</option>`).join("")}</select></label>
            <label>Số ngày<input id="days" type="number" min="7" max="365" value="${m.days}"></label>
            <label>Giọng đọc<select id="voice"><option value="">Tự chọn</option>${voices().map(v => `<option ${v.name === m.voice ? "selected" : ""} value="${esc(v.name)}">${esc(v.name)} (${esc(v.lang)})</option>`).join("")}</select></label>
            <label>Tốc độ đọc<select id="rate">${[[.7, "Chậm"], [.9, "Vừa"], [1, "Bình thường"], [1.15, "Nhanh"]].map(([v, t]) => `<option value="${v}" ${v === m.rate ? "selected" : ""}>${t}</option>`).join("")}</select></label>
            <label class="check"><input id="auto" type="checkbox" ${m.auto ? "checked" : ""}>Tự đọc từ khi mở thẻ</label>
            <label class="check"><input id="typing" type="checkbox" ${m.typing ? "checked" : ""}>Kiểm tra bằng cách gõ từ</label>
          </form>
          <h2 style="margin-top:32px">Sao lưu</h2>
          <p class="note">${synced === "ok" ? "Tiến độ đang được lưu vào tài khoản Claude của bạn và đồng bộ giữa các thiết bị." : synced === "err" ? "Chưa đồng bộ được. Tiến độ vẫn được giữ trên máy này và sẽ gửi lại sau." : lsBroken ? "Trình duyệt đang chặn lưu dữ liệu. Hãy sao chép mã tiến độ trước khi đóng trang." : "Tiến độ chỉ nằm trên trình duyệt này. Sao chép mã để chuyển sang máy khác."}</p>
          <div class="acts"><button data-act="export">Sao chép mã tiến độ</button><button class="quiet" data-act="reset">Xóa tiến độ</button></div>
          <label>Dán mã để khôi phục<textarea id="code" rows="3"></textarea></label>
          <div class="acts"><button data-act="import">Khôi phục</button></div>
        </section>
      </div>
      <p class="src">Nghĩa và phiên âm: <a href="https://en.wiktionary.org/">Wiktionary</a> qua bộ dữ liệu <a href="https://www.npmjs.com/package/@langle/en-vi">Langle</a> (CC BY-SA 4.0), một phần nghĩa do AI soạn. Câu song ngữ: <a href="https://tatoeba.org/">Tatoeba</a> (CC BY 2.0). Chủ đề và câu tiếng Anh: WordNet 3.1. Tần suất văn nói: SUBTLEX-US. Thấy nghĩa lạ, hãy tra thêm từ điển.</p>`;
  },
};
function render() {
  const h = location.hash.slice(1) || "hom-nay"; view = pages[h] ? h : "hom-nay";
  document.querySelectorAll("nav a").forEach(a => a.getAttribute("href") === "#" + view ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current"));
  pages[view]();
}
addEventListener("hashchange", () => { stopListen(); topic = null; query = ""; render(); scrollTo(0, 0); });

const status = o => { const s = S.w[o.w]; return !s ? '<span class="mark">Chưa học</span>' : s[0] < 1 ? '<span class="mark">Đang học</span>' : s[0] >= 4 ? '<span class="mark done">Nhớ chắc</span>' : '<span class="mark done">Đã học</span>'; };
const rows = a => `<ul class="sheet words">${a.map(o => `<li>${sayBtn(o.w)}<div><b>${esc(o.w)}</b><small><span class="ipa">${esc(o.ipa)}</span> ${POS[o.pos] || ""}</small></div><span>${esc(o.vi)}</span>${status(o)}</li>`).join("")}</ul>`;
const strip = s => s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/đ/g, "d");
function list() {
  const box = $("#found"), q = query.trim().toLowerCase();
  if (q) {
    const plain = strip(q), acc = plain !== q;
    const hit = W.map(o => { const v = o.vi.toLowerCase(), t = acc ? v : strip(v), k = acc ? q : plain; return [o.w === q ? 0 : o.w.startsWith(q) ? 1 : (" " + t.replace(/[,;()]/g, " ") + " ").includes(" " + k + " ") ? 2 : o.w.includes(q) ? 3 : 9, o]; }).filter(x => x[0] < 9).sort((a, b) => a[0] - b[0] || a[1].i - b[1].i).slice(0, 60).map(x => x[1]);
    box.innerHTML = hit.length ? rows(hit) : `<p>Không có “${esc(query)}” trong danh sách. Thử dạng gốc của từ, ví dụ “go” thay cho “went”.</p>`;
    return;
  }
  box.innerHTML = GROUPS.map(([g, ts]) => `<section class="group"><h2>${g}</h2><div class="topics">${Object.entries(ts).filter(([k]) => byTopic[k]).map(([k, n]) => { const a = byTopic[k], c = countLearned(a); return `<button data-topic="${k}"><b>${n}</b><span class="num">${fmt(c)} / ${fmt(a.length)}</span>${bar(pct(c, a.length))}</button>`; }).join("")}</div></section>`).join("");
}
function topicPage() {
  const a = byTopic[topic], c = countLearned(a), d = due(a).length, f = fresh(a).length;
  const L = filter === "new" ? a.filter(o => !learned(o)) : filter === "done" ? a.filter(learned) : a;
  main.innerHTML = `<button class="back" data-act="topics">Tất cả chủ đề</button><h1>${TNAME[topic]}</h1>
    <p class="lead">Đã học ${fmt(c)} trên ${fmt(a.length)} từ.</p>
    <div class="acts">${f ? `<button class="go" data-act="learn-topic">Học ${Math.min(20, f)} từ tiếp theo</button>` : ""}<button data-act="review-topic" ${d ? "" : "disabled"}>Ôn ${fmt(d)} từ</button>
      <select id="filter" aria-label="Lọc từ" style="width:auto">${[["all", "Tất cả từ"], ["new", "Chưa học xong"], ["done", "Đã học"]].map(([v, t]) => `<option value="${v}" ${v === filter ? "selected" : ""}>${t}</option>`).join("")}</select></div>
    ${L.length ? rows(L.slice(0, shown)) : "<p>Chưa có từ nào ở mục này.</p>"}
    ${L.length > shown ? `<button data-act="more">Xem thêm ${Math.min(60, L.length - shown)} từ</button>` : ""}`;
}

main.addEventListener("input", e => {
  if (e.target.id === "q") { query = e.target.value; list(); }
});
main.addEventListener("change", e => {
  const id = e.target.id, m = S.meta;
  if (id === "filter") { filter = e.target.value; shown = 60; return topicPage(); }
  if (id === "hide") { hideEn = e.target.checked; return speakPage(); }
  if (!["target", "days", "voice", "rate", "auto", "typing"].includes(id)) return;
  if (id === "days") { m.days = Math.min(365, Math.max(7, Math.round(+e.target.value) || 30)); e.target.value = m.days; }
  else m[id] = e.target.type === "checkbox" ? e.target.checked : id === "voice" ? e.target.value : +e.target.value;
  m.upd = now(); save("meta"); toast("Đã lưu");
  if (id === "voice" || id === "rate") say("Nice to meet you.");
});
let armed = 0;
main.addEventListener("click", async e => {
  const t = e.target.closest("[data-topic]"); if (t) { topic = t.dataset.topic; shown = 60; filter = "all"; topicPage(); return scrollTo(0, 0); }
  const b = e.target.closest("[data-act]"); if (!b) return;
  const act = {
    learn: () => startLearn(plan().list), review: () => startReview(W),
    "learn-topic": () => startLearn(byTopic[topic]), "review-topic": () => startReview(byTopic[topic]),
    topics: () => { topic = null; render(); }, more: () => { shown += 60; topicPage(); },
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
      armed = 0; const ids = new Set(Object.keys(S.w).map(shard)); S = blank(); S.meta.upd = now(); save("meta", ...ids); render(); toast("Đã xóa tiến độ");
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
  open({ q, spare: f.slice(20), total: q.length, done: 0, learned: 0, known: 0, wrong: new Set(), again: () => startLearn(pool), pool });
}
function startReview(pool) {
  const a = due(pool).slice(0, 40);
  if (!a.length) return toast("Không có từ nào cần ôn lúc này");
  open({ q: a.map(o => ({ o, k: "flip" })), total: a.length, done: 0, learned: 0, known: 0, wrong: new Set(), again: () => startReview(pool), pool, review: true });
}
function open(s) { if (!session) opener = document.activeElement; session = s; study.hidden = false; document.body.style.overflow = "hidden"; step(); }
function close() { session = null; synth?.cancel(); study.hidden = true; study.innerHTML = ""; document.body.style.overflow = ""; render(); (opener?.isConnected ? opener : main).focus(); }
function next(ok) {
  const it = session.q.shift();
  if (ok) session.done++; else { session.wrong.add(it.o.w); session.q.splice(Math.min(3, session.q.length), 0, it); }
  const old = $(".card", study), copy = old?.cloneNode(true);
  step();
  const st = $(".stack", study);
  if (copy && st && !matchMedia("(prefers-reduced-motion: reduce)").matches) { copy.classList.add("tear"); copy.setAttribute("aria-hidden", "true"); copy.inert = true; copy.addEventListener("animationend", () => copy.remove()); st.append(copy); }
}
const example = o => o.ex ? `<div class="ex"><div><p lang="en">${esc(o.ex)}</p>${o.exvi ? `<p>${esc(o.exvi)}</p>` : ""}</div>${sayBtn(o.ex)}</div>` : "";
const head = (o, t) => `<div class="kind"><span>${t}</span><span>${TNAME[o.t]}</span></div>`;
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
    card = head(o, "Từ mới") + wordHtml(o) + `<p class="mean">${esc(o.vi)}</p>` + example(o);
    ctrl = `<div class="ctrl"><button data-k="known">Biết rồi <kbd>1</kbd></button><button class="go" data-k="study">Học từ này <kbd>Enter</kbd></button></div>`;
  } else if (kind === "flip") {
    card = head(o, "Ôn lại") + wordHtml(o) + `<div class="ans" hidden><p class="mean">${esc(o.vi)}</p>${example(o)}</div>`;
    ctrl = `<div class="ctrl one"><button class="go" data-k="reveal">Xem nghĩa <kbd>Enter</kbd></button></div>`;
  } else if (kind === "type") {
    const mask = o.w.split(" ").map(p => p[0] + p.slice(1).replace(/[a-z]/gi, " _")).join("   ");
    card = head(o, "Gõ từ tiếng Anh") + `<div class="word mid">${esc(o.vi)}</div><p class="line">${POS[o.pos] || ""}, gợi ý: ${esc(mask)}</p><form id="tf"><input id="ti" lang="en" autocomplete="off" autocapitalize="off" autocorrect="off" spellcheck="false" aria-label="Từ tiếng Anh"></form><div class="ans" hidden></div>`;
    ctrl = `<div class="ctrl"><button data-k="giveup">Không nhớ</button><button class="go" data-k="check">Kiểm tra <kbd>Enter</kbd></button></div>`;
  } else {
    const en = kind === "pickEn", op = distract(o, x => en ? x.w : x.vi); it.op = op;
    card = head(o, en ? "Chọn từ tiếng Anh" : "Chọn nghĩa đúng") + (en ? `<div class="word mid">${esc(o.vi)}</div>` : wordHtml(o)) + `<div class="ans" hidden></div>`;
    ctrl = `<div class="opts">${op.map((x, i) => `<button data-o="${i}"><kbd>${i + 1}</kbd>${esc(en ? x.w : x.vi)}</button>`).join("")}</div>`;
  }
  s.state = kind; s.lock = false;
  study.innerHTML = `<div class="bartop"><button class="quiet" data-k="exit">Thoát</button>${bar(pct(s.done, s.total))}<span class="num">${s.done}/${s.total}</span></div>
    <div class="desk"><div class="stack"><section class="sheet card">${card}</section></div><div id="ctrl">${ctrl}</div></div>`;
  study.scrollTop = 0;
  if (kind === "type") $("#ti").focus({ preventScroll: true }); else ($(".go", study) || $(".opts button", study)).focus({ preventScroll: true });
  if (S.meta.auto && kind !== "type" && kind !== "pickEn") say(o.w);
}
function settle(ok) { // chấm xong một câu gõ hoặc chọn từ
  const s = session, it = s.q[0], o = it.o;
  s.lock = true; s.ok = ok; say(o.w);
  const a = $(".ans", study); a.hidden = false;
  a.innerHTML = `<p class="fb ${ok ? "ok" : "no"}">${ok ? "Đúng rồi" : `Đáp án: ${esc(o.w)}, ${esc(o.vi)}`}</p>`;
  if (it.k === "pick") { if (!S.w[o.w]) setWord(o, 0); }
  else if (ok) { setWord(o, 1); s.learned++; }
  else setWord(o, 0);
  if (ok) s.auto = setTimeout(() => { if (session === s && s.lock && s.q[0] === it) next(true); }, 750);
  else { $("#ctrl").insertAdjacentHTML("beforeend", `<div class="ctrl one" style="margin-top:10px"><button class="go" data-k="next">Tiếp tục <kbd>Enter</kbd></button></div>`); $("[data-k=next]", study).focus(); }
}
function finish() {
  const s = session, p = plan(), wrong = [...s.wrong].map(w => byWord.get(w));
  s.state = "end";
  const more = s.review ? due(s.pool).length : fresh(s.pool).length;
  study.innerHTML = `<div class="bartop"><button class="quiet" data-k="exit">Về trang chính</button>${bar(100)}<span></span></div>
    <div class="desk"><section class="sheet card"><div class="word mid">${s.review ? `Đã ôn ${fmt(s.total)} từ` : `Thêm ${fmt(s.learned + s.known)} từ`}</div>
    <p>${s.review ? (due(s.pool).length ? `Còn ${fmt(due(s.pool).length)} từ cần ôn.` : "Hết từ cần ôn hôm nay.") : `Trong đó ${fmt(s.known)} từ bạn đã biết. ${p.need ? `Còn ${fmt(p.need)} từ nữa là đủ hôm nay.` : "Bạn đã đủ số từ của hôm nay."}`}</p>
    ${wrong.length ? `<h2>Từ hay sai</h2><div>${wrong.map(o => `<div class="line">${sayBtn(o.w)}<span><b>${esc(o.w)}</b> ${esc(o.vi)}</span></div>`).join("")}</div>` : ""}</section>
    <div class="ctrl ${more ? "" : "one"}"><button data-k="speak">Luyện nói</button>${more ? `<button class="go" data-k="again">${s.review ? "Ôn tiếp" : "Học tiếp"} <kbd>Enter</kbd></button>` : ""}</div></div>`;
  ($(".go", study) || $("[data-k=speak]", study)).focus();
}
function act(k) {
  const s = session; if (!s) return;
  const it = s.q[0], o = it?.o;
  if (k === "exit") return close();
  if (k === "again") return s.again();
  if (k === "speak") { location.hash = "luyen-noi"; return close(); }
  if (k === "next" && s.lock) return next(false);
  if (s.lock) return;
  if (k === "study") return next(true);
  if (k === "known") {
    setWord(o, KNOWN); s.known++;
    const sub = s.known <= 60 && s.spare.shift();
    if (sub) { s.q.forEach(x => { if (x.o === o) x.o = sub; }); s.q.unshift({ o, k: "new" }); s.done--; }
    else { const n = s.q.length; s.q = [it, ...s.q.filter(x => x.o !== o)]; s.total -= n - s.q.length; }
    return next(true);
  }
  if (k === "reveal") {
    $(".ans", study).hidden = false; s.state = "grade";
    $("#ctrl").innerHTML = `<div class="ctrl"><button data-k="bad">Quên <kbd>1</kbd></button><button class="go" data-k="good">Nhớ <kbd>2</kbd></button></div>`;
    return $("[data-k=good]", study).focus();
  }
  if (k === "bad" || k === "good") {
    const box = S.w[o.w]?.[0] ?? 0, failed = s.wrong.has(o.w);
    if (k === "good") { today().r++; setWord(o, failed ? 1 : Math.min(7, Math.max(1, box + 1))); } else { // vẫn tính là đã học, chỉ ôn lại từ đầu
      S.w[o.w] = [Math.min(box, 1), dnum(), now()]; save(shard(o.w)); }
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
  b[good].classList.add("ok"); if (i !== good) b[i].classList.add("no");
  settle(i === good);
}
study.addEventListener("submit", e => { e.preventDefault(); act("check"); });
addEventListener("keydown", e => {
  if (!session || e.ctrlKey || e.metaKey || e.altKey) return;
  if (e.key === "Escape") return close();
  if (e.key === "Tab") { const f = [...study.querySelectorAll("button:not(:disabled),input")], i = f.indexOf(document.activeElement); if (e.shiftKey ? i <= 0 : i === f.length - 1) { e.preventDefault(); f.at(e.shiftKey ? -1 : 0).focus(); } return; }
  if (e.target.tagName === "INPUT") return;
  const s = session.state;
  if (/^[1-4]$/.test(e.key) && !session.lock) {
    const n = +e.key;
    if (s === "new" && n === 1) act("known"); else if (s === "grade" && n < 3) act(n === 1 ? "bad" : "good"); else if (s === "pick" || s === "pickEn") pick(n - 1);
  }
});

// ---------- Luyện nói ----------
const Rec = window.SpeechRecognition || window.webkitSpeechRecognition;
let sents = null, si = 0, hideEn = false, rec = null, noMic = !Rec, heard = null, peek = false;
function buildSents() {
  const seen = new Set(), a = [];
  const add = o => { if (o.exvi && !seen.has(o.ex)) { seen.add(o.ex); a.push(o); } };
  const mine = W.filter(o => S.w[o.w]).sort((a, b) => S.w[b.w][2] - S.w[a.w][2]);
  shuffle(mine.slice(0, 200)).forEach(add); mine.forEach(add);
  W.forEach(add); return a;
}
const toks = s => s.toLowerCase().replace(/’/g, "'").match(/[a-z0-9]+(?:'[a-z]+)*/g) || [];
function grade(ex, said) { // dãy con chung dài nhất: đúng từ, đúng thứ tự
  const a = toks(ex), b = toks(said), L = Array.from({ length: a.length + 1 }, () => new Array(b.length + 1).fill(0));
  for (let i = a.length - 1; i >= 0; i--) for (let j = b.length - 1; j >= 0; j--) L[i][j] = a[i] === b[j] ? L[i + 1][j + 1] + 1 : Math.max(L[i + 1][j], L[i][j + 1]);
  const hit = []; for (let i = 0, j = 0; i < a.length;) { if (j < b.length && a[i] === b[j]) hit[i++] = true, j++; else if (j < b.length && L[i][j + 1] > L[i + 1][j]) j++; else hit[i++] = false; }
  return { hit, score: a.length ? Math.round(hit.filter(Boolean).length / a.length * 100) : 0 };
}
function speakPage() {
  sents ||= buildSents();
  const o = sents[si % sents.length], show = !hideEn || heard !== null || peek;
  let en = esc(o.ex), note = "";
  if (typeof heard === "string") {
    const g = grade(o.ex, heard); let k = 0;
    en = `<span class="said">${o.ex.split(/(\s+)/).map(p => { const n = toks(p).length; if (!n) return esc(p); const ok = g.hit.slice(k, k + n).every(Boolean); k += n; return `<span class="${ok ? "hit" : "miss"}">${esc(p)}</span>`; }).join("")}</span>`;
    note = `<p><b>Khớp ${g.score}%.</b> Máy nghe được: <span lang="en">${esc(heard)}</span></p>`;
  }
  main.innerHTML = `<div class="speak"><h1>Luyện nói theo câu</h1>
    <p class="lead">Nghe mẫu, nói lại cho giống, rồi thử tự nói khi chỉ nhìn tiếng Việt. Câu lấy từ những từ bạn vừa học.</p>
    <label class="check" style="margin:14px 0"><input id="hide" type="checkbox" ${hideEn ? "checked" : ""}>Giấu câu tiếng Anh, tự dịch và nói</label>
    <section class="sheet card"><div class="kind"><span>Từ trong câu: ${esc(o.w)}</span><span class="num">Hôm nay ${fmt(today().s)} câu</span></div>
      <div class="word mid" lang="en">${show ? en : esc(o.exvi)}</div>${show ? `<p>${esc(o.exvi)}</p>` : ""}${note}</section>
    <div class="acts" style="margin-top:28px">
      ${noMic ? `<button class="go" data-sp="self">Tôi đã nói xong câu này</button>` : `<button class="go" data-sp="mic">${rec ? "Dừng nghe" : heard ? "Nói lại" : "Bấm rồi nói"}</button>`}
      ${show ? `<button data-sp="play">Nghe mẫu</button><button data-sp="slow">Nghe chậm</button>` : `<button data-sp="peek">Xem đáp án</button>`}
      <button data-sp="next">Câu tiếp</button></div>
    ${noMic ? `<p class="note">Ở đây không dùng được micro để chấm điểm. Mở trang bằng Chrome hoặc Safari trên máy tính để được chấm phát âm.</p>` : `<p class="note">Lần đầu, trình duyệt sẽ hỏi quyền dùng micro. Điểm cho biết máy nghe ra bao nhiêu từ, không phải điểm phát âm chuẩn.</p>`}</div>`;
}
function stopListen() { const r = rec; rec = null; r?.abort(); }
main.addEventListener("click", e => {
  const b = e.target.closest("[data-sp]"); if (!b) return;
  const o = sents[si % sents.length], k = b.dataset.sp;
  if (k === "play") return say(o.ex);
  if (k === "slow") return say(o.ex, true);
  if (k === "peek") { peek = true; return speakPage(); }
  const go = () => { stopListen(); si++; heard = null; peek = false; speakPage(); if (S.meta.auto && !hideEn) say(sents[si % sents.length].ex); $("[data-sp]", main).focus(); };
  if (k === "next") return go();
  if (k === "self") { today().s++; save("meta"); S.meta.upd ||= now(); return go(); }
  if (k === "mic") {
    if (rec) { stopListen(); return speakPage(); }
    synth?.cancel();
    const r = rec = new Rec(); r.lang = "en-US"; r.interimResults = false; r.maxAlternatives = 3;
    r.onresult = ev => {
      if (rec !== r) return;
      heard = [...ev.results[0]].map(a => a.transcript).sort((a, b) => grade(o.ex, b).score - grade(o.ex, a).score)[0];
      today().s++; S.meta.upd ||= now(); save("meta");
    };
    r.onerror = ev => { if (rec !== r) return; if (/not-allowed|service|audio-capture/.test(ev.error)) { noMic = true; toast("Không dùng được micro. Bạn vẫn có thể nói theo mẫu."); } else if (ev.error === "no-speech") toast("Chưa nghe thấy gì. Bấm và nói lại."); else if (ev.error !== "aborted") toast("Chưa nhận được giọng nói. Thử lại nhé."); };
    r.onend = () => { if (rec === r) { rec = null; if (view === "luyen-noi") speakPage(); } };
    try { r.start(); } catch { rec = null; noMic = true; }
    speakPage();
  }
});
addEventListener("hashchange", () => { sents = null; si = 0; heard = null; peek = false; if (view === "luyen-noi") speakPage(); });
if (synth) synth.onvoiceschanged = () => { if (view === "tien-do" && !main.contains(document.activeElement)) render(); };

render();
}
