// What every page shares: the cube behind it, the motion button, the light on the glass, the copy buttons.
import { startScene } from './scene.js?v=6';

export const root = document.documentElement, $ = s => document.querySelector(s), all = s => [...document.querySelectorAll(s)];
root.classList.add('js');
export const store = { get(k) { try { return localStorage.getItem(k); } catch { return null; } }, set(k, v) { try { localStorage.setItem(k, v); } catch { /* private window */ } } };
const lessMotion = matchMedia('(prefers-reduced-motion: reduce)');
export const tall = matchMedia('(max-width: 860px), (max-aspect-ratio: 21/20)');   // the same line as in site.css
const fine = matchMedia('(hover: hover) and (pointer: fine)');                    // a mouse

// The scene, or null where there is no WebGL 2. The options are those of startScene
export let scene = null;
export let moving = true;
const button = $('#motion');
function setMotion(on) {
  moving = on; scene?.move(on); root.classList.toggle('paused', !on);
  button.setAttribute('aria-pressed', String(!on));
}
// When even the smallest cube is too much: the glass loses its blur, and below 20 frames a second the cube stands still, unless the visitor started it.
// A phone that saves its battery draws 30 a second and has no trouble with it
function ease(frame) {
  if (frame < 36 && !fine.matches) return;
  if (!root.classList.contains('slow')) root.classList.add('slow'); else if (frame > 50 && !store.get('vilt-motion')) setMotion(false);
}
export function start(options = {}) {
  const noScene = () => { scene = null; root.classList.add('no-scene'); };
  try { scene = startScene($('#scene'), { ...options, onLost: noScene, onSlow: ease, tall: () => tall.matches }); } catch (e) { console.error(e); }
  if (!scene) noScene();
  setMotion(store.get('vilt-motion') ? store.get('vilt-motion') === 'on' : !lessMotion.matches);
}
button.addEventListener('click', () => { setMotion(!moving); store.set('vilt-motion', moving ? 'on' : 'off'); });
lessMotion.addEventListener('change', () => { if (!store.get('vilt-motion')) setMotion(!lessMotion.matches); });

// --- The thread at the top shows how much of the page was read ---
// It is only moved. A variable on the root would have every element worked out anew with each step of a scroll, and another clip would have the page painted again
const thread = $('.thread i');
const read = () => { const max = root.scrollHeight - innerHeight; thread.style.transform = `translateX(${((max > 0 ? Math.min(1, scrollY / max) : 0) * 100 - 100).toFixed(3)}%)`; };
addEventListener('scroll', read, { passive: true }); addEventListener('resize', read);
read();

// --- Pointer: the edge of the glass lights up, the pieces move aside, a press throws them ---
// What stands inside the glass inherits --mx and --my, so a long list stands before its glass and not in it (.long)
const glass = document.getElementsByClassName('glass'), buttons = document.getElementsByClassName('btn');
const place = e => [e.clientX / innerWidth * 2 - 1, 1 - e.clientY / $('#scene').clientHeight * 2];
const REACH = 420, near = new Set([...glass, ...buttons]);   // how far the light goes, and what it falls on. Until the pointer moves, everything is lit
let moved = null;
function light() {                                  // once in a frame, for what the light falls on or just left, and everything is measured before anything is set
  const e = moved; moved = null; if (!e) return;
  scene?.point(...place(e), !e.target.closest?.('.glass, .btn, .long'));
  if (!fine.matches) return;
  const x = e.clientX, y = e.clientY, lit = [...glass, ...buttons].map(el => [el, el.getBoundingClientRect()]).filter(([el, r]) => {
    const is = r.width && Math.hypot(Math.max(r.left - x, 0, x - r.right), Math.max(r.top - y, 0, y - r.bottom)) < REACH, was = near.has(el);
    if (is) near.add(el); else near.delete(el); return is || was;
  });
  for (const [el, r] of lit) { el.style.setProperty('--mx', `${x - r.left}px`); el.style.setProperty('--my', `${y - r.top}px`); }
}
addEventListener('pointermove', e => { if (e.pointerType === 'touch') return; if (!moved) requestAnimationFrame(light); moved = e; }, { passive: true });
root.addEventListener('pointerleave', () => { moved = null; scene?.point(0, 0, false); });
addEventListener('click', e => { if (!e.target.closest('a, button, input, summary, .glass, .long') && !getSelection()?.toString()) scene?.press(...place(e)); });

// --- Copy ---
all('.copy').forEach(b => b.addEventListener('click', async () => {
  const code = b.parentElement.querySelector('code');
  try { await navigator.clipboard.writeText(code.textContent); b.textContent = 'Copied'; }
  catch { getSelection().selectAllChildren(code); b.textContent = 'Press Ctrl+C'; }
  setTimeout(() => { b.textContent = 'Copy'; }, 2000);
}));
