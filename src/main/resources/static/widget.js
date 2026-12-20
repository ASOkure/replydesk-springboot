(() => { 'use strict';
  const s = document.currentScript, key = s && s.dataset.key; if (!key) return; const origin = new URL(s.src).origin;
  const b = document.createElement('button'), f = document.createElement('iframe'); let open = false;
  b.type = 'button'; b.textContent = 'Ask us'; b.setAttribute('aria-expanded', 'false');
  b.style.cssText = 'position:fixed;right:20px;bottom:20px;z-index:2147483000;min-height:48px;padding:0 22px;border:0;border-radius:24px;background:#1b1a15;color:#fff;font:600 16px system-ui;cursor:pointer';
  f.title = 'Ask us'; f.style.cssText = 'display:none;position:fixed;right:20px;bottom:80px;z-index:2147483000;width:min(380px,calc(100vw - 40px));height:min(560px,calc(100vh - 110px));border:1px solid #d9d2bd;border-radius:12px;background:#fff';
  b.onclick = () => { open = !open; if (open && !f.src) f.src = origin + '/chat/' + encodeURIComponent(key); f.style.display = open ? 'block' : 'none'; b.textContent = open ? 'Close' : 'Ask us'; b.setAttribute('aria-expanded', open); };
  document.body.append(f, b);
})();
