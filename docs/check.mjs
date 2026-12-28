// Looks for mistakes in the website: node docs/check.mjs
//   --raise   first raises every "?v=" by one
//   --fill    first finds the missing icons of mods that link to Modrinth
import { existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url)), LIST = join(here, 'mods/mods.json'), wrong = [];
const files = readdirSync(here, { recursive: true }).filter(f => /\.(html|js|css)$/.test(f)).map(f => join(here, f));
const text = f => readFileSync(f, 'utf8'), name = f => relative(here, f), bad = (...what) => wrong.push(what.join(' '));

if (process.argv.includes('--raise')) for (const f of files) {
  const old = text(f), now = old.replace(/\?v=(\d+)/g, (m, n) => `?v=${+n + 1}`); if (now !== old) writeFileSync(f, now);
}

// The list of mods
const data = JSON.parse(text(LIST));
if (process.argv.includes('--fill')) {
  for (const mod of data.mods) {
    const slug = !mod.icon && mod.link?.match(/^https:\/\/modrinth\.com\/mod\/([\w-]+)$/)?.[1]; if (!slug) continue;
    const answer = await fetch(`https://api.modrinth.com/v2/project/${slug}`, { headers: { 'User-Agent': 'mod-list-check' } });
    if (!answer.ok) { bad('mods.json:', mod.name, 'was not found on Modrinth as', slug); continue; }
    const { icon_url } = await answer.json(); if (icon_url) mod.icon = icon_url;
  }
  const line = v => JSON.stringify(v).replace(/("(?:[^"\\]|\\.)*")|([:,])/g, (m, s) => s ?? m + ' ');
  writeFileSync(LIST, `{\n  "vilt": ${line(data.vilt)},\n  "mods": [\n    ${data.mods.map(line).join(',\n    ')}\n  ]\n}\n`);
}
const FIELDS = { name: 'string', also: 'list', id: 'string', runs: 'string', lib: 'true', file: 'string', version: 'string', versions: 'string', on: 'list', beside: 'list', needs: 'list', fails: 'list', text: 'string', tour: 'counts', settings: 'true', same: 'true', date: 'string', link: 'string', icon: 'string' };
const COUNTS = ['blocks', 'screens', 'items', 'creatures', 'structures', 'biomes'], MARKS = ['yes', 'starts', 'partly', 'no'];
const kind = v => Array.isArray(v) ? v.length ? 'list' : 'nothing' : v === true ? 'true' : typeof v === 'string' ? v ? 'string' : 'nothing' : v && Object.keys(v).length && Object.entries(v).every(([k, n]) => COUNTS.includes(k) && Number.isInteger(n) && n > 0) ? 'counts' : 'something else';
const day = /^20\d\d-[01]\d-[0-3]\d$/, web = /^https:\/\/\S+$/, seen = new Set();
if (!day.test(data.vilt?.date) || !/^[0-9a-f]{7,}$/.test(data.vilt?.commit)) bad('mods.json: "vilt" needs a commit and a date');
for (const mod of data.mods) {
  const no = (...what) => bad('mods.json:', mod.name ?? '(no name)', ...what);
  for (const [k, v] of Object.entries(mod)) if (FIELDS[k] !== kind(v)) no('has a wrong', `"${k}"`);
  if (!MARKS.includes(mod.runs)) no('needs "runs": yes, starts, partly or no');
  if (mod.runs !== 'no') for (const k of ['file', 'version', 'on', 'date']) if (!mod[k]) no('needs', `"${k}"`);
  if (mod.runs === 'yes' && !mod.text && !mod.tour && !mod.lib) no('works, so it needs "text" or "tour": what was done with it?');
  if (mod.runs !== 'no' && mod.versions) no('has "versions", which is only for "no"');
  if ((mod.runs === 'partly') !== !!mod.fails) no(mod.fails ? 'has "fails", so it is not "partly" yet' : 'is "partly", so it needs "fails"');
  if (mod.file && !['NeoForge', 'Fabric', 'both'].includes(mod.file)) no('has an unknown "file"');
  if (mod.on?.some(o => o !== 'server' && o !== 'game')) no('has an unknown place in "on"');
  if (mod.date && !day.test(mod.date)) no('needs its date as 2026-12-25');
  const needs = (mod.needs ?? []).map(n => typeof n === 'string' ? { name: n } : n);
  for (const u of [mod.link, mod.icon, ...needs.map(n => n.link)]) if (u && !web.test(u)) no('has a broken address:', u);
  for (const n of needs) if (!n.name) no('needs something without a name'); else if (!n.link && !data.mods.some(m => m.name === n.name)) no('needs', n.name, 'which is not in the list, so it needs a "link"');
  for (const n of [mod.name, ...(mod.also ?? [])]) { const k = String(n).toLowerCase(); if (seen.has(k)) no('is in the list twice as', n); seen.add(k); }
}

// Every file with the same "?v=", and every link to a place that is there
const versions = new Set(files.flatMap(f => [...text(f).matchAll(/\?v=(\d+)/g)].map(m => m[1])));
if (versions.size !== 1) bad('"?v=" differs:', [...versions].join(', '));
for (const f of files) for (const [, to] of text(f).matchAll(/(?:from |src=|href=)["'](\.{1,2}\/[^"'?]+\.(?:js|css))["']/g)) if (!name(f).endsWith('README.md')) bad(name(f), 'asks for', to, 'without "?v="');
const ids = f => new Set([...text(f).matchAll(/ id="([^"]+)"/g)].map(m => m[1])), pages = files.filter(f => f.endsWith('.html'));
for (const f of pages) for (const [, to] of text(f).matchAll(/(?:href|src|action)="([^"]*)"/g)) {
  if (/^(https?:|mailto:)/.test(to) || !to) continue;
  const [path, id] = to.split('#'), clean = path.split('?')[0], target = clean ? join(dirname(f), clean, clean.endsWith('/') ? 'index.html' : '') : f;
  if (!existsSync(target)) bad(name(f), 'links to', to, 'which is not there'); else if (id && target.endsWith('.html') && !ids(target).has(id)) bad(name(f), 'links to', to, 'but there is no such part');
}
const wiki = text(join(here, 'wiki/index.html')), list = wiki.slice(wiki.indexOf('id="groups"'), wiki.indexOf('</nav>', wiki.indexOf('id="groups"')));
for (const [, id] of wiki.matchAll(/<article [^>]*id="([^"]+)"/g)) if (!list.includes(`href="#${id}"`)) bad('wiki: no link in the list to the article', id);

const count = r => data.mods.filter(m => m.runs === r).length;
console.log(wrong.length ? wrong.join('\n') : `All good. ${data.mods.length} mods: ${count('yes')} work, ${count('starts')} start, ${count('partly')} partly, ${count('no')} to leave out. "?v=${[...versions][0]}".`);
process.exitCode = wrong.length ? 1 : 0;
