// The page that looks mods up. The list itself is mods/mods.json; docs/README.md says how to add to it.
import { $, scene, start, tall } from './page.js?v=6';
import { find, parts, plain } from './find.js?v=6';

// The cube answers too: whole when the mod works, half glass when it only started, open when a part of it goes wrong, in pieces when it has to go, glass when nobody tried it
const right = [.5, .08, .86], top = [.56, .72, .4];
start({ intro: false, wide: Array(7).fill(right), high: Array(7).fill(top) });
const LOOKS = { yes: [6, { flash: true }], starts: [6, { glass: .5 }], partly: [3], no: [0, { apart: true }], none: [6, { glass: true }] };
const SAY = { yes: 'Works', starts: 'Starts', partly: 'Partly', no: 'Leave out', none: 'Not tried yet' }, ORDER = ['yes', 'starts', 'partly', 'no'];
const REPORT = 'https://github.com/EladBG-code/Vilt/issues/new?template=mod_result.yml';
const STEP = 12, ROW = 77;                          // how many rows are made at a time, and how high a row is (--row in site.css)

const el = (tag, cls, ...inside) => { const e = document.createElement(tag); if (cls) e.className = cls; e.append(...inside.filter(Boolean)); return e; };
const link = (href, text, cls) => { const a = el('a', cls, text); a.href = href; return a; };
const mark = (id, cls) => { const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg'), u = document.createElementNS('http://www.w3.org/2000/svg', 'use'); u.setAttribute('href', '#' + id); s.append(u); s.setAttribute('aria-hidden', 'true'); if (cls) s.setAttribute('class', cls); return s; };
const day = iso => iso.split('-').reverse().join('/');
const list = words => words.length < 2 ? words.join('') : `${words.slice(0, -1).join(', ')} and ${words.at(-1)}`;
const say = mod => mod.versions ? 'Update it' : SAY[mod.runs];
const names = r => r.names;
const needs = mod => (mod.needs ?? []).map(n => typeof n === 'string' ? { name: n } : n);
const report = mod => `${REPORT}&title=${encodeURIComponent('Mod: ' + mod)}&mod=${encodeURIComponent(mod)}`;

// --- What was done with a mod, in words ---
const many = (n, what, done) => n ? `${n} ${what}${n > 1 ? 's' : ''} ${done}` : '';
function told({ runs, text, tour, settings, same, lib }) {
  const all = tour && [many(tour.blocks, 'block', 'placed'), many(tour.screens, 'screen', 'opened'), many(tour.items, 'item', 'drawn'), many(tour.creatures, 'creature', 'summoned'), many(tour.structures, 'structure', 'built'), many(tour.biomes, 'biome', 'visited')].filter(Boolean);
  return [
    text ?? (lib ? 'A library. It ran with the mods that need it.' : runs === 'starts' ? 'A world opens with it. What it does there was not tried yet.' : ''),
    all && `The test went through what it adds: ${list(all)}.`,
    settings && 'Its settings open.',
    same && 'On a server, what it adds came out the same as on NeoForge.',
  ].filter(Boolean).join(' ');
}

// --- One mod: a row that opens. The list is long, so what is inside a row is made when it is opened ---
function dress(r, q) {                              // q: what was typed, which is marked in the name
  if (!r.li) {
    const { mod } = r, tile = el('span', 'tile', mod.name[0].toUpperCase());
    if (mod.icon) {
      const img = el('img'); Object.assign(img, { alt: '', width: 48, height: 48, loading: 'lazy', decoding: 'async', referrerPolicy: 'no-referrer', src: mod.icon });
      img.addEventListener('error', () => img.remove()); tile.append(img);
    }
    const version = mod.versions ?? mod.version, kind = mod.file && (mod.file === 'both' ? 'both files' : `${mod.file} file`);
    r.name = el('b'); r.head = el('summary', '', tile, el('span', 'who', r.name, el('small', '', [version, kind].filter(Boolean).join(' · '))), el('span', 'state', mark(mod.runs), say(mod)), mark('down', 'down'));
    r.box = el('details', '', r.head); r.li = el('li', '', r.box); r.li.dataset.runs = mod.runs;
    r.head.addEventListener('click', () => inside(r));   // just before it opens
    r.box.addEventListener('toggle', () => { if (r.box.open && r.li.isConnected) { inside(r); answer(mod); } });   // the event comes late, and by then more may have been typed
  }
  if (r.asked !== q) { r.asked = q; r.name.replaceChildren(...parts(r.mod.name, q).map(([text, on]) => on ? el('mark', '', text) : text)); }
  return r.li;
}

function inside(r) {
  if (r.more) return;
  const { mod } = r, facts = el('dl', 'facts'), fact = (what, ...how) => facts.append(el('div', '', el('dt', '', what), el('dd', '', ...how)));
  if (mod.on) {
    fact('On a server', mod.on.includes('server') ? 'Ran' : 'Not tried');
    fact('In the game', mod.on.includes('game') ? 'Ran' + (mod.beside ? ` beside ${list(mod.beside)}` : '') : 'Not tried');
  }
  if (mod.runs !== 'no' && mod.file) fact('Take', mod.file === 'both' ? 'Both its files, for Fabric and for NeoForge' : `Its file for ${mod.file} 1.21.1`);
  if (mod.needs) fact('Needs', ...needs(mod).flatMap((n, i) => {
    const other = rows.find(o => o.mod.name === n.name);
    return [i ? ', ' : '', n.link ? link(n.link, n.name) : other ? link('?q=' + encodeURIComponent(n.name), n.name, 'to') : n.name, n.version ? ` ${n.version}` : other?.mod.file === 'both' ? ' (both files)' : ''];
  }));
  if (mod.lib) {
    const by = rows.filter(o => needs(o.mod).some(n => n.name === mod.name)).map(o => o.mod.name);
    if (by.length) fact('Needed by', list(by.length > 5 ? [...by.slice(0, 4), `${by.length - 4} more`] : by));
  }
  if (mod.id) fact('Its id', el('code', '', mod.id));
  if (mod.date) { const t = el('time', '', day(mod.date)); t.dateTime = mod.date; fact('Tried on', t); }

  const where = mod.link && new URL(mod.link).hostname.replace('www.', ''), words = told(mod);
  r.box.append(r.more = el('div', 'more',
    mod.fails && el('div', 'fails', el('h3', '', 'What goes wrong'), el('ul', '', ...mod.fails.map(f => el('li', '', mark('partly'), f)))),
    words && el('p', '', words), facts.childElementCount ? facts : null,
    el('p', 'ways', mod.link && link(mod.link, where === 'modrinth.com' ? 'See it on Modrinth' : where === 'curseforge.com' ? 'See it on CurseForge' : 'See its page'), mod.runs !== 'no' && link(report(mod.name), mod.runs === 'starts' ? 'Tell how it went for you' : 'It went differently for me'))));
}
const unfold = r => { inside(r); r.box.open = true; };

// --- The answer beside the list ---
const verdict = $('#verdict');
let last = null;
function answer(mod, runs = mod?.runs) {
  const key = runs ? `${runs} ${mod?.name ?? ''}` : ''; if (key === last) return; last = key;
  if (runs) scene?.show(...LOOKS[runs]); else scene?.show(0);
  verdict.classList.remove('on');
  if (!runs) return;
  void verdict.offsetWidth;                         // starts the animation again
  verdict.firstChild.textContent = mod?.versions ? say(mod) : SAY[runs]; verdict.lastChild.textContent = mod?.name ?? '';
  verdict.classList.add('on');
}

// --- The list comes in batches of rows. A batch is made when it is one window away, and keeps the place of its rows until then:
// so the page is as light with a thousand mods as with ten, the scroll bar tells the truth, and the end of the page can be reached ---
const near = new IntersectionObserver(on => { for (const e of on) if (e.isIntersecting) make(e.target); }, { rootMargin: '100% 0px' });
function wait(some) {
  const go = el('button', '', 'Show more mods'), batch = el('ul', 'wait', el('li', '', go)); batch.rows = some; batch.style.setProperty('--n', some.length);
  go.type = 'button'; go.addEventListener('focus', () => { make(batch); batch.rows[0].head.focus(); });   // for the Tab key and for screen readers, which may come without scrolling
  return batch;
}
function make(batch) {
  const q = input.value.trim(); near.unobserve(batch); batch.classList.remove('wait');
  batch.replaceChildren(...batch.rows.map(r => { dress(r, q); if (q && r !== seen[0]) r.box.open = false; return r.li; }));
}

// --- Looking up. Every mod is searched and counted, also those that have no row yet ---
const input = $('#q'), out = $('#list'), none = $('#none'), count = $('#count'), show = $('#show');
const asked = new URLSearchParams(location.search);
let rows = [], seen = [], later = 0, only = ORDER.includes(asked.get('show')) ? asked.get('show') : '';
input.value = asked.get('q') ?? '';
const place = r => ORDER.indexOf(r.mod.runs) + (r.mod.lib ? .5 : 0);   // the libraries stand after the mods that people look for

function look(came) {                               // came: from a link, with the name of one mod
  const q = input.value.trim(), hits = find(q, rows, names); seen = hits.filter(r => !only || r.mod.runs === only);
  if (!q) seen.sort((a, b) => place(a) - place(b));
  const batches = []; for (let i = 0; i < seen.length; i += STEP) batches.push(wait(seen.slice(i, i + STEP)));
  const first = batches.slice(0, Math.ceil(innerHeight / ROW / STEP)), had = new Set(seen.filter(r => r.li?.isConnected)); let fresh = 0;
  for (const batch of first) {
    make(batch);
    for (const r of batch.rows) { r.li.classList.toggle('in', !had.has(r)); if (!had.has(r)) r.li.style.setProperty('--i', Math.min(fresh++, 10)); }
  }
  near.disconnect(); out.replaceChildren(...batches); out.parentElement.hidden = !seen.length;
  clearTimeout(later); later = setTimeout(() => batches.slice(first.length).forEach(batch => near.observe(batch)), q ? 150 : 0);   // not with each letter
  none.hidden = !!seen.length || !rows.length;
  if (!none.hidden) {
    $('#asked').textContent = q || SAY[only]; $('#tell').href = report(q);
    $('#seek').href = `https://modrinth.com/mods?q=${encodeURIComponent(q)}&v=1.21.1&g=categories:neoforge`;
  }
  for (const b of show.children) { const k = b.dataset.show; b.setAttribute('aria-pressed', String(k === only)); b.lastChild.textContent = hits.filter(r => !k || r.mod.runs === k).length; }
  count.textContent = !rows.length ? '' : seen.length === 1 ? `${seen[0].mod.name}: ${say(seen[0].mod)}` : seen.length ? `${seen.length} mods` : 'No result yet';
  $('#clear').hidden = !input.value; document.body.classList.toggle('asking', !!q);
  if (q && (seen.length === 1 || came && seen.length && names(seen[0]).some(n => plain(n) === plain(q)))) unfold(seen[0]);
  if (rows.length) q ? answer(seen[0]?.mod, seen.length ? undefined : 'none') : answer(seen.find(r => r.box?.open && r.li.isConnected)?.mod);
  const p = new URLSearchParams(); if (q) p.set('q', q); if (only) p.set('show', only);
  try { history.replaceState(null, '', String(p) ? `?${p}` : location.pathname); } catch { /* Safari allows a hundred of these in half a minute */ }
}
const again = came => {                             // something else is asked for, so the window goes back to where the list begins
  const top = $('.lead').getBoundingClientRect().bottom + scrollY - 54; if (scrollY > top) scrollTo({ top, behavior: 'instant' });
  look(came === true);
};

for (const k of ['', ...ORDER]) {
  const b = el('button', '', k && mark(k), k ? SAY[k] : 'All', el('span')); b.type = 'button'; b.dataset.show = k;
  b.addEventListener('click', () => { only = k; again(); }); show.append(b);
}
input.addEventListener('input', again);
$('#clear').addEventListener('click', () => { input.value = ''; again(); input.focus(); });
out.addEventListener('click', e => {                // from a mod to one that it needs
  const a = e.target.closest('a.to'); if (!a || e.ctrlKey || e.metaKey || e.shiftKey) return;
  e.preventDefault(); input.value = a.textContent; only = ''; again(true);
});
function go(i) {                                    // to a row by the keys, also when it is not made yet
  const r = seen[i]; if (!r) return false;
  const batch = out.children[Math.floor(i / STEP)]; if (batch.classList.contains('wait')) make(batch);
  r.head.focus(); return true;
}
$('#ask').addEventListener('submit', e => { e.preventDefault(); if (seen[0]) { unfold(seen[0]); go(0); } else input.blur(); });
addEventListener('keydown', e => {
  if (e.ctrlKey || e.metaKey || e.altKey) return;
  const at = seen.findIndex(r => r.head === document.activeElement), typing = document.activeElement === input;
  if (e.key === '/' && !typing) { e.preventDefault(); input.focus(); input.select(); }
  else if (e.key === 'Escape' && (typing || at >= 0)) { if (typing && input.value) { input.value = ''; again(); } input.focus(); }
  else if (e.key === 'ArrowDown' && (typing || at >= 0)) { if (go(at + 1)) e.preventDefault(); }
  else if (e.key === 'ArrowUp' && at >= 0) { e.preventDefault(); if (at) go(at - 1); else input.focus(); }
});
// On a phone the keyboard takes half of the window, so the field moves up under the menu
input.addEventListener('focus', () => { if (tall.matches) setTimeout(() => { const y = $('#ask').getBoundingClientRect().top + scrollY - 84; if (scrollY < y) scrollTo({ top: y, behavior: 'smooth' }); }, 60); });

try {
  const data = await (await fetch('mods.json', { cache: 'no-cache' })).json();
  rows = data.mods.map(mod => ({ mod, names: [mod.name, ...(mod.also ?? []), ...(mod.id ? [mod.id] : [])] }));
  $('#as-of').textContent = `The results are for Vilt’s code of ${day(data.vilt.date)} (${data.vilt.commit}).`;
  look(true);
} catch (e) {
  console.error(e);
  out.parentElement.replaceWith(el('p', 'card glass', 'The list did not load. Reload the page, or ', link('https://github.com/EladBG-code/Vilt/blob/main/docs/mods/mods.json', 'read it on GitHub'), '.'));
}
