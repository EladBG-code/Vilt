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

Add an entry to `mods/mods.json`. The order does not matter.

```json
{
  "name": "Create",
  "runs": "yes",
  "file": "NeoForge",
  "version": "6.0.10",
  "on": ["server", "game"],
  "beside": ["Sodium"],
  "needs": [{"name": "Flywheel for Fabric", "version": "1.0.6", "link": "https://…"}],
  "text": "Glass, casings and a motor were placed, and they look right.",
  "date": "2026-12-25",
  "link": "https://modrinth.com/mod/create"
}
```

| Field | What goes in |
| --- | --- |
| `name` | The mod's name |
| `also` | Other names people type, such as `["AE2"]` |
| `runs` | `yes`: it was started with Vilt and used, and nothing wrong was seen. `partly`: it starts, and `fails` says what goes wrong. `no`: Vilt does not start beside it |
| `file` | The file to take: `NeoForge`, `Fabric` or `both` |
| `version` | The version that was tried |
| `versions` | Only with `no`, when it is about some versions: `before 0.4.0` |
| `on` | Where it ran: `server`, `game` |
| `beside` | Large mods that ran together with it |
| `needs` | Other mods it needs in the folder. `version` and `link` can be left out |
| `fails` | What goes wrong, one sentence each |
| `text` | What was done with it |
| `date` | The day it was tried, as `2026-12-25`. The page shows 25/12/2026 |
| `link`, `icon` | Its page, and a picture of it. `node docs/check.mjs --fill` finds the icon of a mod that links to Modrinth |

`yes` and `partly` are for mods that really ran in the game or on a server. That a mod loads, or that its files look right, is not enough. When Vilt's code on `main` changes, set `vilt` at the top to the commit the list was tried with.

The icons stay on Modrinth, and none of them is copied into the repository.

## Add an article to the wiki

Add an `<article>` with an `id` to `wiki/index.html`, and a link to it in the list at the top.

- `data-cube` is what the cube does behind it: 0 open, 1 many blocks, some of them glass, 2 blocks that get new faces, 3 coming together, 4 or 6 whole.
- `data-also` is for the search. It holds words that people type and the article does not say, such as `crash` for "The game does not start".
