// Finds things by the way people type them: "ae2", "farmers delight", "framed bloks".

const drop = /[\u0300-\u036f'’`´]/g;
export const plain = s => s.normalize('NFKD').replace(drop, '').toLowerCase().replace(/[^\p{L}\p{N}]+/gu, ' ').trim();
const joined = s => s.replace(/ /g, '');
// What was typed without the words that say nothing: "how do i install the create mod" is "install create"
const FILL = new Set('a an and are can cant do does doesnt for how i in is it mod mods my not of on or the to what when why with wont'.split(' '));
export const core = q => q.split(' ').filter(w => !FILL.has(w)).join(' ') || q;

// How many letters have to change until "typed" is the beginning of "word"
function slips(typed, word, most) {
  const w = word.slice(0, typed.length + most), n = w.length;
  let before = [], last = [...Array(n + 1).keys()];
  for (let i = 1; i <= typed.length; i++) {
    const row = [i];
    for (let j = 1; j <= n; j++) {
      const same = typed[i - 1] === w[j - 1];
      row[j] = Math.min(last[j] + 1, row[j - 1] + 1, last[j - 1] + (same ? 0 : 1));
      if (i > 1 && j > 1 && typed[i - 1] === w[j - 2] && typed[i - 2] === w[j - 1]) row[j] = Math.min(row[j], before[j - 2] + 1);
    }
    before = last; last = row;
  }
  return Math.min(...last);
}

const known = new Map();                            // every name as it is compared, made once
function form(name) {
  if (!known.has(name)) { const text = plain(name); known.set(name, { whole: joined(text), words: text.split(' ') }); }
  return known.get(name);
}

// How well a name fits what was typed: the name itself, its beginning, words of it, its first letters, a piece of it
function fits(q, name) {
  const { whole, words } = form(name), typed = joined(q);
  if (whole === typed) return 100;
  if (whole.startsWith(typed)) return words.some((_, i) => { const w = words.slice(0, i + 1).join(''); return w === typed || w === typed + 's'; }) ? 90 : 85;
  if (q.split(' ').every(w => words.some(v => v.startsWith(w)))) return 78;
  if (typed.length > 1 && words.map(w => /^\d/.test(w) ? w : w[0]).join('').startsWith(typed)) return 70;
  return typed.length > 2 && whole.includes(typed) ? 60 : 0;
}
// Or was it a slip of the finger?
function nearly(q, name) {
  const { words } = form(name), typed = joined(q), most = typed.length < 4 ? 0 : typed.length < 8 ? 1 : 2;
  const off = most ? Math.min(...words.map((_, i) => slips(typed, words.slice(i).join(''), most))) : 1;
  return off <= most ? 40 - off * 8 : 0;
}

// Or does the name stand in the middle of a question: "does create work with sodium"
function named(q, name) {
  const { whole, words } = form(name); return whole.length > 2 && ` ${q} `.includes(` ${words.join(' ')} `) ? whole.length : 0;
}

// What fits in "list", the best first. Where two fit as well, the list's own order stays. names(item) is what it is called
export function find(query, list, names) {
  const q = plain(query), short = core(q);
  if (!q) return list.slice();
  const by = how => list.map(item => ({ item, score: Math.max(...names(item).map(n => Math.max(how(q, n), short === q ? 0 : how(short, n)))) })).filter(h => h.score);
  let hits = []; for (const how of [fits, named, nearly]) if (!hits.length) hits = by(how);
  return hits.sort((a, b) => b.score - a.score).map(h => h.item);
}

// Cuts "text" into [part, was it typed?]
export function parts(text, query) {
  let flat = '', at = [];
  for (let i = 0; i < text.length; i++) { const c = text[i].normalize('NFKD').replace(drop, '').toLowerCase().replace(/[^\p{L}\p{N}]/gu, ' '); for (const x of c) { flat += x; at.push(i); } }
  const on = new Array(text.length).fill(false);
  for (const w of plain(query).split(' ').filter(Boolean)) {
    let i = (' ' + flat).indexOf(' ' + w);                          // at the start of a word if it can be
    if (i < 0 && w.length > 2) i = flat.indexOf(w);
    if (i >= 0) for (let j = at[i]; j <= at[i + w.length - 1]; j++) on[j] = true;
  }
  const out = [];
  [...on.keys()].forEach(i => { const p = out[out.length - 1]; if (p && p[1] === on[i]) p[0] += text[i]; else out.push([text[i], on[i]]); });
  return out;
}
