/*
 * Lumo prototypes — the phone: a small page stack driven by taps.
 *
 *   const P = PHONE.mount(document.querySelector('.stage.phone'));
 *   P.go(html, { title, back: true, onShow(page) })  push a page
 *   P.replace(html, opts)                            replace the current page
 *   P.back()                                         pop (the ‹ button does it);
 *                                                    opts.rebuild() redraws the page shown again
 *   P.toast(text) · P.sheet(html) · P.closeSheet()
 * Buttons with data-tap="name" call handlers registered with P.on(name, fn(el, page)).
 */
(function () {
  'use strict';

  function mount(stage) {
    stage.innerHTML = `<div class="ph-island"></div>
      <div class="ph-status"><span class="clk"></span><span class="ic">▂▄▆ ◔ ▮</span></div>
      <div class="ph-view"></div><div class="ph-toast" role="status"></div><div class="ph-home"></div>`;
    const view = stage.querySelector('.ph-view');
    const stack = [];
    const handlers = {};
    const clk = () => { stage.querySelector('.clk').textContent = new Date().toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' }); };
    clk(); setInterval(clk, 15000);

    function build(html, o) {
      const page = document.createElement('div');
      page.className = 'ph-page';
      page.innerHTML = `${o.title != null || o.back ? `<div class="ph-bar">${o.back ? '<button class="ph-icon" data-tap="__back" aria-label="Retour">‹</button>' : '<span style="width:44px"></span>'}<div class="t">${o.title || ''}</div></div>` : ''}${html}`;
      return page;
    }
    function show(page, o, anim) {
      view.querySelectorAll('.ph-page').forEach((p) => p.remove());
      page.classList.add(anim);
      view.appendChild(page);
      if (o.onShow) o.onShow(page);
    }
    const api = {
      stage,
      go(html, o = {}) { const page = build(html, o); stack.push({ html, o }); show(page, o, 'enter'); return page; },
      replace(html, o = {}) { stack.pop(); return api.go(html, o); },
      reset(html, o = {}) { stack.length = 0; return api.go(html, o); },
      back() {
        if (stack.length < 2) return;
        stack.pop();
        const prev = stack[stack.length - 1];
        const page = build(prev.o.rebuild ? prev.o.rebuild() : prev.html, prev.o);
        show(page, prev.o, 'enter-back');
      },
      get page() { return view.querySelector('.ph-page'); },
      on(name, fn) { handlers[name] = fn; },
      toast(text) {
        const t = stage.querySelector('.ph-toast');
        t.textContent = text; t.classList.add('is-in');
        clearTimeout(api._tt); api._tt = setTimeout(() => t.classList.remove('is-in'), 2600);
      },
      sheet(html) {
        api.closeSheet();
        view.insertAdjacentHTML('beforeend', `<div class="scrim-p" data-tap="__sheet"></div><div class="sheet-p">${html}</div>`);
      },
      closeSheet() { view.querySelectorAll('.scrim-p, .sheet-p').forEach((e) => e.remove()); },
    };
    stage.addEventListener('click', (e) => {
      const el = e.target.closest('[data-tap]');
      if (!el || el.disabled) return;
      const name = el.dataset.tap;
      if (name === '__back') { api.back(); return; }
      if (name === '__sheet') { api.closeSheet(); return; }
      if (handlers[name]) handlers[name](el, api.page, e);
    });
    return api;
  }

  window.PHONE = { mount };
})();
