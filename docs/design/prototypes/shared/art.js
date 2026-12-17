/*
 * Lumo prototypes — generated artwork.
 *
 * Posters, backdrops and channel logos are drawn from an item's hue and shape, never
 * from an image: the prototypes must not carry a real poster or a real channel logo.
 */
(function () {
  'use strict';

  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

  // A few abstract scenes, drawn in a 100 x 150 box (posters) and stretched for backdrops.
  function scene(shape, h) {
    const a = `hsl(${h} 70% 62% / .55)`;
    const b = `hsl(${(h + 40) % 360} 60% 40% / .6)`;
    const c = `hsl(${(h + 200) % 360} 50% 70% / .35)`;
    switch (shape) {
      case 0: // sun over hills
        return `<circle cx="68" cy="52" r="20" fill="${a}"/>
          <path d="M0 110 Q25 80 50 100 T100 92 V150 H0Z" fill="${b}"/>
          <path d="M0 125 Q35 100 70 120 T100 115 V150 H0Z" fill="hsl(${h} 40% 8% / .7)"/>`;
      case 1: // tall rectangles, a city
        return [10, 24, 38, 52, 66, 80].map((x, i) =>
          `<rect x="${x}" y="${70 + ((i * 17) % 40)}" width="11" height="90" fill="${i % 2 ? b : c}"/>`).join('') +
          `<circle cx="30" cy="35" r="8" fill="${a}"/>`;
      case 2: // orbit rings
        return `<circle cx="50" cy="70" r="34" fill="none" stroke="${a}" stroke-width="2"/>
          <circle cx="50" cy="70" r="22" fill="${b}"/>
          <ellipse cx="50" cy="70" rx="48" ry="12" fill="none" stroke="${c}" stroke-width="1.5"/>`;
      default: // waves
        return [0, 1, 2, 3].map((i) =>
          `<path d="M0 ${80 + i * 14} Q25 ${70 + i * 14} 50 ${80 + i * 14} T100 ${80 + i * 14} V150 H0Z" fill="hsl(${(h + i * 12) % 360} 55% ${45 - i * 9}% / .45)"/>`).join('') +
          `<circle cx="74" cy="38" r="9" fill="${c}"/>`;
    }
  }

  function bg(h) {
    return `linear-gradient(165deg, hsl(${h} 45% 30%) 0%, hsl(${(h + 30) % 360} 50% 14%) 60%, hsl(${(h + 60) % 360} 40% 7%) 100%)`;
  }

  /** Portrait poster (2:3) with the title set in the artwork. */
  function poster(item, opts) {
    const o = opts || {};
    return `<div class="art art-poster" style="background:${bg(item.hue)}">
      <svg viewBox="0 0 100 150" preserveAspectRatio="xMidYMid slice" aria-hidden="true">${scene(item.shape, item.hue)}</svg>
      ${o.noTitle ? '' : `<div class="art-title">${esc(item.title)}</div>`}
      ${item.kind === 'series' && !o.noBadge ? '<div class="art-badge">Série</div>' : ''}
    </div>`;
  }

  /** Landscape still (16:9), used by Continue cards and backdrops. */
  function still(item, opts) {
    const o = opts || {};
    return `<div class="art art-still" style="background:${bg(item.hue)}">
      <svg viewBox="0 0 100 150" preserveAspectRatio="xMidYMid slice" aria-hidden="true">${scene(item.shape, item.hue)}</svg>
      ${o.title ? `<div class="art-title art-title-still">${esc(item.title)}</div>` : ''}
    </div>`;
  }

  /** Full-bleed backdrop for the preview zone and the detail pages. */
  function backdrop(item) {
    return `<div class="art art-backdrop" style="background:${bg(item.hue)}">
      <svg viewBox="0 0 100 150" preserveAspectRatio="xMidYMid slice" aria-hidden="true">${scene(item.shape, item.hue)}</svg>
    </div>`;
  }

  /** Channel logo: a monogram on a coloured tile — never a real logo. */
  function logo(channel) {
    const words = channel.name.replace(/[^\p{L}\p{N} +]/gu, '').split(' ').filter(Boolean);
    const mono = (words[0].slice(0, 2) + (words[1] ? words[1][0] : '')).toUpperCase();
    return `<div class="art art-logo" style="background:linear-gradient(140deg,hsl(${channel.hue} 55% 42%),hsl(${(channel.hue + 50) % 360} 55% 24%))">
      <span>${esc(mono)}</span></div>`;
  }

  window.ART = { poster, still, backdrop, logo, esc };
})();
