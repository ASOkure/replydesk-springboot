'use strict';
const main = document.getElementById('main'), tabs = document.getElementById('tabs'); let me, view;
// el() only ever sets text, so nothing a customer types can run as code here
function el(tag, props = {}, ...kids) {
  const n = document.createElement(tag);
  for (const [k, v] of Object.entries(props)) k.startsWith('on') ? n.addEventListener(k.slice(2), v) : k in n ? n[k] = v : n.setAttribute(k, v);
  n.append(...kids.flat().filter(x => x != null && x !== false)); return n;
}
async function api(path, body, method) {
  const r = await fetch('/api' + path, { method: method || (body ? 'POST' : 'GET'), headers: body || method ? { 'content-type': 'application/json' } : {}, body: body || method ? JSON.stringify(body || {}) : undefined });
  const j = await r.json().catch(() => ({})); if (!r.ok) throw Object.assign(new Error(j.error || 'Something went wrong'), { status: r.status }); return j;
}
const act = (label, fn, cls = '') => { const b = el('button', { type: 'button', className: cls, onclick: async () => { b.disabled = true; err.textContent = ''; try { await fn(); } catch (e) { err.textContent = e.message; } b.disabled = false; } }, label);
  const err = el('span', { className: 'err', role: 'alert' }); return el('span', { className: 'row' }, b, err); };
const when = t => new Date(t).toLocaleString('en-GB', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
const field = (label, input) => el('label', {}, label, input);

function login(signup = false) {
  tabs.hidden = true; const err = el('p', { className: 'err', role: 'alert' });
  const biz = el('input', { id: 'biz', required: true, autocomplete: 'organization' }), email = el('input', { id: 'email', type: 'email', required: true, autocomplete: 'email' }),
    pw = el('input', { id: 'pw', type: 'password', required: true, minLength: signup ? 10 : 1, autocomplete: signup ? 'new-password' : 'current-password' });
  main.replaceChildren(el('div', { style: 'max-width:420px;margin:auto' }, el('h1', {}, signup ? 'Start your 14-day trial' : 'Log in'),
    el('form', { onsubmit: async e => { e.preventDefault(); try { await api(signup ? '/signup' : '/login', { business: biz.value, email: email.value, password: pw.value }); await start(); } catch (x) { err.textContent = x.message; } } },
      signup && field('Business name', biz), field('Email', email), field(signup ? 'Password (10 characters or more)' : 'Password', pw), err, el('button', { className: 'main' }, signup ? 'Start trial' : 'Log in')),
    el('p', { className: 'row', style: 'margin-top:16px' }, el('button', { type: 'button', onclick: () => login(!signup) }, signup ? 'I already have an account' : 'Start a free trial'),
      !signup && el('button', { type: 'button', onclick: forgot }, 'Forgot password?')),
    el('p', { className: 'mute', style: 'margin-top:24px' }, signup ? 'By starting a trial you agree to our ' : '', el('a', { href: '/terms.html' }, 'Terms'), ' and ', el('a', { href: '/privacy.html' }, 'Privacy notice'))));
}
function forgot() {
  tabs.hidden = true; const err = el('p', { className: 'err', role: 'alert' }), done = el('p', { role: 'status' }), email = el('input', { id: 'email', type: 'email', required: true, autocomplete: 'email' }), btn = el('button', { className: 'main' }, 'Email me a link');
  main.replaceChildren(el('div', { style: 'max-width:420px;margin:auto' }, el('h1', {}, 'Reset your password'),
    el('form', { onsubmit: async e => { e.preventDefault(); err.textContent = ''; btn.disabled = true;
      try { await api('/password/forgot', { email: email.value }); done.textContent = 'If that email has an account, we have sent it a link. The link works for 1 hour. Check your spam folder too.'; } catch (x) { err.textContent = x.message; btn.disabled = false; } } },
      field('Email', email), err, done, btn),
    el('p', { style: 'margin-top:16px' }, el('button', { type: 'button', onclick: () => login() }, 'Back to log in'))));
}
function reset(t) {
  tabs.hidden = true; history.replaceState(null, '', location.pathname); // keep the link out of the address bar and history
  const err = el('p', { className: 'err', role: 'alert' }), pw = el('input', { id: 'pw', type: 'password', required: true, minLength: 10, autocomplete: 'new-password' });
  main.replaceChildren(el('div', { style: 'max-width:420px;margin:auto' }, el('h1', {}, 'Choose a new password'),
    el('form', { onsubmit: async e => { e.preventDefault(); try { await api('/password/reset', { token: t, password: pw.value }); await start(); } catch (x) { err.textContent = x.message; } } },
      field('New password (10 characters or more)', pw), err, el('button', { className: 'main' }, 'Save and log in')),
    el('p', { style: 'margin-top:16px' }, el('button', { type: 'button', onclick: forgot }, 'Ask for a new link'))));
}
const STATUS = { new: 'Needs your OK', followup: 'Follow-up ready', waiting: 'Waiting for customer', closed: 'Closed' };
const views = {
  inbox: ['Inbox', async () => {
    const list = await api('/enquiries');
    return [el('h1', {}, 'Inbox'), !list.length && el('p', {}, 'No enquiries yet. Open your customer page to send a test one.'), list.map(e => {
      const t = el('textarea', { id: 'draft' + e.id, rows: 9, value: e.draft, 'aria-label': 'Reply to ' + e.name }), open = e.status === 'new' || e.status === 'followup';
      const send = manual => async () => { await api(`/enquiries/${e.id}/send`, { body: t.value, manual }); show('inbox'); };
      return el('section', { className: 'item' }, el('div', { className: 'row' }, el('h3', {}, e.name), el('span', { className: 'tag' + (open ? ' hot' : '') }, STATUS[e.status]), el('span', { className: 'mute' }, `${e.email}, ${when(e.created)}`)),
        el('p', { className: 'said pre' }, e.message), e.messages.map(m => el('p', { className: 'pre mute' }, `You (${m.via}, ${when(m.created)}):\n${m.body}`)),
        open && [t, el('p', { className: 'mute' }, e.draft_note || (e.draft ? '' : 'Draft is being written. Refresh in a moment, or write your own.')),
          el('div', { className: 'row' }, me.canEmail ? act('Approve and send', send(false), 'main') : [act('Copy reply', () => navigator.clipboard.writeText(t.value), 'main'), act('Mark as sent', send(true))])],
        e.status === 'waiting' && el('p', { className: 'mute' }, e.followup_at ? 'Follow-up draft on ' + when(e.followup_at) + ' unless you close this.' : 'No more follow-ups planned.'),
        el('div', { className: 'row', style: 'margin-top:8px' }, e.status !== 'closed' && act('Close: they replied or it is done', async () => { await api(`/enquiries/${e.id}/close`, {}); show('inbox'); }), confirmDelete(`/enquiries/${e.id}`, 'inbox')));
    })];
  }],
  documents: ['Documents', async () => {
    const list = await api('/documents'), id = el('input', { type: 'hidden' }), title = el('input', { id: 'title', required: true, maxLength: 150 }), body = el('textarea', { id: 'body', rows: 12 }), err = el('p', { className: 'err', role: 'alert' });
    const file = el('input', { id: 'file', type: 'file', accept: '.txt,.md,.pdf' });
    return [el('h1', {}, 'Documents'), el('p', {}, 'Answers come only from what you add here. Start a line with # to make a heading.'),
      list.map(d => el('div', { className: 'item row' }, el('strong', { style: 'margin-right:auto' }, d.title), act('Edit', async () => { const x = await api('/documents/' + d.id); id.value = x.id; title.value = x.title; body.value = x.body; body.scrollIntoView(); body.focus(); }), confirmDelete('/documents/' + d.id, 'documents'))),
      el('form', { className: 'item', onsubmit: async e => { e.preventDefault(); err.textContent = '';
        try { const f = file.files[0], send = { id: id.value || undefined, title: title.value, body: body.value };
          if (f && f.size > 5e6) throw new Error('Please keep files under 5 MB');
          if (f && /\.pdf$/i.test(f.name)) send.pdf = (await new Promise((ok, no) => { const r = new FileReader(); r.onload = () => ok(r.result); r.onerror = no; r.readAsDataURL(f); })).split(',')[1]; else if (f) send.body = await f.text();
          await api('/documents', send); show('documents'); } catch (x) { err.textContent = x.message; } } },
        el('h2', {}, 'Add or edit'), id, field('Title', title), field('Text', body), field('Or choose a file (txt, md or pdf)', file), err, el('button', { className: 'main' }, 'Save document'))];
  }],
  questions: ['Questions', async () => {
    const list = await api('/questions'), gaps = list.filter(q => !q.answered);
    return [el('h1', {}, 'Questions'), el('h2', {}, `${gaps.length} not answered`), el('p', {}, 'Add these to your documents and the next customer gets an answer.'), gaps.map(q => el('p', { className: 'item' }, q.question)),
      el('h2', { style: 'margin-top:28px' }, 'Answered'), list.filter(q => q.answered).map(q => el('section', { className: 'item' }, el('h3', {}, q.question), el('p', { className: 'pre' }, q.answer), q.sources.map(s => el('p', { className: 'mute' }, `From ${s.title}${s.heading ? ', ' + s.heading : ''}: “${s.quote}”`))))];
  }],
  settings: ['Settings', async () => {
    const f = { name: el('input', { id: 's1', value: me.name }), replyEmail: el('input', { id: 's2', type: 'email', value: me.replyEmail }), signature: el('textarea', { id: 's3', rows: 3, value: me.signature }), followupDays: el('input', { id: 's4', type: 'number', min: 1, max: 30, value: me.followupDays }), aiKey: el('input', { id: 's5', type: 'password', autocomplete: 'off' }) };
    const snippet = `<script src="${me.baseUrl}/widget.js" data-key="${me.key}" async></script>`;
    const save = extra => async () => { await api('/settings', { name: f.name.value, replyEmail: f.replyEmail.value, signature: f.signature.value, followupDays: Number(f.followupDays.value), aiKey: f.aiKey.value || undefined, ...extra }); me = await api('/me'); show('settings'); };
    return [el('h1', {}, 'Settings'), el('div', { className: 'item' }, el('h2', {}, 'Put it on your website'), el('p', {}, 'Paste this before the closing body tag:'), el('p', { className: 'said' }, el('code', {}, snippet)), el('div', { className: 'row' }, act('Copy code', () => navigator.clipboard.writeText(snippet)), el('a', { href: '/chat/' + me.key, target: '_blank' }, 'Open your customer page'))),
      el('div', { className: 'item' }, field('Business name', f.name), field('Email customers reply to', f.replyEmail), field('Sign-off on replies', f.signature), field('Days before a follow-up', f.followupDays), field(me.hasAiKey ? 'Replace your AI key (one is saved)' : 'Your own AI key (needed for AI on the one-off plan)', f.aiKey),
        el('p', { className: 'mute' }, me.aiOn ? 'AI writing is on.' : 'AI writing is off. Answers are copied straight from your documents.'), el('div', { className: 'row' }, act('Save', save({}), 'main'), me.hasAiKey && act('Remove AI key', save({ removeAiKey: true }))))];
  }],
  billing: ['Billing', async () => {
    const go = p => async () => { location.href = (await api('/billing/' + p.path, p.body || {})).url; }, names = { trial: 'Free trial', monthly: 'Monthly', oneoff: 'One-off', none: 'No plan' };
    return [el('h1', {}, 'Billing'), el('p', {}, `${names[me.plan]}${me.plan === 'trial' ? (me.active ? ', ends ' : ', ended ') + when(me.trialEnds) : ''}. ${me.used} of ${me.limit} questions used in the last 30 days.`), !me.active && el('p', { className: 'err' }, 'Automatic answers are paused. New enquiries are still being saved.'),
      ['trial', 'none'].includes(me.plan) && el('div', { className: 'two' }, el('div', { className: 'box' }, el('h2', {}, 'Monthly'), el('p', {}, 'AI, hosting, updates and support included. Cancel any time.'), act('Choose monthly', go({ path: 'checkout', body: { plan: 'monthly' } }), 'main')),
        el('div', { className: 'box' }, el('h2', {}, 'One-off'), el('p', {}, 'Pay once. Add your own AI key and pay the AI provider directly.'), act('Choose one-off', go({ path: 'checkout', body: { plan: 'oneoff' } })))),
      me.hasCustomer && act('Manage billing', go({ path: 'portal' }))];
  }]
};
function confirmDelete(path, back) { const box = el('span', { className: 'row' }), ask = el('button', { type: 'button', onclick: () => box.replaceChildren(act('Yes, delete for good', async () => { await api(path, null, 'DELETE'); show(back); }), el('button', { type: 'button', onclick: () => box.replaceChildren(ask) }, 'Keep')) }, 'Delete'); box.append(ask); return box; }
async function show(name) {
  view = views[name] ? name : 'inbox'; history.replaceState(null, '', '#' + view);
  tabs.replaceChildren(...Object.entries(views).map(([k, [l]]) => { const b = el('button', { type: 'button', onclick: () => show(k) }, l); if (k === view) b.setAttribute('aria-current', 'page'); return b; }), el('button', { type: 'button', onclick: async () => { await api('/logout', {}); login(); } }, 'Log out'));
  tabs.hidden = false; const want = view;
  try { const k = await views[want][1](); if (view === want) main.replaceChildren(...k.flat(3).filter(x => x)); } catch (e) { e.status === 401 ? login() : main.replaceChildren(el('p', { className: 'err' }, e.message)); }
}
async function start() { me = await api('/me'); await show(location.hash.slice(1)); }
const resetToken = /^#reset=([\w-]+)$/.exec(location.hash)?.[1];
resetToken ? reset(resetToken) : start().catch(() => login());
