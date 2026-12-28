# Vilt's website

The pages of <https://eladbg-code.github.io/Vilt/>. They are plain HTML, CSS and JavaScript, with nothing to build. GitHub shows this folder as it is on `main`, about a minute after a push.

| File | What it is |
| --- | --- |
| `index.html` | The main page |
| `mods/index.html`, `mods/mods.json` | The search over mods that were tried, and its list |
| `wiki/index.html` | The wiki, all of its articles in one file |
| `css/site.css` | The look of all pages |
| `js/scene.js` | The cube behind them, in WebGL 2 |
| `js/page.js` | What all pages share: the cube, the motion button, the light on the glass, the copy buttons |
| `js/site.js`, `js/mods.js`, `js/wiki.js` | One script for each page |
| `js/find.js` | Matches what was typed with a name, typing mistakes included |
| `check.mjs` | Looks for mistakes in all of this |

To see it on your computer, run `python3 -m http.server` in this folder and open <http://localhost:8000>.

## After each change

1. If a file in `css` or `js` changed, raise every `?v=` by one. Browsers keep a file for ten minutes, and the number makes them take the new one: `node docs/check.mjs --raise`.
2. Run `node docs/check.mjs`. It needs no packages.

## Add a mod to the list

Add a line to `mods/mods.json`. The mods that most people look for stand first: where two fit what was typed equally well, the list's own order decides.

```json
{"name": "Create", "id": "create", "runs": "yes", "file": "NeoForge", "version": "6.0.10", "on": ["server", "game"], "needs": ["Flywheel for Fabric"], "text": "Casings, copycats and a motor were used.", "tour": {"blocks": 570, "screens": 24, "items": 700}, "date": "2026-12-28", "link": "https://modrinth.com/mod/create"}
```

| Field | What goes in |
| --- | --- |
| `name` | The mod's name |
| `also` | Other names people type, such as `["AE2"]` |
| `id` | The mod's own id, as it stands in logs and in `kilt_overrides.json` |
| `runs` | `yes`: what it adds was tried in a world, and nothing wrong was seen. `starts`: a world opens with it, and nobody tried yet what it does there. `partly`: it runs, and `fails` says what goes wrong. `no`: Vilt does not start beside it |
| `lib` | `true` for a library, which only other mods need. It is `yes` when a mod that needs it is |
| `file` | The file to take: `NeoForge`, `Fabric` or `both` |
| `version` | The version that was tried |
| `versions` | Only with `no`, when it is about some versions: `before 0.4.0` |
| `on` | Where it ran: `server`, `game` |
| `beside` | Large mods that ran together with it |
| `needs` | Other mods it needs in the folder: the name of another line here, or `{"name": "…", "version": "…", "link": "https://…"}` |
| `fails` | What goes wrong, one sentence each |
| `text` | What was done with it |
| `tour` | How much of what it adds was gone through one by one: `blocks` placed, `screens` opened, `items` drawn, `creatures` summoned, `structures` built, `biomes` visited |
| `settings` | `true` if its settings screen opened |
| `same` | `true` if what it adds on a server was compared with a real NeoForge server, and nothing differed |
| `date` | The day it was tried, as `2026-12-28`. The page shows 28/12/2026 |
| `link`, `icon` | Its page, and a picture of it. `node docs/check.mjs --fill` finds the icon of a mod that links to Modrinth |

`yes` and `partly` are for mods that were really used, in the game or on a server. That a mod loads is `starts`, and that its files look right is nothing yet. When Vilt's code on `main` changes, set `vilt` at the top to the commit the list was tried with.

The icons stay on Modrinth, and none of them is copied into the repository.

## Keep it smooth

The list is long and gets longer, so nothing may touch all of its rows while a visitor scrolls, points or types.

- The list comes in batches of 12 rows. A batch is made when it is one window away, and it keeps the place of its rows until then. What is inside a row is made when the row is opened. The search and the counts always cover every mod.
- Don't set a CSS variable on `:root`, or on anything that holds many elements, while the page is scrolled or the pointer moves. Every element inside is worked out anew each time. That is why the list's glass is an empty pane behind the rows.
- The stepped corners in `css/site.css` are written out in numbers, because a shape made of variables is slow to work out.
- A machine that can't keep up gets fewer pixels for the cube first, then glass without the blur (`.slow`), and at last a cube that stands still.

## Add an article to the wiki

Add an `<article>` with an `id` to `wiki/index.html`, and a link to it in the list at the top.

- `data-cube` is what the cube does behind it: 0 open, 1 many blocks, some of them glass, 2 blocks that get new faces, 3 coming together, 4 or 6 whole.
- `data-also` is for the search. It holds words that people type and the article does not say, such as `crash` for "The game does not start".
