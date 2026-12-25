import { startScene, TOP } from './scene.js?v=3';

const root = document.documentElement, $ = s => document.querySelector(s), all = s => [...document.querySelectorAll(s)];
root.classList.add('js');
const lessMotion = matchMedia('(prefers-reduced-motion: reduce)');
const saved = { get() { try { return localStorage.getItem('vilt-motion'); } catch { return null; } }, set(v) { try { localStorage.setItem('vilt-motion', v); } catch { /* private window */ } } };

const tall = matchMedia('(max-width: 860px), (max-aspect-ratio: 21/20)');   // the same line as in site.css
let scene = null;
const noScene = () => { scene = null; root.classList.add('no-scene'); };
try { scene = startScene($('#scene'), { onLost: noScene, tall: () => tall.matches }); } catch (e) { console.error(e); }
if (!scene) noScene();

// --- Motion on or off ---
let moving = true;
const button = $('#motion');
function setMotion(on) {
  moving = on; scene?.move(on); root.classList.toggle('paused', !on);
  button.setAttribute('aria-pressed', String(!on));
}
setMotion(saved.get() ? saved.get() === 'on' : !lessMotion.matches);
button.addEventListener('click', () => { setMotion(!moving); saved.set(moving ? 'on' : 'off'); });
lessMotion.addEventListener('change', () => { if (!saved.get()) setMotion(!lessMotion.matches); });

// --- Scrolling ---
const stops = all('[data-s]'), steps = all('.step'), links = all('.bar nav a'), targets = links.map(a => $(a.hash));
let due = false;
function read() {
  due = false;
  const middle = innerHeight / 2, max = root.scrollHeight - innerHeight;
  root.style.setProperty('--read', max > 0 ? (scrollY / max).toFixed(4) : 0);
  const at = stops.map(el => {                       // a section taller than the window holds its state while it fills it
    const card = el.matches('.step') && el.firstElementChild.getBoundingClientRect();
    if (card) { const c = tall.matches ? card.bottom - innerHeight + 20 : card.top + card.height / 2 - middle; return { s: +el.dataset.s, from: c, to: c }; }
    const r = el.getBoundingClientRect(), slack = Math.max(0, (r.height - innerHeight) / 2), c = r.top + r.height / 2 - middle;
    return { s: +el.dataset.s, from: c - slack, to: c + slack };
  });
  let s = at[0].s;
  for (let i = 0; i < at.length; i++) {
    if (at[i].from <= 0) s = at[i].s;
    const next = at[i + 1];
    if (next && at[i].to < 0 && next.from > 0) { s += (next.s - at[i].s) * (-at[i].to / (next.from - at[i].to)); break; }
  }
  scene?.go(s, scrollY / innerHeight * 2.2);
  steps.forEach((el, i) => { const on = Math.abs(s - i - 1) < .42; if (on !== el.classList.contains('on')) { el.classList.toggle('on', on); if (on) started[i]?.(); } });
  let here = -1; targets.forEach((el, i) => { if (el.getBoundingClientRect().top < innerHeight * .45) here = i; });
  if (scrollY > max - innerHeight * .4) here = -1;
  links.forEach((a, i) => i === here ? a.setAttribute('aria-current', 'true') : a.removeAttribute('aria-current'));
}
const ask = () => { if (!due) { due = true; requestAnimationFrame(read); } };
addEventListener('scroll', ask, { passive: true }); addEventListener('resize', ask);

// --- Step 2: the names change letter by letter ---
const signs = 'abcdefghijklmnopqrstuvwxyz_0123456789';
function rename() {
  if (!moving) return;
  const from = performance.now(), rows = all('.names [data-to]');
  const tick = now => {
    let busy = false;
    rows.forEach((el, row) => {
      const to = el.dataset.to, old = el.previousElementSibling.textContent, t = (now - from - 250 - row * 170) / 45;
      el.textContent = [...to].map((c, i) => { if (t > i + 6) return c; busy = true; return t > i ? signs[Math.random() * signs.length | 0] : old[i] ?? ' '; }).join('');
    });
    if (busy && moving) requestAnimationFrame(tick); else rows.forEach(el => { el.textContent = el.dataset.to; });
  };
  requestAnimationFrame(tick);
}

// --- Step 4: one square for each of the 747 classes ---
const cells = $('#cells'), COLS = 45, ROWS = 17, COUNT = 747, shades = ['#8034F0', '#9146FF', '#A970FF'], weave = TOP.split(' ');
function paintCells(share) {
  const w = cells.clientWidth, h = w * ROWS / COLS, dpr = Math.min(devicePixelRatio || 1, 2), c = cells.getContext('2d');
  cells.width = w * dpr; cells.height = h * dpr; c.scale(dpr, dpr);
  const size = w / COLS;
  for (let i = 0; i < COUNT; i++) {
    const x = i % COLS, y = Math.floor(i / COLS), lit = share * 1.25 - i / COUNT, on = lit > ((i * 7919) % 97) / 97 * .25;
    c.fillStyle = on ? shades[+weave[y % 16][x % 16]] : 'rgba(236,214,255,.13)';
    if (on && share < 1 && lit < .3) c.fillStyle = '#F3E6FF';
    c.fillRect(x * size, y * size, size - 1.5, size - 1.5);
  }
}
let filled = 0;
function run() {
  if (!moving) { filled = 1; paintCells(1); return; }
  const from = performance.now();
  const tick = now => { filled = Math.min(1, (now - from) / 1900); paintCells(filled); if (filled < 1) requestAnimationFrame(tick); };
  requestAnimationFrame(tick);
}
new ResizeObserver(() => paintCells(filled)).observe(cells);
const started = [null, rename, null, run];

// --- Pointer: the edge of the glass lights up, the pieces move aside, a press throws them ---
const fine = matchMedia('(hover: hover) and (pointer: fine)'), lit = all('.glass, .btn');
const place = e => [e.clientX / innerWidth * 2 - 1, 1 - e.clientY / $('#scene').clientHeight * 2];
addEventListener('pointermove', e => {
  if (e.pointerType === 'touch') return;
  scene?.point(...place(e), !e.target.closest?.('.glass, .btn'));
  if (fine.matches) lit.forEach(el => { const r = el.getBoundingClientRect(); if (r.bottom < 0 || r.top > innerHeight) return; el.style.setProperty('--mx', `${e.clientX - r.left}px`); el.style.setProperty('--my', `${e.clientY - r.top}px`); });
}, { passive: true });
root.addEventListener('pointerleave', () => scene?.point(0, 0, false));
addEventListener('click', e => { if (!e.target.closest('a, button, .glass') && !getSelection()?.toString()) scene?.press(...place(e)); });

// --- Copy ---
all('.copy').forEach(b => b.addEventListener('click', async () => {
  const code = b.parentElement.querySelector('code');
  try { await navigator.clipboard.writeText(code.textContent); b.textContent = 'Copied'; }
  catch { getSelection().selectAllChildren(code); b.textContent = 'Press Ctrl+C'; }
  setTimeout(() => { b.textContent = 'Copy'; }, 2000);
}));

read();
