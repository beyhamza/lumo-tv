/*
 * Lumo prototypes — simulated video.
 *
 * The public test videos used at first are no longer served (403), and the
 * prototypes must work offline and show no real content. So the picture of a
 * channel is drawn in a canvas and handed to <video> as a live stream
 * (canvas.captureStream): the player code stays the code of a real player.
 *
 *   MEDIA.attach(video, { hue, label, sub, frozen, clock }) -> stops itself once
 *   the video element is detached or gets another source. frozen() true = paused
 *   picture; clock() returns the simulated time (s) that drives the motion.
 */
(function () {
  'use strict';

  function attach(video, o) {
    const W = 960; const H = 540;
    const c = document.createElement('canvas');
    c.width = W; c.height = H;
    const g = c.getContext('2d');
    const hue = o.hue || 200;
    const seed = (o.seed || hue) * 9301;
    const blobs = Array.from({ length: 5 }, (_, i) => ({
      x: ((seed * (i + 3)) % 997) / 997, y: ((seed * (i + 7)) % 991) / 991,
      r: 0.25 + (((seed * (i + 1)) % 89) / 89) * 0.35, h: hue + i * 28, sp: 0.15 + i * 0.05,
    }));
    const t0 = performance.now();
    function draw() {
      const t = o.clock ? o.clock() : (performance.now() - t0) / 1000;
      g.fillStyle = '#07060b';
      g.fillRect(0, 0, W, H);
      blobs.forEach((b, i) => {
        const x = (b.x + Math.sin(t * b.sp + i) * 0.18) * W;
        const y = (b.y + Math.cos(t * b.sp * 0.8 + i * 2) * 0.16) * H;
        const r = b.r * W;
        const grad = g.createRadialGradient(x, y, 0, x, y, r);
        grad.addColorStop(0, `hsla(${b.h % 360}, 70%, 52%, .55)`);
        grad.addColorStop(1, `hsla(${b.h % 360}, 70%, 30%, 0)`);
        g.fillStyle = grad;
        g.fillRect(0, 0, W, H);
      });
      // A horizon line and a slow travelling shape give the picture some motion.
      g.fillStyle = 'rgba(255,255,255,.06)';
      g.fillRect(0, H * 0.72, W, 2);
      const sx = ((t * 40) % (W + 200)) - 100;
      g.beginPath(); g.arc(sx, H * 0.72 - 40, 40, 0, Math.PI * 2); g.fillStyle = 'rgba(255,255,255,.12)'; g.fill();
      g.font = '600 64px Sora, sans-serif'; g.textAlign = 'center'; g.fillStyle = 'rgba(255,255,255,.85)';
      g.fillText(o.label || '', W / 2, H / 2);
      if (o.sub) { g.font = '400 26px Sora, sans-serif'; g.fillStyle = 'rgba(255,255,255,.55)'; g.fillText(o.sub, W / 2, H / 2 + 50); }
      g.font = '400 18px "Space Mono", monospace'; g.textAlign = 'right'; g.fillStyle = 'rgba(255,255,255,.35)';
      g.fillText('Image simulée', W - 24, H - 22);
    }
    draw();
    const stream = c.captureStream(30);
    video.srcObject = stream;
    const timer = setInterval(() => {
      if (!video.isConnected || video.srcObject !== stream) { clearInterval(timer); stream.getTracks().forEach((tr) => tr.stop()); return; }
      if (o.frozen && o.frozen()) return;
      draw();
    }, 1000 / 30);
    const p = video.play();
    if (p && p.catch) p.catch(() => { video.muted = true; video.play().catch(() => {}); });
    return stream;
  }

  function detach(video) {
    if (video.srcObject) { video.srcObject.getTracks().forEach((tr) => tr.stop()); video.srcObject = null; }
    video.removeAttribute('src');
  }

  window.MEDIA = { attach, detach };
})();
