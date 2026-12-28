// Tạo giọng đọc cho mọi từ trong data.js bằng Kokoro-82M (Apache 2.0).
// Chuẩn bị: npm i --ignore-scripts kokoro-js kokoro-q8-shards; cần ffmpeg có libopus.
//   node tools/build-voice.mjs make <node_modules> <thư mục tạm> <phần> <số phần> [số từ]
//   node tools/build-voice.mjs pack <thư mục tạm> [partial]  -> android/app/src/main/assets/voice.{bin,idx}
import { createRequire } from "node:module";
import fs from "node:fs";
import path from "node:path";
import { spawnSync } from "node:child_process";

const root = path.join(import.meta.dirname, "..");
const window = {};
new Function("window", fs.readFileSync(path.join(root, "data.js"), "utf8"))(window);
const words = window.VOCAB.map(w => w[0]);
const [mode, ...args] = process.argv.slice(2);

if (mode === "pack") {
  const out = path.join(root, "android/app/src/main/assets"), parts = [], sizes = Buffer.alloc(words.length * 4);
  words.forEach((w, i) => { const f = path.join(args[0], `${i}.ogg`), b = args[1] === "partial" && !fs.existsSync(f) ? Buffer.alloc(0) : fs.readFileSync(f); parts.push(b); sizes.writeInt32BE(b.length, i * 4); });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(path.join(out, "voice.bin"), Buffer.concat(parts));
  fs.writeFileSync(path.join(out, "voice.idx"), sizes);
  process.exit();
}

const [modules, tmp, part, parts, limit = words.length] = args;
const require = createRequire(path.resolve(modules, "x.js"));
const ort = require("onnxruntime-node");
const { phonemize } = require("phonemizer");
// Bảng ký hiệu của Kokoro (config.json của mô hình)
const IDS = Object.fromEntries(";1:2,3.4!5?6 16A24I25O31Q33S35T36W39Y41ᵊ42a43b44c45d46e47f48h50i51j52k53l54m55n56o57p58q59r60s61t62u63v64w65x66y67z68ɑ69ɐ70ɒ71æ72β75ɔ76ɕ77ç78ɖ80ð81ʤ82ə83ɚ85ɛ86ɜ87ɟ90ɡ92ɥ99ɨ101ɪ102ʝ103ɯ110ɰ111ŋ112ɳ113ɲ114ɴ115ø116ɸ118θ119œ120ɹ123ɾ125ɻ126ʁ128ɽ129ʂ130ʃ131ʈ132ʧ133ʊ135ʋ136ʌ138ɣ139ɤ140χ142ʎ143ʒ147ʔ148ˈ156ˌ157ː158ʰ162ʲ164ᵻ177"
  .match(/\D\d+/gu).map(m => [m[0], +m.slice(1)]));
const RATE = 24000;

const model = Buffer.concat([0, 1, 2, 3, 4, 5].map(i => fs.readFileSync(path.join(modules, `kokoro-q8-shards/kokoro-q8.part${i}.bin`))));
const session = await ort.InferenceSession.create(model, { intraOpNumThreads: 1, interOpNumThreads: 1 });
const v = fs.readFileSync(path.join(modules, "kokoro-js/voices/af_heart.bin"));
const voice = new Float32Array(v.buffer.slice(v.byteOffset, v.byteOffset + v.length));

function trim(a) {
  const step = 240, level = [];
  for (let i = 0; i + step <= a.length; i += step) { let s = 0; for (let j = i; j < i + step; j++) s += a[j] * a[j]; level.push(Math.sqrt(s / step)); }
  const min = Math.max(...level) * 0.012;
  const from = level.findIndex(x => x > min), to = level.findLastIndex(x => x > min);
  return a.slice(Math.max(0, from - 4) * step, Math.min(a.length, (to + 9) * step));
}

for (let i = +part; i < +limit; i += +parts) {
  const file = path.join(tmp, `${i}.ogg`);
  if (fs.existsSync(file)) continue;
  const ipa = (await phonemize(words[i], "en-us")).join(" ").replace(/ʲ/g, "j").replace(/r/g, "ɹ").replace(/x/g, "k").replace(/ɬ/g, "l").trim();
  const ids = [...ipa + "."].map(c => IDS[c]).filter(Boolean);
  const style = voice.slice(256 * ids.length, 256 * (ids.length + 1));
  const { waveform } = await session.run({
    input_ids: new ort.Tensor("int64", BigInt64Array.from([0, ...ids, 0], BigInt), [1, ids.length + 2]),
    style: new ort.Tensor("float32", style, [1, 256]), speed: new ort.Tensor("float32", [0.9], [1]),
  });
  const pcm = trim(waveform.data);
  const peak = pcm.reduce((m, x) => Math.max(m, Math.abs(x)), 0);
  for (let j = 0; j < pcm.length; j++) pcm[j] *= 0.85 / peak;
  const r = spawnSync("ffmpeg", ["-v", "error", "-y", "-f", "f32le", "-ar", RATE, "-ac", "1", "-i", "-", "-map_metadata", "-1", "-c:a", "libopus", "-b:a", "20k", "-application", "voip", "-f", "ogg", file + ".tmp"], { input: Buffer.from(pcm.buffer, pcm.byteOffset, pcm.byteLength) });
  if (r.status) throw new Error(r.stderr.toString());
  fs.renameSync(file + ".tmp", file);
  if (+limit <= 100) console.log(words[i], ipa, (pcm.length / RATE).toFixed(2) + "s", fs.statSync(file).size);
}
