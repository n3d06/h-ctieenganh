"use strict";
// Nghé, linh vật của Vạn từ. Hình vẽ riêng, khung 120x120. Bản Android ở Mascot.kt dùng cùng các đường nét: sửa một nơi thì sửa cả hai.
window.nghe = (mood = "idle", size = 96) => `<svg class="nghe ${mood}" style="width:${size}px;height:${size}px" viewBox="0 0 120 120" aria-hidden="true"><g class="all">
  <ellipse cx="48" cy="113" rx="10" ry="6" fill="#1b3a78"/><ellipse cx="72" cy="113" rx="10" ry="6" fill="#1b3a78"/>
  <path fill="#3f7ce0" d="M60 70C78 70 86 82 86 95C86 107 76 112 60 112C44 112 34 107 34 95C34 82 42 70 60 70Z"/>
  <ellipse cx="60" cy="98" rx="15" ry="12" fill="#dbe7fc"/>
  <g class="head">
    <g class="earL"><path fill="#2f66c4" d="M32 38C22 30 10 32 6 40C12 50 24 52 33 48Z"/><path fill="#f4a6b0" d="M28 40C21 36 15 37 12 40C16 45 23 46 29 45Z"/></g>
    <g class="earR"><path fill="#2f66c4" d="M88 38C98 30 110 32 114 40C108 50 96 52 87 48Z"/><path fill="#f4a6b0" d="M92 40C99 36 105 37 108 40C104 45 97 46 91 45Z"/></g>
    <path fill="#f3dba6" d="M46 20C34 20 26 14 25 3C15 14 20 32 38 32Z"/><path fill="#f3dba6" d="M74 20C86 20 94 14 95 3C105 14 100 32 82 32Z"/>
    <path fill="#3f7ce0" d="M60 16C84 16 95 30 95 47C95 67 81 78 60 78C39 78 25 67 25 47C25 30 36 16 60 16Z"/>
    <path fill="#1b3a78" d="M47 18C49 10 55 12 57 5C61 10 63 8 66 6C66 12 72 12 73 18C66 24 54 24 47 18Z"/>
    <circle cx="33" cy="57" r="5" fill="#f4a6b0"/><circle cx="87" cy="57" r="5" fill="#f4a6b0"/>
    <ellipse cx="60" cy="63" rx="23" ry="13" fill="#dbe7fc"/>
    <ellipse cx="53" cy="58" rx="2.5" ry="3" fill="#1b3a78"/><ellipse cx="67" cy="58" rx="2.5" ry="3" fill="#1b3a78"/>
    <g class="open"><ellipse cx="45" cy="41" rx="9" ry="10" fill="#fff"/><ellipse cx="75" cy="41" rx="9" ry="10" fill="#fff"/>
      <g class="look"><circle cx="46" cy="42" r="6" fill="#14264d"/><circle cx="74" cy="42" r="6" fill="#14264d"/><circle cx="48" cy="39.5" r="2" fill="#fff"/><circle cx="76" cy="39.5" r="2" fill="#fff"/></g></g>
    <path class="ink shut" d="M37 43Q45 33 53 43M67 43Q75 33 83 43"/>
    <path class="ink brow" d="M36 31L50 27M84 31L70 27"/>
    <path class="ink smile" d="M53 67Q60 73 67 67"/><path class="ink frown" d="M53 71Q60 65 67 71"/>
    <g class="laugh"><path fill="#14264d" d="M50 65Q60 68 70 65Q69 76 60 76Q51 76 50 65Z"/><path fill="#ef7f8d" d="M54 73Q60 69 66 73Q63 76 60 76Q57 76 54 73Z"/></g>
    <path class="tear" fill="#8ac4ff" d="M86 47C91 54 91 58 86 58C81 58 81 54 86 47Z"/>
  </g>
  <path fill="#f2b632" d="M40 75C52 82 68 82 80 75C83 79 82 83 79 85C67 91 53 91 41 85C38 83 37 79 40 75ZM68 86L79 84L80 98L70 97Z"/>
  <g class="armL"><path d="M39 90L29 103" stroke="#2f66c4" stroke-width="11"/><path d="M29 103L28 104" stroke="#1b3a78" stroke-width="11"/></g>
  <g class="armR"><path d="M81 90L91 103" stroke="#2f66c4" stroke-width="11"/><path d="M91 103L92 104" stroke="#1b3a78" stroke-width="11"/></g>
</g></svg>`;
