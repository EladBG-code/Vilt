// The cube from Vilt's logo, in WebGL 2. One cube mesh, drawn once per piece.
// The page scrolls through "states"; every piece moves from its place in one to its place in the next.

// The weave of the logo, 16 x 16 cells a face: 2 light, 1 middle, 0 dark.
export const TOP = '1100210011002100 2100110021001100 2211222122122211 2212221122112221 1200110012001100 1100210011002100 2221221222112211 2211221122212211 1100120011001200 1200110021001100 2211222122122211 2212221122112221 2100110012001100 1100120011001200 2221221222112211 2211221122212212';
const SIDE = '2122122211221122 1122112221221222 0021001100210011 0011002100110012 1222112211222122 1122212212221122 0011001200110021 0021001100210011 1122122211221122 1122112221221222 0012001100120011 0011002100110021 1222112211222122 1122212212221122 0011001200110012 0012001100120011';

const HEAD = `#version 300 es
precision highp float;
uniform mat4 uProj; uniform float uDist, uTime, uDpr; uniform vec2 uView;
float hash(vec2 p){ p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
`;

const BLOCK_VS = HEAD + `
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNormal; layout(location=2) in vec2 aUv;
layout(location=3) in vec3 iPos; layout(location=4) in vec4 iQuat; layout(location=5) in vec4 iHome; layout(location=6) in vec4 iLook;
out vec3 vWorld, vNormal, vLocal, vLocalN; out vec2 vUv; flat out vec4 vHome, vLook; flat out float vInside, vScale;
uniform float uScaleAll;
vec3 turn(vec4 q, vec3 v){ return v + 2. * cross(q.xyz, cross(q.xyz, v) + q.w * v); }
void main(){
  vInside = gl_VertexID < 36 ? 1. : 0.;           // the first six faces are the block seen from inside
  float s = iLook.w; vScale = s;
  vWorld = iPos + turn(iQuat, aPos * s); vNormal = turn(iQuat, aNormal);
  vLocal = aPos; vLocalN = aNormal; vUv = aUv; vHome = iHome; vLook = iLook;
  gl_Position = uProj * vec4(vWorld - vec3(0., 0., uDist), 1.);
}`;

const BLOCK_FS = HEAD + `
in vec3 vWorld, vNormal, vLocal, vLocalN; in vec2 vUv; flat in vec4 vHome, vLook; flat in float vInside, vScale;
uniform sampler2D uWeave; uniform vec3 uCore; uniform float uCoreLight, uScan, uScanOn, uCube;
out vec4 outColor;
const vec3 LIGHT = vec3(.663,.439,1.), MID = vec3(.569,.275,1.), DARK = vec3(.502,.204,.941), LINE = vec3(.416,.133,.839), PALE = vec3(.925,.839,1.);
vec3 around(vec3 d){                               // what a shiny face reflects: a dark violet room with three lamps
  vec3 c = mix(vec3(.07,.02,.17), vec3(.34,.14,.72), smoothstep(-.6, 1., d.y));
  c += vec3(1.,.95,1.) * smoothstep(.86, .97, dot(d, normalize(vec3(-.55,.75,.5))));
  c += vec3(.72,.45,1.) * .9 * smoothstep(.7, .98, dot(d, normalize(vec3(.9,.15,.45))));
  c += vec3(.5,.25,1.) * .7 * smoothstep(.75, 1., dot(d, normalize(vec3(-.2,-.9,.3))));
  return c;
}
void main(){
  float weave = vLook.x, heat = vLook.y, alpha = vLook.z, size = vHome.w;
  bool crumb = size < .4;
  vec3 at = (vHome.xyz + vLocal * size) * .5 + .5;  // where this point sits in the whole cube, 0 to 1
  vec3 an = abs(vLocalN);
  float depth = dot(at, an);
  bool cut = !crumb && depth > .01 && depth < .99;  // a face that is hidden when the cube is whole
  vec2 cellUv = an.y > .5 ? vec2(at.x, at.z) : an.x > .5 ? vec2(1. - at.z, 1. - at.y) : vec2(at.x, 1. - at.y);
  vec2 cell = crumb ? floor(vUv * 4.) + floor(vHome.xy * 7.) : floor(cellUv * 16.);
  float shade = texelFetch(uWeave, ivec2(mod(cell, 16.)) + ivec2(0, an.y > .5 ? 0 : 16), 0).r * 255.;

  vec3 n = normalize(vNormal) * (vInside > .5 ? -1. : 1.);
  vec3 eye = normalize(vec3(0., 0., uDist) - vWorld);
  float facing = abs(dot(n, eye)), rim = pow(1. - facing, 3.);
  vec3 env = around(reflect(-eye, n));

  vec2 e = min(vUv, 1. - vUv) * vScale; float edge = min(e.x, e.y);
  float px = fwidth(vUv.x) * vScale + fwidth(vUv.y) * vScale;
  float line = 1. - smoothstep(.012, .012 + px, edge);
  float glowLine = exp(-edge * 16.);

  // Woven
  vec3 cloth = shade > 1.5 ? LIGHT : shade > .5 ? MID : DARK;
  if (cut) {                                        // in the cube these faces glow, in the folder they are cloth too
    vec3 plain = cloth; float r = length(at - .5) * 1.45;
    cloth = mix(vec3(1.), PALE, smoothstep(0., .22, r));
    cloth = mix(cloth, vec3(.77,.545,1.), smoothstep(.2, .5, r));
    cloth = mix(cloth, vec3(.5,.22,.98), smoothstep(.45, .85, r));
    cloth = mix(cloth, vec3(.42,.16,.88), smoothstep(.85, 1.2, r));
    cloth = mix(plain, cloth, uCube);
  }
  float sun = .5 + .5 * dot(n, normalize(vec3(-.35, .85, .45)));
  vec3 woven = cloth * mix(.68 + .44 * sun, cut ? .9 + .12 * sun : .68 + .44 * sun, uCube);
  vec3 toCore = uCore - vWorld; float cd = length(toCore);
  woven += vec3(.78,.5,1.) * uCoreLight * max(dot(n, toCore / cd), 0.) / (1. + cd * cd * 1.6) * (cut ? .35 : 1.1);
  woven += env * vec3(.7, .5, 1.) * (.03 + .4 * rim);
  woven = mix(woven, LINE * (cut ? 1.15 : .8), line * .9);

  // Glass: a mod that is not woven yet
  vec3 glass = env * (.5 + 1.1 * rim) + mix(vec3(.34,.14,.8), vec3(.72,.5,1.), vUv.y) * .7;
  glass += PALE * (line * .85 + glowLine * .22);
  float clear = clamp(.24 + .24 * vUv.y + rim * .75 + line * .7 + glowLine * .3 + dot(env, vec3(.33)) * .3, 0., 1.);
  if (vInside > .5) { glass *= .55; clear *= .6; }

  // Cells turn from glass to cloth one by one, and shine as they do
  float turnAt = hash(cell + floor(vLocalN.xy * 3. + 5.) * 17. + vHome.xy * 3.1);
  float on = smoothstep(turnAt * .9, turnAt * .9 + .02, weave - .001);
  float fresh = on * (1. - smoothstep(turnAt * .9 + .02, turnAt * .9 + .12, weave)) * step(weave, .999);
  vec3 c = mix(glass, woven, on); float a = mix(clear, 1., on);
  if (vInside > .5) a *= 1. - on * .999;
  c += vec3(.8,.62,1.) * fresh * .75; a = max(a, fresh);

  c += vec3(.74,.5,1.) * heat * (glowLine * 1.1 + line * .5 + .07); a = min(1., a + heat * glowLine * .6);
  float beam = exp(-abs(vWorld.x - uScan) * 7.) * uScanOn;
  c += vec3(.8,.6,1.) * beam * .8; a = min(1., a + beam * .3);
  outColor = vec4(c, a * alpha);
}`;

const SKY_FS = HEAD + `
uniform vec2 uAt; uniform float uAura, uSize, uScanX, uScanOn, uDim; out vec4 outColor;
float noise(vec2 p){ vec2 i = floor(p), f = fract(p); f = f*f*(3.-2.*f);
  return mix(mix(hash(i), hash(i+vec2(1,0)), f.x), mix(hash(i+vec2(0,1)), hash(i+vec2(1,1)), f.x), f.y); }
void main(){
  vec2 uv = gl_FragCoord.xy / uView; float ratio = uView.x / uView.y;
  vec2 p = (uv - .5) * vec2(ratio, 1.) * 2.;
  vec3 c = mix(vec3(.028,.008,.075), vec3(.075,.026,.17), smoothstep(0., 1., uv.y));
  vec2 d = p - uAt; float r = length(d) / uSize;
  float cloud = noise(p * 1.4 + vec2(uTime * .018, 3.)) * .65 + noise(p * 3.1 - vec2(uTime * .03, 0.)) * .35;
  c += vec3(.30,.10,.66) * exp(-r * r * 1.1) * (.55 + .75 * cloud) * uAura;
  c += vec3(.16,.05,.38) * smoothstep(.45, .95, cloud) * .45;
  c += vec3(.5,.28,.95) * uScanOn * (exp(-abs(p.x - uScanX) * 26.) * .28 + exp(-abs(p.x - uScanX) * 300.) * .5) * smoothstep(1., .3, abs(p.y - uAt.y));
  c *= uDim;
  outColor = vec4(c + (hash(gl_FragCoord.xy + fract(uTime)) - .5) / 160., 1.);   // the noise keeps the dark from showing bands
}`;

const QUAD_VS = `#version 300 es
layout(location=0) in vec2 aPos; void main(){ gl_Position = vec4(aPos, 0., 1.); }`;

// Soft round lights: one behind every piece, one in the middle of the cube
const LIGHT_VS = HEAD + `
layout(location=0) in vec2 aPos; layout(location=1) in vec4 iAt; layout(location=2) in float iPower;
out vec2 vP; out float vPower;
void main(){ vP = aPos; vPower = iPower; gl_Position = uProj * vec4(iAt.xyz + vec3(aPos * iAt.w, 0.) - vec3(0., 0., uDist), 1.); }`;
const LIGHT_FS = HEAD + `
in vec2 vP; in float vPower; uniform float uWhite; out vec4 outColor;
void main(){ float r = length(vP); if (r > 1.) discard; float f = 1. - r; f *= f;
  vec3 c = mix(vec3(.52,.2,1.), vec3(1.,.93,1.), uWhite * smoothstep(.35, 1., f));
  outColor = vec4(c * f * vPower, 1.); }`;

// The four pointed stars of the logo, and plain dots far away
const STAR_VS = HEAD + `
layout(location=0) in vec4 aStar; layout(location=1) in float aKind;
uniform float uScroll, uRush; out float vKind, vShine;
void main(){
  vec3 p = aStar.xyz; float near = (p.z + 26.) / 30.;
  float tall = 15.; p.y = mod(p.y + uScroll * (.35 + near * 1.3) + tall, tall * 2.) - tall;
  p.z += uRush * 14.;
  vKind = aKind; float tw = .5 + .5 * sin(uTime * (.6 + aStar.w * 1.3) + aStar.w * 40.);
  vShine = aKind > .5 ? .3 + .7 * tw : .35 + .65 * tw;
  gl_Position = uProj * vec4(p - vec3(0., 0., uDist), 1.);
  gl_PointSize = (aKind > .5 ? (aStar.w > .8 ? 1500. : 620.) * (.35 + .65 * tw) : 30. + 40. * aStar.w) / gl_Position.w * uView.y / 900.;
}`;
const STAR_FS = HEAD + `
in float vKind, vShine; out vec4 outColor;
void main(){ vec2 p = abs(gl_PointCoord * 2. - 1.); float r = length(p);
  if (vKind < .5) { outColor = vec4(vec3(.8,.66,1.) * smoothstep(1., .1, r) * vShine, 1.); return; }
  float star = smoothstep(1., .0, pow(p.x, .5) + pow(p.y, .5));
  vec3 glow = vec3(.5,.2,1.) * pow(max(1. - r, 0.), 2.6) * .55;
  vec3 c = mix(glow, mix(vec3(.5,.2,1.), vec3(.82,.64,1.), smoothstep(.1, .7, star)), smoothstep(0., .12, star));
  outColor = vec4(c * vShine, 1.); }`;

// --- small maths ---
const mulQ = (a, b) => [a[3]*b[0]+a[0]*b[3]+a[1]*b[2]-a[2]*b[1], a[3]*b[1]-a[0]*b[2]+a[1]*b[3]+a[2]*b[0], a[3]*b[2]+a[0]*b[1]-a[1]*b[0]+a[2]*b[3], a[3]*b[3]-a[0]*b[0]-a[1]*b[1]-a[2]*b[2]];
const axis = (x, y, z, a) => { const l = Math.hypot(x, y, z) || 1, s = Math.sin(a / 2) / l; return [x*s, y*s, z*s, Math.cos(a / 2)]; };
const turn = (q, v) => { const [x,y,z,w] = q, cx = y*v[2]-z*v[1]+w*v[0], cy = z*v[0]-x*v[2]+w*v[1], cz = x*v[1]-y*v[0]+w*v[2]; return [v[0]+2*(y*cz-z*cy), v[1]+2*(z*cx-x*cz), v[2]+2*(x*cy-y*cx)]; };
const mix = (a, b, t) => a + (b - a) * t;
const mixQ = (a, b, t) => { const s = a[0]*b[0]+a[1]*b[1]+a[2]*b[2]+a[3]*b[3] < 0 ? -1 : 1, q = a.map((v, i) => mix(v, b[i] * s, t)), l = Math.hypot(...q); return q.map(v => v / l); };
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
const smooth = (a, b, v) => { const t = clamp((v - a) / (b - a)); return t * t * (3 - 2 * t); };
const random = seed => () => ((seed = Math.imul(seed ^ (seed >>> 15), 1 | seed) + 0x6D2B79F5 | 0, ((seed ^ (seed >>> 14)) >>> 0) / 4294967296));

// --- the pieces ---
function makePieces() {
  const rnd = random(20261225), list = [];
  const way = () => [rnd() - .5, rnd() - .5, rnd() - .5];
  for (const x of [-1, 1]) for (const y of [-1, 1]) for (const z of [-1, 1]) {
    if (x === 1 && y === 1 && z === -1) {          // the corner that has come apart, as in the logo
      for (const a of [-1, 1]) for (const b of [-1, 1]) for (const c of [-1, 1])
        list.push({ home: [.5 + a*.25, .5 + b*.25, -.5 + c*.25], size: .5, push: .5 + rnd() * .5, spin: way(), lean: .5 + rnd() * .7 });
    } else list.push({ home: [x*.5, y*.5, z*.5], size: 1, push: .3 + rnd() * .12, spin: way(), lean: .05 + rnd() * .1 });
  }
  const main = list.length;                         // 15
  for (let i = 0; i < 16; i++) {
    const a = i / 16 * Math.PI * 2 + rnd() * .3, r = 2 + rnd() * .8;
    list.push({ home: [Math.cos(a) * r, Math.sin(a) * r * .95, (rnd() - .5) * 1.8], size: .2 + rnd() * .1, push: 0, spin: way(), lean: rnd() * 6, crumb: true });
  }
  // Which of the 15 stand for NeoForge mods, and where each stands in the folder
  const order = [...Array(main).keys()].sort((a, b) => (a * 7 % main) - (b * 7 % main));
  const neo = [1, 3, 5, 9, 11, 13];
  list.forEach((p, i) => {
    p.phase = rnd() * 6.28; p.late = rnd(); p.slot = i < main ? order.indexOf(i) : -1; p.neo = neo.indexOf(p.slot);
    p.off = [0, 0, 0]; p.vel = [0, 0, 0]; p.twist = 0; p.twistV = 0; p.from = way().map(v => v * 22);
  });
  return list;
}

// Where the cube stands in each state, as a share of the view, and how big it is. A page can bring its own.
const WIDE = [[.5, .02, .92], [.45, 0, .76], [.45, 0, .78], [.45, 0, 1], [.45, 0, 1.08], [.62, .1, 1.5], [0, .37, .78]];
const TALL = [[0, .42, .74], [0, .53, .72], [0, .48, .76], [0, .46, .74], [0, .46, .78], [.5, .35, 1.1], [0, .36, .72]];

// options: tall() says which of the two places to use, wide and high replace them, intro: false leaves out the flight at the start
export function startScene(canvas, options = {}) {
  const gl = canvas.getContext('webgl2', { alpha: false, antialias: true, powerPreference: 'high-performance' });
  if (!gl) return null;

  const program = (vs, fs) => {
    const p = gl.createProgram();
    for (const [type, src] of [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fs]]) {
      const s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s); gl.attachShader(p, s);
    }
    gl.linkProgram(p);
    if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p) || gl.getShaderInfoLog(gl.getAttachedShaders(p)[1]));
    const at = {}, n = gl.getProgramParameter(p, gl.ACTIVE_UNIFORMS);
    for (let i = 0; i < n; i++) { const u = gl.getActiveUniform(p, i); at[u.name] = gl.getUniformLocation(p, u.name); }
    return { p, at };
  };
  const buffer = (data, use = gl.STATIC_DRAW) => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, data, use); return b; };
  const attribute = (i, n, stride, offset, each = 0) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, n, gl.FLOAT, false, stride * 4, offset * 4); gl.vertexAttribDivisor(i, each); };
  const layout = fn => { const v = gl.createVertexArray(); gl.bindVertexArray(v); fn(); gl.bindVertexArray(null); return v; };

  let sky, block, light, star;
  try { sky = program(QUAD_VS, SKY_FS); block = program(BLOCK_VS, BLOCK_FS); light = program(LIGHT_VS, LIGHT_FS); star = program(STAR_VS, STAR_FS); }
  catch (e) { console.error(e); return null; }

  // Mesh: six faces seen from inside, then six from outside, so glass is drawn back to front
  const mesh = [];
  for (const inside of [true, false]) for (const [n, u, v] of [[[1,0,0],[0,0,-1],[0,1,0]], [[-1,0,0],[0,0,1],[0,1,0]], [[0,1,0],[1,0,0],[0,0,-1]], [[0,-1,0],[1,0,0],[0,0,1]], [[0,0,1],[1,0,0],[0,1,0]], [[0,0,-1],[-1,0,0],[0,1,0]]]) {
    const corners = [[0,0],[1,0],[1,1],[0,0],[1,1],[0,1]]; if (inside) corners.reverse();
    for (const [a, b] of corners) mesh.push(...n.map((c, i) => c * .5 + u[i] * (a - .5) + v[i] * (b - .5)), ...n, a, b);
  }
  const pieces = makePieces(), COUNT = pieces.length, STRIDE = 15;
  const blockData = new Float32Array(COUNT * STRIDE), lightData = new Float32Array((COUNT + 1) * 5);
  const meshBuffer = buffer(new Float32Array(mesh)), quadBuffer = buffer(new Float32Array([-1,-1, 1,-1, -1,1, 1,1]));
  const [backBuffer, frontBuffer] = [0, 1].map(() => buffer(blockData, gl.DYNAMIC_DRAW)), [lightBuffer, coreBuffer] = [0, 1].map(() => buffer(lightData, gl.DYNAMIC_DRAW));
  const [backLayout, frontLayout] = [backBuffer, frontBuffer].map(b => layout(() => {
    gl.bindBuffer(gl.ARRAY_BUFFER, meshBuffer); attribute(0, 3, 8, 0); attribute(1, 3, 8, 3); attribute(2, 2, 8, 6);
    gl.bindBuffer(gl.ARRAY_BUFFER, b); attribute(3, 3, STRIDE, 0, 1); attribute(4, 4, STRIDE, 3, 1); attribute(5, 4, STRIDE, 7, 1); attribute(6, 4, STRIDE, 11, 1);
  }));
  const quadLayout = layout(() => { gl.bindBuffer(gl.ARRAY_BUFFER, quadBuffer); attribute(0, 2, 2, 0); });
  const [lightLayout, coreLayout] = [lightBuffer, coreBuffer].map(b => layout(() => {
    gl.bindBuffer(gl.ARRAY_BUFFER, quadBuffer); attribute(0, 2, 2, 0);
    gl.bindBuffer(gl.ARRAY_BUFFER, b); attribute(1, 4, 5, 0, 1); attribute(2, 1, 5, 4, 1);
  }));
  const rnd = random(77), stars = [], STARS = 420;
  for (let i = 0; i < STARS; i++) { const big = i < 46, z = big ? -13 + rnd() * 12 : -26 + rnd() * 20; stars.push((rnd() - .5) * 44, (rnd() - .5) * 30, z, rnd(), big ? 1 : 0); }
  const starBuffer = buffer(new Float32Array(stars));
  const starLayout = layout(() => { gl.bindBuffer(gl.ARRAY_BUFFER, starBuffer); attribute(0, 4, 5, 0); attribute(1, 1, 5, 4); });

  const cells = new Uint8Array((TOP + SIDE).replace(/ /g, '').split('').map(Number));
  gl.bindTexture(gl.TEXTURE_2D, gl.createTexture()); gl.pixelStorei(gl.UNPACK_ALIGNMENT, 1);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.R8, 16, 32, 0, gl.RED, gl.UNSIGNED_BYTE, cells);
  for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.NEAREST);

  const DIST = 13, FOV = .52;
  let W = 1, H = 1, dpr = 1, limit = 2, viewW = 1, viewH = 1, unit = 1, tall = false, places, proj;
  function resize() {
    const w = canvas.clientWidth, h = canvas.clientHeight;
    dpr = Math.min(devicePixelRatio || 1, limit);
    canvas.width = W = Math.round(w * dpr); canvas.height = H = Math.round(h * dpr);
    const f = 1 / Math.tan(FOV / 2), near = 1, far = 60;
    proj = new Float32Array([f / (W / H), 0, 0, 0, 0, f, 0, 0, 0, 0, (far + near) / (near - far), -1, 0, 0, 2 * far * near / (near - far), 0]);
    viewH = 2 * DIST * Math.tan(FOV / 2); viewW = viewH * W / H;
    tall = !!options.tall?.(); places = tall ? options.high ?? TALL : options.wide ?? WIDE;
    unit = (tall ? Math.min(viewH * .7, viewW * 1.25) : Math.min(viewH, viewW * .72)) * .168;
  }

  let state = 0, goal = 0, time = 0, last = 0, moving = true, running = true, frame = 0, slow = 0, late = 0, scroll = 0, intro = options.intro === false ? 1 : 0, burst = 0;
  const mouse = { x: 0, y: 0, sx: 0, sy: 0, here: false };
  // show() goes straight to a state: "was" is how things looked when it was called, "swap" how far they are from there.
  // glass 1 turns the whole cube to glass and .5 half of its cells, apart 1 throws its pieces further out
  let swap = 1, was = null, is = null, glass = 0, apart = 0, want = { glass: 0, apart: 0 }, flash = false;

  // Place, turn and size of piece p in state k
  function pose(k, p, t) {
    const [px, py, ps] = places[k], g = unit * ps, cx = px * viewW / 2, cy = py * viewH / 2;
    const lookX = mouse.sx * .16, lookY = mouse.sy * .12;
    const bob = Math.sin(t * .8 + p.phase), base = mulQ(axis(1, 0, 0, .56 - lookY), axis(0, 1, 0, -Math.PI / 4 + lookX));
    if (k === 1 || k === 2) {
      if (p.crumb) { const h = p.home; return { pos: [cx + h[0] * g * 1.5, cy + h[1] * g * 1.2, -3 + h[2]], quat: axis(...p.spin, p.lean + t * .25), size: p.size * g * .7, alpha: .8 }; }
      const q = mulQ(base, axis(0, 1, 0, Math.sin(t * .4 + p.phase) * .12));
      const picked = p.neo >= 0;
      if (k === 1) {
        const col = p.slot % 5 - 2, row = Math.floor(p.slot / 5) - 1;
        return { pos: [cx + col * g * (tall ? 1.18 : 1.24), cy - row * g * 1.45 + bob * g * .05, picked ? .3 : -.3], quat: q, size: g * .74, alpha: picked ? 1 : .8 };
      }
      if (picked) { const col = p.neo % 3 - 1, row = Math.floor(p.neo / 3) - .5; return { pos: [cx + col * g * 1.85, cy - row * g * 2 + bob * g * .06, 1], quat: q, size: g * 1.08, alpha: 1 }; }
      const a = p.slot * 2.4; return { pos: [cx + Math.cos(a) * g * 3.3, cy + Math.sin(a) * g * 2.5, -5], quat: q, size: g * .6, alpha: .35 };
    }
    const open = [1, 0, 0, .3, .02, .3, .0][k], breathe = k === 4 ? .5 + .5 * Math.sin(t * 1.3) : 0;
    const yaw = k === 0 ? Math.sin(t * .22) * .22 : k >= 4 ? t * .22 : Math.sin(t * .3) * .1;
    const q = mulQ(base, axis(0, 1, 0, yaw));
    let h, lean;
    if (p.crumb) { const o = k === 0 ? 1 : k === 6 ? 1.12 : 1.25; h = p.home.map((v, i) => v * o + (i === 1 ? bob * .08 : 0)); lean = axis(...p.spin, p.lean + t * .3); }
    else {
      const away = 1 + p.push * 2 * open * (k === 0 ? .72 : 1) * (1 + apart * 1.1) + breathe * .035;
      h = p.home.map((v, i) => v * away + (i === 1 ? bob * .05 * open : 0));
      if (k === 0 && p.size < 1) h = [h[0] + .16, h[1] + .14, h[2] - .16];
      lean = axis(...p.spin, k === 3 ? (.28 + p.lean * .5) * (.8 + .2 * bob) : p.lean * open + bob * .03 * open);
    }
    const v = turn(q, h.map(c => c * g));
    return { pos: [v[0] + cx, v[1] + cy, v[2]], quat: mulQ(q, lean), size: p.size * g, alpha: 1 };
  }

  function draw(now) {
    const dt = clamp((now - last) / 1000 || .016, 0, .05); last = now;   // the first frame's time can lie before the wake
    if (moving) time += dt;
    state = moving ? mix(state, goal, 1 - Math.exp(-dt * 7)) : goal;
    if (Math.abs(state - goal) < .0005) state = goal;
    intro = moving ? Math.min(1, intro + dt / 2.1) : 1;
    burst = Math.max(0, burst - dt * 1.4);
    swap = moving ? Math.min(1, swap + dt / .95) : 1;
    const closer = moving ? 1 - Math.exp(-dt * 3.2) : 1; glass = mix(glass, want.glass, closer); apart = mix(apart, want.apart, closer);
    if (flash && swap === 1) { burst = .7; flash = false; }
    mouse.sx = moving ? mix(mouse.sx, mouse.x, 1 - Math.exp(-dt * 4)) : 0; mouse.sy = moving ? mix(mouse.sy, mouse.y, 1 - Math.exp(-dt * 4)) : 0;

    const a = clamp(Math.floor(state), 0, 5), part = state - a;
    const near1 = clamp(1 - Math.abs(state - 1) * 2.2);
    const ga = places[a], gb = places[a + 1], ease = smooth(.12, .88, part);
    is = { cx: mix(ga[0], gb[0], ease), cy: mix(ga[1], gb[1], ease), g: unit * mix(ga[2], gb[2], ease), near3: clamp(1 - Math.abs(state - 3) * 1.6), whole: smooth(3.5, 4, state),
      isCube: 1 - smooth(.15, .7, state) + smooth(2.3, 2.9, state) };       // 1 while the pieces form the cube
    if (swap < 1) for (const k in is) is[k] = mix(was[k], is[k], smooth(0, 1, swap));
    const { cx, cy, g, isCube, near3, whole } = is, core = [cx * viewW / 2, cy * viewH / 2, 0];
    const scanAt = ((time * .3) % 1.35) / 1.35 * 2 - 1, scan = core[0] + scanAt * g * 4;
    const px = mouse.x * viewW / 2, py = mouse.y * viewH / 2;

    const sorted = pieces.map((p, i) => {
      const t0 = clamp((part - .08 - p.late * .22) / .62), t = t0 * t0 * (3 - 2 * t0);
      const A = pose(a, p, time), B = t > 0 ? pose(a + 1, p, time) : A;
      let pos = A.pos.map((v, j) => mix(v, B.pos[j], t)), quat = mixQ(A.quat, B.quat, t), size = mix(A.size, B.size, t);
      const arc = Math.sin(t * Math.PI); pos[2] += arc * (p.late - .3) * 2.2;
      const u = smooth(0, 1, (swap - p.late * .3) / .7);
      if (u < 1) { pos = pos.map((v, j) => mix(p.was.pos[j], v, u)); quat = mixQ(p.was.quat, quat, u); size = mix(p.was.size, size, u); pos[2] += Math.sin(u * Math.PI) * (p.late - .2) * 1.6; }
      p.is = { pos: pos.slice(), quat, size };
      const come = 1 - Math.pow(1 - clamp((intro - p.late * .3) / .7), 4);
      if (come < 1) { pos[0] += p.from[0] * (1 - come); pos[1] += p.from[1] * (1 - come); pos[2] -= Math.abs(p.from[2]) * 2.4 * (1 - come); quat = mulQ(quat, axis(...p.spin, (1 - come) * 7)); }
      if (moving) {                                 // pushed by the pointer, pulled back by a spring
        if (mouse.here) { const dx = pos[0] - px, dy = pos[1] - py, d = Math.hypot(dx, dy), reach = g * 1.15; if (d < reach && d > .001) { const f = (1 - d / reach) * 9 * dt * (p.size < 1 ? 1.5 : .55); p.vel[0] += dx / d * f; p.vel[1] += dy / d * f; p.twistV += f * .5; } }
        for (let j = 0; j < 3; j++) { p.vel[j] += (-p.off[j] * 26 - p.vel[j] * 4.2) * dt; p.off[j] += p.vel[j] * dt; pos[j] += p.off[j]; }
        p.twistV += (-p.twist * 18 - p.twistV * 3.2) * dt; p.twist += p.twistV * dt; quat = mulQ(quat, axis(...p.spin, p.twist));
      }
      p.now = pos;
      let weave = 1, heat = 0;
      if (p.neo >= 0) {
        const step = p.neo * .06;
        weave = state < 1.5 ? 1 - smooth(.25 + step * .6, .62 + step * .6, state) : clamp((state - 1.6 - step) / .42);
        const seen = smooth(0, .12, scan - pos[0]) * (1 - smooth(.75, 1, scanAt)); heat = near1 * (.15 + .75 * seen);
      }
      if (!p.crumb) { heat += near3 * (.55 + .35 * Math.sin(time * 3 + p.phase)) + burst * .8; weave = Math.min(weave, 1 - clamp(glass * 1.3 - p.late * .3)); }
      return { p, pos, quat, size, alpha: mix(A.alpha, B.alpha, t) * clamp(come * 3), weave, heat };
    }).sort((m, n) => m.pos[2] - n.pos[2]);

    sorted.forEach((s, i) => {
      blockData.set([...s.pos, ...s.quat, ...s.p.home, s.p.size, s.weave, s.heat, s.alpha, s.size], i * STRIDE);
      lightData.set([...s.pos, s.size * (s.p.crumb ? 2.6 : 1.5), (s.p.crumb ? .3 : .13 + s.heat * .16) * s.alpha], i * 5);
    });
    const pulse = .5 + .5 * Math.sin(time * 1.3), power = isCube * (mix(.95, .62 + pulse * .16, whole) + burst * .8) * smooth(.45, 1, intro) * (1 - glass * .55) * (1 - apart * .45);
    lightData.set([...core, g * (2.5 + burst), power], COUNT * 5);

    gl.viewport(0, 0, W, H); gl.clear(gl.DEPTH_BUFFER_BIT);
    const use = pr => { gl.useProgram(pr.p); const u = pr.at; if (u.uProj) gl.uniformMatrix4fv(u.uProj, false, proj); if (u.uDist) gl.uniform1f(u.uDist, DIST); if (u.uTime) gl.uniform1f(u.uTime, time); if (u.uDpr) gl.uniform1f(u.uDpr, dpr); if (u.uView) gl.uniform2f(u.uView, W, H); return u; };
    let u = use(sky); gl.disable(gl.DEPTH_TEST); gl.disable(gl.BLEND); gl.disable(gl.CULL_FACE); gl.bindVertexArray(quadLayout);
    gl.uniform2f(u.uAt, cx * W / H, cy); gl.uniform1f(u.uAura, 1 + burst * .5); gl.uniform1f(u.uSize, g / viewH * 5.4);
    gl.uniform1f(u.uScanX, scan / viewH * 2); gl.uniform1f(u.uScanOn, near1 * (1 - smooth(.8, 1, Math.abs(scanAt)))); gl.uniform1f(u.uDim, 1); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);

    gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE);
    u = use(star); gl.bindVertexArray(starLayout); gl.uniform1f(u.uScroll, scroll); gl.uniform1f(u.uRush, Math.pow(1 - intro, 3)); gl.drawArrays(gl.POINTS, 0, STARS);
    gl.bindBuffer(gl.ARRAY_BUFFER, lightBuffer); gl.bufferSubData(gl.ARRAY_BUFFER, 0, lightData);
    u = use(light); gl.bindVertexArray(lightLayout); gl.uniform1f(u.uWhite, 0); gl.drawArraysInstanced(gl.TRIANGLE_STRIP, 0, 4, COUNT);

    // Blocks behind the middle of the cube, then the light in it, then the blocks in front
    const middle = sorted.findIndex(m => m.pos[2] > 0), split = middle < 0 ? COUNT : middle;
    const blocks = (from, count) => {
      if (!count) return;
      gl.enable(gl.DEPTH_TEST); gl.enable(gl.CULL_FACE); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
      const at = use(block); gl.bindVertexArray(from ? frontLayout : backLayout);
      gl.bindBuffer(gl.ARRAY_BUFFER, from ? frontBuffer : backBuffer); gl.bufferSubData(gl.ARRAY_BUFFER, 0, blockData, from * STRIDE, count * STRIDE);
      gl.uniform3f(at.uCore, ...core); gl.uniform1f(at.uCoreLight, power * 1.5); gl.uniform1f(at.uCube, clamp(isCube));
      gl.uniform1f(at.uScan, scan); gl.uniform1f(at.uScanOn, near1); gl.uniform1i(at.uWeave, 0);
      gl.drawArraysInstanced(gl.TRIANGLES, 0, 72, count);
    };
    blocks(0, split);
    gl.disable(gl.CULL_FACE); gl.disable(gl.DEPTH_TEST); gl.blendFunc(gl.ONE, gl.ONE);
    u = use(light); gl.bindVertexArray(coreLayout); gl.bindBuffer(gl.ARRAY_BUFFER, coreBuffer); gl.bufferSubData(gl.ARRAY_BUFFER, 0, lightData, COUNT * 5, 5);
    gl.uniform1f(u.uWhite, 1); gl.drawArraysInstanced(gl.TRIANGLE_STRIP, 0, 4, 1);
    blocks(split, COUNT - split);
    return dt;
  }

  function loop(now) {
    frame = 0; if (!running) return;
    const gap = Math.min(now - last, 400); draw(now);
    if (moving && gap > 26) { slow += gap; late++; } else if (late) { slow -= slow / late; late--; }   // each frame that comes in time makes up for a late one
    if (slow > 1300) {                              // a machine that can't keep up: fewer pixels first, and then the page is told how long a frame takes
      const usual = slow / late; slow = late = 0; if (dpr > 1) { limit = Math.max(1, dpr - .5); resize(); } else options.onSlow?.(usual);
    }
    if (moving || state !== goal || swap < 1) frame = requestAnimationFrame(loop);
  }
  const wake = () => { if (!frame && running) { last = performance.now() - 16; frame = requestAnimationFrame(loop); } };

  let size = [0, 0];
  new ResizeObserver(() => { const w = canvas.clientWidth, h = canvas.clientHeight; if (w === size[0] && h === size[1]) return; size = [w, h]; resize(); wake(); }).observe(canvas);
  document.addEventListener('visibilitychange', () => { running = !document.hidden; if (running) wake(); });
  canvas.addEventListener('webglcontextlost', e => { e.preventDefault(); running = false; options.onLost?.(); });
  resize(); wake();

  return {
    go(s, y) { goal = s; scroll = y; wake(); },
    // Straight to a state, without passing the ones between. A flash says that something came together
    show(s, more = {}) {
      if (s !== goal && moving && is) { was = is; pieces.forEach(p => { p.was = p.is; }); swap = 0; }
      state = goal = s; want = { glass: +(more.glass ?? 0), apart: +(more.apart ?? 0) }; flash = !!more.flash;
      wake();
    },
    scroll(y) { scroll = y; wake(); },
    move(on) { moving = on; if (!on) { intro = 1; pieces.forEach(p => { p.off.fill(0); p.vel.fill(0); p.twist = p.twistV = 0; }); } wake(); },
    point(x, y, here) { mouse.x = x; mouse.y = y; mouse.here = here; },
    // A press on the cube throws its pieces outwards; true when it hit
    press(x, y) {
      const px = x * viewW / 2, py = y * viewH / 2, [cx, cy, s] = places[Math.round(state)], c = [cx * viewW / 2, cy * viewH / 2];
      if (!moving || Math.hypot(px - c[0], py - c[1]) > unit * s * 2.3) return false;
      burst = 1;
      for (const p of pieces) { const d = [p.now[0] - px, p.now[1] - py, p.now[2] + .4], l = Math.hypot(...d) || 1, f = (p.crumb ? 9 : p.size < 1 ? 8 : 5) / (1 + l * .35); d.forEach((v, i) => { p.vel[i] += v / l * f; }); p.twistV += f * (.5 + p.late); }
      return true;
    },
  };
}
