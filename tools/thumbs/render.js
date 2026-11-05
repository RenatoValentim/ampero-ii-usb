// Renders one picture per effect model into app/src/main/assets/thumbs/<code hex>.png (then converted to webp).
// Our own artwork, generated from each model's name and the real-gear reference in alg.json.
// Usage (from the repo root): node tools/thumbs/render.js && python3 tools/thumbs/webp.py
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const ROOT = path.resolve(__dirname, '../..');
const MODULES = new Set(['DYN', 'FREQ', 'WAH', 'DRV', 'AMP', 'PRE AMP', 'CAB', 'IR', 'EQ', 'MOD', 'DLY', 'RVB', 'VOL', 'FX SND', 'FX RTN', 'FX LOOP']);
const SIZE = 200;
(async () => {
  const alg = JSON.parse(fs.readFileSync(path.join(ROOT, 'app/src/main/assets/alg.json'), 'utf8'));
  const models = alg.filter(a => MODULES.has(a.m)).map(a => ({ m: a.m, n: a.n, r: a.r || '', c: a.c }));
  const out = path.join(__dirname, 'out'); fs.mkdirSync(out, { recursive: true });
  const fontCss = ['Black Ops One:black-ops-one-latin-400-normal', 'Pacifico:pacifico-latin-400-normal', 'Righteous:righteous-latin-400-normal',
    'Bungee:bungee-latin-400-normal', 'Oswald:oswald-latin-600-normal:600', 'Roboto:roboto-latin-900-normal:900', 'Roboto:roboto-latin-400-normal:400']
    .map(s => { const [f, file, w] = s.split(':'); return `@font-face{font-family:'${f}';${w ? `font-weight:${w};` : ''}src:url(fonts/${file}.woff2)}` }).join('\n');
  const html = `<html><head><style>${fontCss} body{margin:0;background:transparent} .t{width:${SIZE}px;height:${SIZE}px;display:inline-block}</style></head>
<body><div id=g></div><script src="thumbs.js"></script><script>
const M=${JSON.stringify(models)};
for(const m of M){const d=document.createElement('div');d.className='t';d.id='m'+m.c;d.innerHTML=render(m).replace('width="84" height="84"','width="${SIZE}" height="${SIZE}"');g.appendChild(d)}
</script></body></html>`;
  const page_ = path.join(__dirname, '_page.html'); fs.writeFileSync(page_, html);
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 1200, height: 900 } });
  p.on('pageerror', e => { console.error(e.message); process.exit(1) });
  await p.goto('file://' + page_); await p.evaluate(() => document.fonts.ready); await p.waitForTimeout(1500);
  let userIrDone = false;
  for (const m of models) {
    const user = /^User IR/.test(m.n);
    if (user && userIrDone) continue;
    const file = user ? 'user_ir.png' : m.c.toString(16).padStart(8, '0') + '.png';
    await (await p.$('#m' + m.c)).screenshot({ path: path.join(out, file), omitBackground: true });
    if (user) userIrDone = true;
  }
  await b.close(); fs.unlinkSync(page_);
  console.log('rendered', fs.readdirSync(out).length);
})();
