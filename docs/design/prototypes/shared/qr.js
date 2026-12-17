/* Lumo prototypes — a decorative QR-like pattern (not a real code): QR.html(seed). */
(function () {
  'use strict';
  function html(seed) {
    let a = seed >>> 0 || 1;
    const r = () => { a = (a * 1103515245 + 12345) & 0x7fffffff; return a / 0x7fffffff; };
    const cells = [];
    for (let y = 0; y < 21; y++) {
      for (let x = 0; x < 21; x++) {
        const inF = (fx, fy) => x >= fx && x < fx + 7 && y >= fy && y < fy + 7;
        let on;
        if (inF(0, 0) || inF(14, 0) || inF(0, 14)) {
          const dx = x - (x < 7 ? 0 : 14); const dy = y - (y < 7 ? 0 : 14);
          on = dx === 0 || dx === 6 || dy === 0 || dy === 6 || (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4);
        } else on = r() > 0.52;
        cells.push(`<i${on ? '' : ' class="o"'}></i>`);
      }
    }
    return `<div class="qr-code">${cells.join('')}</div>`;
  }
  window.QR = { html };
})();
