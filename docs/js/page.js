// What every page shares: the cube behind it, the motion button, the light on the glass, the copy buttons.
import { startScene } from './scene.js?v=5';

export const root = document.documentElement, $ = s => document.querySelector(s), all = s => [...document.querySelectorAll(s)];
root.classList.add('js');
export const store = { get(k) { try { return localStorage.getItem(k); } catch { return null; } }, set(k, v) { try { localStorage.setItem(k, v); } catch { /* private window */ } } };
const lessMotion = matchMedia('(prefers-reduced-motion: reduce)');
export const tall = matchMedia('(max-width: 860px), (max-aspect-ratio: 21/20)');   // the same line as in site.css

// The scene, or null where there is no WebGL 2. The options are those of startScene
export let scene = null;
export let moving = true;
const button = $('#motion');
function setMotion(on) {
  moving = on; scene?.move(on); root.classList.toggle('paused', !on);
  button.setAttribute('aria-pressed', String(!on));
}
export function start(options = {}) {
  const noScene = () => { scene = null; root.classList.add('no-scene'); };
  try { scene = startScene($('#scene'), { ...options, onLost: noScene, tall: () => tall.matches }); } catch (e) { console.error(e); }
  if (!scene) noScene();
  setMotion(store.get('vilt-motion') ? store.get('vilt-motion') === 'on' : !lessMotion.matches);
}
button.addEventListener('click', () => { setMotion(!moving); store.set('vilt-motion', moving ? 'on' : 'off'); });
lessMotion.addEventListener('change', () => { if (!store.get('vilt-motion')) setMotion(!lessMotion.matches); });

// --- The thread at the top shows how much of the page was read ---
const read = () => { const max = root.scrollHeight - innerHeight; root.style.setProperty('--read', max > 0 ? Math.min(1, scrollY / max).toFixed(4) : 0); };
addEventListener('scroll', read, { passive: true }); addEventListener('resize', read);
read();

// --- Pointer: the edge of the glass lights up, the pieces move aside, a press throws them ---
const fine = matchMedia('(hover: hover) and (pointer: fine)'), glass = document.getElementsByClassName('glass'), buttons = document.getElementsByClassName('btn');
const place = e => [e.clientX / innerWidth * 2 - 1, 1 - e.clientY / $('#scene').clientHeight * 2];
addEventListener('pointermove', e => {
  if (e.pointerType === 'touch') return;
  scene?.point(...place(e), !e.target.closest?.('.glass, .btn'));
  if (fine.matches) for (const el of [...glass, ...buttons]) { const r = el.getBoundingClientRect(); if (r.bottom < 0 || r.top > innerHeight) continue; el.style.setProperty('--mx', `${e.clientX - r.left}px`); el.style.setProperty('--my', `${e.clientY - r.top}px`); }
}, { passive: true });
root.addEventListener('pointerleave', () => scene?.point(0, 0, false));
addEventListener('click', e => { if (!e.target.closest('a, button, input, summary, .glass') && !getSelection()?.toString()) scene?.press(...place(e)); });

// --- Copy ---
all('.copy').forEach(b => b.addEventListener('click', async () => {
  const code = b.parentElement.querySelector('code');
  try { await navigator.clipboard.writeText(code.textContent); b.textContent = 'Copied'; }
  catch { getSelection().selectAllChildren(code); b.textContent = 'Press Ctrl+C'; }
  setTimeout(() => { b.textContent = 'Copy'; }, 2000);
}));
