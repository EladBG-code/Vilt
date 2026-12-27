// The wiki. Every article is in the page already; this shows one at a time, and searches them.
import { $, all, root, scene, start, tall } from './page.js?v=4';
import { core, parts, plain } from './find.js?v=4';

const place = [.74, .06, .92], top = [.62, .74, .36];
start({ intro: false, wide: Array(7).fill(place), high: Array(7).fill(top) });

const el = (tag, cls, ...inside) => { const e = document.createElement(tag); if (cls) e.className = cls; e.append(...inside); return e; };
const pages = all('article'), links = all('#groups a'), title = page => page.querySelector('h1').textContent;
const link = (href, text, cls) => { const a = el('a', cls, text); a.href = href; return a; };

// The way back, and to the article before and after
pages.forEach((page, i) => {
  page.prepend(link('#', 'All topics', 'up'));
  const near = [[pages[i - 1], 'Previous'], [pages[i + 1], 'Next']].map(([p, word], j) => p ? el('a', j ? 'next' : 'prev', el('small', '', word), title(p)) : el('span'));
  near.forEach((a, j) => { const p = pages[i + (j ? 1 : -1)]; if (p) a.href = '#' + p.id; });
  page.append(el('div', 'turn', ...near));
  page.addEventListener('beforematch', () => { location.hash = page.id; });   // the browser's own search found something in a closed article
});

let first = true;
function open() {
  let id = ''; try { id = decodeURIComponent(location.hash.slice(1)); } catch { /* not an address of ours */ }
  const target = id && document.getElementById(id), page = target?.closest?.('article') ?? null;
  document.body.classList.toggle('reading', !!page); $('#groups').classList.toggle('glass', !!page);
  pages.forEach(p => p === page ? p.removeAttribute('hidden') : p.setAttribute('hidden', 'until-found'));
  links.forEach(a => a.hash === '#' + page?.id ? a.setAttribute('aria-current', 'page') : a.removeAttribute('aria-current'));
  document.title = page ? `${title(page)} · Vilt wiki` : 'Vilt wiki';
  scene?.show(page ? +page.dataset.cube : 0);
  if (!first || page) { root.style.scrollBehavior = 'auto'; page && target !== page ? target.scrollIntoView() : scrollTo(0, 0); root.style.scrollBehavior = ''; }
  if (page && !first) { const h = page.querySelector('h1'); h.tabIndex = -1; h.focus({ preventScroll: true }); }
  first = false;
}
addEventListener('hashchange', () => { clear(); open(); });

// --- Search ---
const input = $('#q'), found = $('#found'), groups = $('#groups'), count = $('#count');
const blocks = pages.flatMap(page => [{ page, text: page.dataset.also ?? '', top: true }, ...[...page.querySelectorAll('h1, h2, h3, p, li, dt, dd, th, td')].filter(b => !b.querySelector('h2, h3, p, li') && !b.closest('.turn'))
  .map(b => ({ page, text: (b.matches('.pairs li') ? [...b.children].map(c => c.textContent).join(': ') : b.textContent).trim().replace(/\s+/g, ' '), head: /^H/.test(b.tagName) || b.tagName === 'DT', top: b.tagName === 'H1' }))]);
const stem = w => w.length > 4 ? w.replace(/(ies|ing|ed|e?s)$/, '') : w;   // "crashes" and "crashing" find "crash"
function cut(text, q) {                              // the piece of a long text around what was typed
  const w = q.split(' ')[0], at = Math.max(0, text.toLowerCase().indexOf(w) - 50), from = at && text.indexOf(' ', at) + 1;
  return (from ? '… ' : '') + text.slice(from, from + 150).replace(/\s+\S*$/, m => text.length > from + 150 ? ' …' : m);
}
function look() {
  const words = core(plain(input.value)).split(' ').map(stem), q = words.join(' '); $('#clear').hidden = !input.value;
  found.hidden = !q; groups.hidden = !!q;
  if (!q) { count.textContent = ''; return; }
  const fits = t => words.filter(w => (' ' + plain(t)).includes(' ' + w)).length, all = pages.map(page => {
    const own = blocks.filter(b => b.page === page), best = own.map(b => ({ b, s: fits(b.text) * 4 + (b.top ? 3 : b.head ? 2 : 0) })).sort((x, y) => y.s - x.s)[0];
    return { page, best: best.b, s: best.s, has: fits(own.map(b => b.text).join(' ')) };
  });
  const most = Math.max(...all.map(h => h.has)), hits = all.filter(h => most && h.has === most).sort((x, y) => y.s - x.s);   // the articles with most of the words
  const lit = text => parts(text, q).map(([t, on]) => on ? el('mark', '', t) : t);
  found.replaceChildren(...hits.map(h => { const a = link('#' + h.page.id, ''); a.append(el('b', '', ...lit(title(h.page)))); if (!h.best.top) a.append(el('span', '', ...lit(cut(h.best.text, q)))); return el('li', '', a); }));
  const typed = input.value.trim(), other = link('../mods/?q=' + encodeURIComponent(typed), '', 'other');
  other.append(el('b', '', `Look for “${typed}” in the list of mods`)); if (!hits.length) found.append(el('li', 'nothing', 'Nothing in the wiki about that.')); found.append(el('li', '', other));
  count.textContent = hits.length === 1 ? '1 article' : `${hits.length} articles`;
}
function clear() { if (input.value) { input.value = ''; look(); } }
input.addEventListener('input', look);
$('#clear').addEventListener('click', () => { clear(); input.focus(); });
$('#ask').addEventListener('submit', e => { e.preventDefault(); found.querySelector('a')?.click(); });
addEventListener('keydown', e => {
  if (e.ctrlKey || e.metaKey || e.altKey) return;
  const shown = [...document.querySelectorAll(found.hidden ? '#groups a' : '#found a')], at = shown.indexOf(document.activeElement), typing = document.activeElement === input;
  if (e.key === '/' && !typing && input.offsetParent) { e.preventDefault(); input.focus(); input.select(); }
  else if (e.key === 'Escape' && typing) clear();
  else if (e.key === 'ArrowDown' && (typing || at >= 0) && shown[at + 1]) { e.preventDefault(); shown[at + 1].focus(); }
  else if (e.key === 'ArrowUp' && at >= 0) { e.preventDefault(); (at ? shown[at - 1] : input).focus(); }
});
found.addEventListener('click', e => { const a = e.target.closest('a'); if (a && a.hash === location.hash) { e.preventDefault(); clear(); } });

open();
