'use strict';
const $ = i => document.getElementById(i), base = '/api/public/' + encodeURIComponent(location.pathname.split('/')[2]);
function say(text, mine, sources = []) {
  const d = document.createElement('div'); d.className = 'msg' + (mine ? ' me' : ''); d.textContent = text;
  for (const s of sources) { const q = document.createElement('blockquote'); q.textContent = s.quote ? `“${s.quote}” (${s.title})` : `From: ${s.title}`; d.append(q); }
  $('log').append(d); d.scrollIntoView({ block: 'end' }); return d;
}
async function post(p, b) { const r = await fetch(base + p, { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify(b) }); const j = await r.json(); if (!r.ok) throw new Error(j.error); return j; }
function lead(msg) { $('ask').hidden = true; $('lead').hidden = false; $('m').value ||= msg || ''; }
function person(msg) { const b = document.createElement('button'); b.type = 'button'; b.textContent = 'Leave a message'; b.onclick = () => lead(msg); $('log').append(b); b.scrollIntoView({ block: 'end' }); }
$('back').onclick = () => { $('lead').hidden = true; $('ask').hidden = false; };
$('ask').onsubmit = async e => { e.preventDefault(); const q = $('q').value.trim(); if (!q) return; $('q').value = ''; say(q, true); const w = say('Looking it up…');
  try { const a = await post('/ask', { question: q }); w.remove(); if (a.answered) say(a.answer, false, a.sources.map(s => s.quote === a.answer ? { ...s, quote: "" } : s)); else { say("I don't have an answer to that, so I won't guess. Leave a message and the team will reply."); person(q); } } catch (x) { w.textContent = x.message || 'That did not work. Please try again.'; } };
$('lead').onsubmit = async e => { e.preventDefault(); try { await post('/enquiry', { name: $('n').value, email: $('e').value, message: $('m').value }); $('lead').reset(); $('back').onclick(); say('Thanks, your message has been saved. The team will reply by email.'); } catch (x) { say(x.message || 'That did not send. Please try again.'); } };
fetch(base).then(r => r.ok ? r.json() : Promise.reject()).then(b => { $('name').textContent = b.name; say(b.answers ? 'Hi, what would you like to know?' : 'Hi, leave a message and the team will reply.'); person(''); if (!b.answers) lead(''); }).catch(() => say('This page is not available.'));
