# Vạn từ 30 ngày

Web học 10.000 từ và cụm từ tiếng Anh, chia 49 chủ đề, xếp theo mức thông dụng trong văn nói.

Mở `index.html` bằng trình duyệt là dùng được, không cần cài đặt. Muốn đưa lên mạng: đăng cả thư mục lên GitHub Pages, Cloudflare Pages hoặc máy chủ tĩnh bất kỳ.

## Cách học

- **Hôm nay**: mỗi lượt 20 từ, gồm xem thẻ, chọn nghĩa, gõ lại từ. Từ đã biết thì bấm "Biết rồi" để bỏ qua.
- **Ôn**: ôn ngắt quãng sau 1, 2, 4, 8, 16, 30, 60 ngày.
- **Chủ đề**: học theo hạng mục, tìm kiếm Anh–Việt.
- **Tiến độ**: đổi mục tiêu, số ngày, giọng đọc; sao lưu bằng mã.

## Tệp

| Tệp | Nội dung |
|---|---|
| `index.html`, `style.css`, `app.js` | Trang web |
| `data.js` | Bộ từ, được tạo tự động |
| `android/` | App Android |
| `tools/build-data.mjs` | Tạo lại `data.js` |
| `tools/meanings.txt` | Nghĩa soạn tay (`từ\|loại\|nghĩa`), ưu tiên hơn nguồn |
| `tools/topics.txt`, `tools/blocked.txt` | Sửa chủ đề, loại bỏ từ |

Tạo lại dữ liệu:

```sh
npm i --prefix /tmp/src @langle/en-vi@2026.1224.2 @langle/en@2026.1224.2 wordnet-db subtlex-word-frequencies
node tools/build-data.mjs /tmp/src/node_modules
```

## App Android

Thư mục `android/` là app native (Kotlin, Jetpack Compose), chạy ngoại tuyến, chỉ xin quyền rung, có sẵn tiếng đọc của mọi từ (Android 8 trở lên). Tiếng đọc nằm ở `android/app/src/main/assets/voice.{bin,idx}`, tạo bằng `tools/build-voice.mjs` theo đúng thứ tự trong `data.js`: đổi `data.js` thì phải tạo lại. App dùng chung `data.js` và mã sao lưu tiến độ với trang web.

```sh
cd android
ANDROID_HOME=... VANTU_KEYSTORE=/đường/dẫn/vantu.jks VANTU_KEYPASS=... gradle testDebugUnitTest assembleRelease
```

Cần JDK 17+, Gradle 8.9+, Android SDK 34. Tăng `versionCode` mỗi lần phát hành và luôn dùng cùng một khóa ký; đừng đưa khóa lên repo.

## Nguồn dữ liệu

`data.js` là bản phái sinh, phát hành theo [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/):

- Nghĩa, phiên âm, loại từ, tần suất: `@langle/en-vi`, `@langle/en` (CC BY-SA 4.0), từ Wiktionary và các nguồn ghi trong gói đó; một phần nghĩa do AI soạn.
- Khoảng 1500 nghĩa trong `tools/meanings.txt` do AI soạn, chưa được người hiệu đính.
- Chủ đề: WordNet 3.1, Princeton University.
- Tần suất văn nói: SUBTLEX-US, qua gói `subtlex-word-frequencies`.
