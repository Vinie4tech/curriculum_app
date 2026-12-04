#!/usr/bin/env node
/**
 * Artes do Google Play a partir das capturas reais e do MESMO motor de currículo dos apps (shared/render):
 *   1 currículo em PDF de verdade saindo do celular, selo da nota ATS e bandeiras
 *   2 celular + cartão da nota ATS (resultado real do verificador)
 *   3 celular + cartão da comparação com a vaga (resultado real de compararVaga)
 *   4 quatro modelos renderizados, em leque
 *   5 celular + selos de privacidade
 *   + featureGraphic 1024×500 e o ícone 512×512 (store/arte/icone-512.png)
 * Entradas: store/screenshots/brutas/<chave>/{1,2,3,5}.png (capturar.py), store/screenshots/curriculos.json, store/textos.
 * Saída: fastlane/metadata/android/<locale>/images/{phoneScreenshots/N_<locale>.png, featureGraphic.png}
 *   node tools/loja/artes.mjs [chave ...]
 */
import fs from 'node:fs'
import path from 'node:path'
import { execFileSync, spawnSync } from 'node:child_process'
import os from 'node:os'
import { fileURLToPath } from 'node:url'

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')
const SHARED = path.join(RAIZ, 'shared')
const BRUTAS = path.join(RAIZ, 'store/screenshots/brutas')
const META = path.join(RAIZ, 'fastlane/metadata/android')
const TMP = path.join(RAIZ, 'store/screenshots/.tmp')
// Chrome do sistema (Linux), o do macOS ou o headless shell que o Playwright baixa (npx playwright install chromium-headless-shell).
function acharChrome() {
  if (process.env.CHROME) return process.env.CHROME
  if (spawnSync('sh', ['-c', 'command -v google-chrome'], { stdio: 'ignore' }).status === 0) return 'google-chrome'
  const mac = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'
  if (fs.existsSync(mac)) return mac
  for (const cache of [path.join(os.homedir(), 'Library/Caches/ms-playwright'), path.join(os.homedir(), '.cache/ms-playwright')]) {
    if (!fs.existsSync(cache)) continue
    for (const d of fs.readdirSync(cache).filter((d) => d.startsWith('chromium_headless_shell-')).sort().reverse()) {
      const sub = fs.readdirSync(path.join(cache, d)).find((x) => x.startsWith('chrome-headless-shell-'))
      const exe = sub && path.join(cache, d, sub, 'chrome-headless-shell')
      if (exe && fs.existsSync(exe)) return exe
    }
  }
  throw new Error('Chrome não encontrado: defina CHROME ou rode npx playwright install chromium-headless-shell')
}
const CHROME = acharChrome()
const temConvert = spawnSync('sh', ['-c', 'command -v convert'], { stdio: 'ignore' }).status === 0
const ler = (f) => JSON.parse(fs.readFileSync(f, 'utf8'))

const ANDROID = {
  'en-US': ['en-US', 'en-AU', 'en-CA', 'en-IN'], 'en-GB': ['en-GB'], 'pt-BR': ['pt-BR'], 'pt-PT': ['pt-PT'], 'es-ES': ['es-ES'], 'es-419': ['es-419', 'es-US'],
  fr: ['fr-FR', 'fr-CA'], de: ['de-DE'], it: ['it-IT'], nl: ['nl-NL'], pl: ['pl-PL'], ro: ['ro'], ru: ['ru-RU'], uk: ['uk'], tr: ['tr-TR'], ar: ['ar'],
  hi: ['hi-IN'], id: ['id'], vi: ['vi'], th: ['th'], ja: ['ja-JP'], ko: ['ko-KR'], 'zh-Hans': ['zh-CN'],
}
const APP = { 'en-US': 'en', 'en-GB': 'en', 'es-ES': 'es', 'es-419': 'es' }
const FONTE = { ja: '"Noto Sans CJK JP"', ko: '"Noto Sans CJK KR"', 'zh-Hans': '"Noto Sans CJK SC"', th: '"Noto Sans Thai"', hi: '"Noto Sans Devanagari"', ar: '"Noto Sans Arabic"' }
// Bandeiras da tela 1: o país do currículo primeiro, depois os mercados principais.
const BANDEIRAS = ['US', 'GB', 'BR', 'DE', 'FR', 'ES', 'MX', 'IT', 'PT', 'RU', 'JP', 'KR', 'IN', 'TR', 'PL', 'EG', 'CN', 'VN']
const MODELOS = ['classic', 'modern', 'executive', 'tabular']

const profiles = ler(path.join(SHARED, 'profiles.json'))
const presets = ler(path.join(SHARED, 'presets.json'))
const curriculos = ler(path.join(RAIZ, 'store/screenshots/curriculos.json'))

const esc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/"/g, '&quot;')
const bandeira = (cc) => cc.toUpperCase().replace(/./g, (c) => String.fromCodePoint(0x1f1e6 + c.charCodeAt(0) - 65))
const url = (f) => 'file://' + f

function cadeia(tag) { const c = [tag]; if (tag === 'pt-PT') c.push('pt-BR'); c.push('en'); return [...new Set(c)] }
function textos(tag, parte) {
  const r = {}
  for (const t of cadeia(tag).reverse()) { const f = path.join(SHARED, 'i18n', `${t}.json`); if (fs.existsSync(f)) Object.assign(r, ler(f)[parte] || {}) }
  return r
}
const fmt = (s, p) => s.replace(/\{(\w+)\}/g, (_, k) => p[k] ?? '')

function chrome(args) {
  return execFileSync(CHROME, ['--headless=new', '--disable-gpu', '--no-sandbox', '--hide-scrollbars', '--allow-file-access-from-files',
    '--virtual-time-budget=3000', ...args], { stdio: ['ignore', 'pipe', 'ignore'], maxBuffer: 64 << 20 }).toString()
}
function png(html, w, h, saida, escala = 1) {
  const f = path.join(TMP, 'p.html'); fs.writeFileSync(f, html)
  chrome([`--force-device-scale-factor=${escala}`, `--window-size=${w},${h}`, `--screenshot=${saida}`, url(f)])
}

// ---------- Motor (o mesmo dos apps) ----------
function prepararMotor() {
  fs.mkdirSync(TMP, { recursive: true })
  for (const f of ['curriculo.js', 'curriculo.css']) fs.copyFileSync(path.join(SHARED, 'render', f), path.join(TMP, f))
  fs.writeFileSync(path.join(TMP, 'base.html'), fs.readFileSync(path.join(SHARED, 'render/index.html'), 'utf8').replace(/<meta http-equiv="Content-Security-Policy"[^>]*>\n/, ''))
}
function paginaMotor(nome, payload, js) {
  fs.writeFileSync(path.join(TMP, `${nome}.js`), `window.__P = ${JSON.stringify(payload)};\n${js}`)
  const f = path.join(TMP, `${nome}.html`)
  fs.writeFileSync(f, fs.readFileSync(path.join(TMP, 'base.html'), 'utf8').replace('<script src="curriculo.js"></script>', `<script src="curriculo.js"></script>\n<script src="${nome}.js"></script>`))
  return f
}
function payloadDe(chave) {
  const { resume, vaga } = curriculos[chave]
  const app = APP[chave] || chave
  let nomePais = ''
  try { nomePais = new Intl.DisplayNames([app], { type: 'region' }).of(resume.meta.countryCode || 'US') } catch {}
  return { resume, profiles, presets, labels: textos(resume.meta.resumeLanguage, 'resume'), ui: textos(app, 'ui'), nomePais, hoje: '2026-12-04', vaga }
}
function resultados(chave, payload) {
  const dom = chrome(['--dump-dom', url(paginaMotor(`api-${chave}`, payload, `document.addEventListener('DOMContentLoaded', function () {
    var out = { ats: JSON.parse(Curriculo.chamar('verificar', window.__P)), vaga: JSON.parse(Curriculo.chamar('compararVaga', window.__P)) };
    var pre = document.createElement('pre'); pre.id = 'r'; pre.textContent = JSON.stringify(out); document.body.appendChild(pre); });`))])
  const m = /<pre id="r">([\s\S]*?)<\/pre>/.exec(dom)
  return JSON.parse(m[1].replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&amp;/g, '&'))
}
/** Primeira página do currículo em PNG (2×), recortada da prévia em escala 1. */
function folha(chave, payload, modelo) {
  const saida = path.join(TMP, chave, `folha-${modelo}.png`)
  const p = { ...payload, previa: true, resume: { ...payload.resume, meta: { ...payload.resume.meta, template: modelo } } }
  const f = paginaMotor(`folha-${chave}-${modelo}`, p, 'Curriculo.chamar("renderizar", window.__P);')
  chrome(['--force-device-scale-factor=2', '--window-size=810,1160', `--screenshot=${saida}`, url(f)])
  // A folha A4 começa em (8, 8) e mede 794 × 1123 px em escala 1.
  if (temConvert) execFileSync('convert', [saida, '-crop', '1588x2246+16+16', '+repage', saida])
  else execFileSync('sips', ['-c', '2246', '1588', '--cropOffset', '16', '16', saida], { stdio: 'ignore' })
  return saida
}

// ---------- Peças visuais ----------
const ESTILO = (chave, w, h) => `<!doctype html><html lang="${chave}" dir="${chave === 'ar' ? 'rtl' : 'ltr'}"><head><meta charset="utf-8"><style>
  *{box-sizing:border-box}
  html,body{margin:0;width:${w}px;height:${h}px;overflow:hidden}
  body{font-family:${FONTE[chave] ? FONTE[chave] + ',' : ''}"Noto Sans","Noto Color Emoji",sans-serif;position:relative;-webkit-font-smoothing:antialiased}
  .escuro{color:#fff;background:
      radial-gradient(900px 700px at 90% -5%,rgba(139,92,246,.75),transparent 60%),
      radial-gradient(800px 800px at -10% 105%,rgba(79,70,229,.8),transparent 60%),
      linear-gradient(170deg,#262083 0%,#17134F 100%)}
  .claro{color:#1E1B4B;background:
      radial-gradient(700px 600px at 100% 10%,#DDD6FE,transparent 65%),
      radial-gradient(800px 700px at 0% 100%,#C7D2FE,transparent 65%),
      linear-gradient(180deg,#F5F3FF 0%,#EEF0FF 100%)}
  .pontos{position:absolute;inset:0;background-image:radial-gradient(rgba(255,255,255,.09) 2px,transparent 2.5px);background-size:36px 36px;
      -webkit-mask-image:linear-gradient(180deg,#000 0%,transparent 45%)}
  .claro .pontos{background-image:radial-gradient(rgba(67,56,202,.10) 2px,transparent 2.5px)}
  .marca{position:absolute;top:86px;left:0;right:0;display:flex;justify-content:center}
  .marca span{display:inline-flex;align-items:center;gap:14px;padding:10px 24px 10px 10px;border-radius:999px;font-weight:700;font-size:30px;
      background:rgba(255,255,255,.12);border:1.5px solid rgba(255,255,255,.22)}
  .claro .marca span{background:#fff;border-color:#E0E7FF;box-shadow:0 6px 20px rgba(67,56,202,.12)}
  .marca img{width:52px;height:52px;border-radius:14px}
  h1{position:absolute;top:178px;left:70px;right:70px;margin:0;text-align:center;font-size:76px;line-height:1.13;font-weight:800;letter-spacing:-1px}
  .celular{position:absolute;background:#0D0B1F;padding:14px;border-radius:72px;
      box-shadow:0 0 0 3px #3B3670,0 50px 100px rgba(15,10,60,.55),0 18px 40px rgba(15,10,60,.35)}
  .celular img{display:block;width:100%;border-radius:58px}
  .celular:after{content:"";position:absolute;top:30px;left:50%;width:26px;height:26px;margin-left:-13px;border-radius:50%;background:#0D0B1F}
  .iphone .celular{border-radius:14%/6.4%}.iphone .celular img{border-radius:12.5%/5.7%}
  .iphone .celular:after{top:1.6%;width:23%;height:auto;aspect-ratio:3.5;margin-left:-11.5%;border-radius:999px}
  .ipad .celular{border-radius:46px;padding:16px}.ipad .celular img{border-radius:30px}.ipad .celular:after{display:none}
  .cartao{position:absolute;background:#fff;color:#1E1B4B;border-radius:40px;padding:38px;
      box-shadow:0 40px 90px rgba(15,10,60,.38),0 10px 24px rgba(15,10,60,.18)}
  .anel{position:relative;flex:none}
  .anel b{position:absolute;inset:0;display:flex;align-items:center;justify-content:center;font-size:62px;font-weight:800;color:#15803D}
  .chip{display:inline-flex;align-items:center;gap:8px;padding:12px 20px;border-radius:999px;font-size:27px;font-weight:600;margin:0 10px 12px 0}
  .ok{background:#DCFCE7;color:#14532D}.falta{background:#FEF3C7;color:#78350F}
  .rot{font-size:24px;font-weight:700;text-transform:uppercase;letter-spacing:.06em;color:#6B7280;margin:22px 0 12px}
  [dir=rtl] .chip{margin:0 0 12px 10px}
</style></head>`

function anel(valor, tamanho, cor = '#22C55E') {
  const r = tamanho / 2 - 12, c = 2 * Math.PI * r
  return `<div class="anel" style="width:${tamanho}px;height:${tamanho}px"><svg width="${tamanho}" height="${tamanho}" style="transform:rotate(-90deg)">
    <circle cx="${tamanho / 2}" cy="${tamanho / 2}" r="${r}" fill="none" stroke="#E5E7EB" stroke-width="16"/>
    <circle cx="${tamanho / 2}" cy="${tamanho / 2}" r="${r}" fill="none" stroke="${cor}" stroke-width="16" stroke-linecap="round" stroke-dasharray="${c * valor / 100} ${c}"/></svg><b>${valor}</b></div>`
}
const celular = (img, x, y, w, rot = 0, extra = '') =>
  `<div class="celular" style="left:${x}px;top:${y}px;width:${w}px;transform:rotate(${rot}deg);${extra}"><img src="${url(img)}"></div>`
const cabeca = (t, legenda) =>
  `<div class="pontos"></div><div class="marca"><span><img src="${url(path.join(RAIZ, 'store/arte/icone-512.png'))}">${esc(nomeCurto(t))}</span></div><h1>${esc(legenda)}</h1>`
const nomeCurto = (t) => t.nome.split(/\s*[:：–]\s+|\s+[-–]\s+/)[0]
const ICONES = {
  cadeado: '<rect x="5" y="11" width="14" height="10" rx="2.5"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  celular: '<rect x="7" y="2.5" width="10" height="19" rx="2.5"/><path d="M10 6h4"/><path d="m9.5 14 1.8 1.8 3.4-3.6"/>',
  nuvem: '<path d="M7 18h10a4 4 0 0 0 .6-7.96A6 6 0 0 0 6.1 9.5 4.3 4.3 0 0 0 7 18Z"/><path d="m4 4 16 16"/>',
  documento: '<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8Z"/><path d="M14 3v5h5"/><path d="M9 13h6M9 17h4"/>',
}
const selo = (icone, cor, x, y, t = 150) => `<div style="position:absolute;left:${x}px;top:${y}px;width:${t}px;height:${t}px;border-radius:44px;background:${cor};
  display:flex;align-items:center;justify-content:center;box-shadow:0 30px 60px rgba(15,10,60,.45);border:3px solid rgba(255,255,255,.35)">
  <svg width="${t * 0.52}" height="${t * 0.52}" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">${ICONES[icone]}</svg></div>`

/**
 * Geometria de uma loja. As telas são desenhadas num palco de 1080 × 1920 (o da Play); outra loja desloca o palco
 * (dy), escala (k) e centraliza (x) num quadro de w × h, e o cabeçalho (marca e título) fica no alto do quadro.
 */
export const PLAY = { w: 1080, h: 1920, x: 0, dy: 0, k: 1, aparelho: 'android' }
const quadro = (c, classe, legenda, conteudo) => {
  const L = c.layout || PLAY
  return ESTILO(c.chave, L.w, L.h) + `<body class="${classe} ${L.aparelho}">${cabeca(c.t, legenda)}
    <div style="position:absolute;left:${L.x}px;top:${L.dy}px;width:1080px;height:${(L.h - L.dy) / L.k}px;transform:scale(${L.k});transform-origin:0 0">
    ${conteudo}</div></body></html>`
}

// ---------- As 5 telas ----------
function tela1(c) {
  const ccs = [c.cc, ...BANDEIRAS.filter((x) => x !== c.cc)].slice(0, 9)
  return quadro(c, 'escuro', c.t.legendas[0], `
    ${celular(c.brutas[1], 60, 610, 520, -7)}
    <div style="position:absolute;left:380px;top:640px;width:640px;transform:rotate(5deg);border-radius:10px;overflow:hidden;
         box-shadow:0 60px 120px rgba(10,6,40,.6),0 16px 40px rgba(10,6,40,.35)"><img src="${url(c.folhas[c.modelo])}" style="display:block;width:100%"></div>
    <div style="position:absolute;right:28px;top:560px;width:230px;height:230px;border-radius:50%;background:linear-gradient(145deg,#4ADE80,#16A34A);
         display:flex;flex-direction:column;align-items:center;justify-content:center;color:#fff;box-shadow:0 30px 70px rgba(5,46,22,.55);border:8px solid rgba(255,255,255,.9)">
      <div style="font-size:92px;font-weight:800;line-height:1">${c.ats.pontuacao}</div><div style="font-size:30px;font-weight:800;letter-spacing:.08em">ATS</div></div>
    <div style="position:absolute;left:0;right:0;bottom:92px;display:flex;justify-content:center;gap:14px">
      ${ccs.map((cc) => `<span style="width:92px;height:92px;border-radius:50%;background:rgba(255,255,255,.95);display:flex;align-items:center;justify-content:center;font-size:54px;
        box-shadow:0 10px 24px rgba(10,6,40,.35)">${bandeira(cc)}</span>`).join('')}</div>
  `)
}
function tela2(c) {
  const dica = c.ats.itens.find((i) => i.nivel !== 'erro')
  const bom = !c.ats.itens.some((i) => i.nivel === 'erro' || i.nivel === 'aviso')
  const lado = c.rtl ? 'left' : 'right'
  return quadro(c, 'claro', c.t.legendas[1], `
    ${celular(c.brutas[2], c.rtl ? 400 : 60, 560, 620)}
    <div class="cartao" style="${lado}:44px;top:860px;width:560px">
      <div style="display:flex;align-items:center;gap:28px">${anel(c.ats.pontuacao, 190)}
        <div style="font-size:40px;font-weight:800;line-height:1.15">${esc(c.ui['ats.title'])}</div></div>
      ${bom ? `<div style="margin-top:28px;padding:22px 24px;border-radius:24px;background:#DCFCE7;color:#14532D;font-size:29px;line-height:1.35;font-weight:600">✓ ${esc(c.ui['ats.allGood'])}</div>` : ''}
      ${dica ? `<div style="margin-top:18px;padding:22px 24px;border-radius:24px;background:#EEF2FF;font-size:27px;line-height:1.38">
        <div style="font-weight:800;color:#4338CA;margin-bottom:6px">💡 ${esc(c.ui['ats.level.' + dica.nivel])}</div>${esc(dica.texto)}</div>` : ''}
    </div>`)
}
function tela3(c) {
  const v = c.vaga, lado = c.rtl ? 'left' : 'right'
  return quadro(c, 'escuro', c.t.legendas[2], `
    ${celular(c.brutas[3], c.rtl ? 470 : 50, 600, 560, c.rtl ? 4 : -4)}
    <div class="cartao" style="${lado}:40px;top:820px;width:600px">
      <div style="display:flex;align-items:center;gap:26px">${anel(v.percentual, 170, v.percentual >= 70 ? '#22C55E' : '#F59E0B')}
        <div style="font-size:36px;font-weight:800;line-height:1.2">${esc(fmt(c.ui['ats.job.match'], { n: v.percentual }))}</div></div>
      <div class="rot">${esc(c.ui['ats.job.present'])}</div>
      <div>${v.presentes.slice(0, 6).map((p) => `<span class="chip ok">✓ ${esc(p)}</span>`).join('')}</div>
      ${v.faltando.length ? `<div class="rot">${esc(c.ui['ats.job.missing'])}</div>
      <div>${v.faltando.slice(0, 3).map((p) => `<span class="chip falta">＋ ${esc(p)}</span>`).join('')}</div>` : ''}
    </div>`)
}
function tela4(c) {
  const ordem = [...MODELOS]
  const pos = [[30, 860, -13], [250, 790, -4.5], [470, 790, 4.5], [690, 860, 13]]
  return quadro(c, 'claro', c.t.legendas[3], `
    <div style="position:absolute;top:520px;left:0;right:0;display:flex;justify-content:center;gap:16px">
      <span class="chip ok" style="font-size:30px;padding:14px 26px">✓ ${esc(c.ui['template.atsSafe'])}</span>
      <span class="chip" style="font-size:30px;padding:14px 26px;background:#E0E7FF;color:#3730A3">PDF</span></div>
    ${ordem.map((m, i) => { const [x, y, r] = pos[i]; return `<div style="position:absolute;left:${x}px;top:${y}px;width:360px;transform:rotate(${r}deg);transform-origin:50% 100%">
      <div style="border-radius:8px;overflow:hidden;box-shadow:0 40px 80px rgba(30,27,75,.30),0 10px 24px rgba(30,27,75,.18)"><img src="${url(c.folhas[m])}" style="display:block;width:100%"></div>
      <div style="text-align:center;margin-top:26px"><span class="chip" style="margin:0;background:#1E1B4B;color:#fff;font-size:28px">${esc(c.ui['template.' + m])}</span></div></div>` }).join('')}
  `)
}
function tela5(c) {
  return quadro(c, 'escuro', c.t.legendas[4], `
    ${celular(c.brutas[5], 230, 600, 620)}
    ${selo('cadeado', 'linear-gradient(145deg,#4ADE80,#16A34A)', 70, 820)}
    ${selo('celular', 'linear-gradient(145deg,#818CF8,#4F46E5)', 860, 1000)}
    ${selo('nuvem', 'linear-gradient(145deg,#C084FC,#7C3AED)', 80, 1230)}
    ${selo('documento', 'linear-gradient(145deg,#FBBF24,#D97706)', 850, 1440)}
  `)
}
function destaque(c) {
  return ESTILO(c.chave, 1024, 500) + `<body class="escuro"><div class="pontos" style="-webkit-mask-image:none"></div>
    <div style="position:absolute;${c.rtl ? 'right' : 'left'}:64px;top:0;bottom:0;width:560px;display:flex;flex-direction:column;justify-content:center">
      <div style="display:flex;align-items:center;gap:18px;margin-bottom:22px"><img src="${url(path.join(RAIZ, 'store/arte/icone-512.png'))}" style="width:84px;height:84px;border-radius:22px;box-shadow:0 10px 30px rgba(10,6,40,.5)">
        <div style="font-size:44px;font-weight:800;line-height:1.08">${esc(nomeCurto(c.t))}</div></div>
      <div style="font-size:32px;line-height:1.3;opacity:.92">${esc(c.t.destaque)}</div></div>
    <div style="position:absolute;${c.rtl ? 'left' : 'right'}:70px;top:46px;width:300px;transform:rotate(${c.rtl ? -6 : 6}deg);border-radius:6px;overflow:hidden;box-shadow:0 30px 60px rgba(10,6,40,.6)">
      <img src="${url(c.folhas[c.modelo])}" style="display:block;width:100%"></div>
    <div style="position:absolute;${c.rtl ? 'left' : 'right'}:30px;top:300px;width:130px;height:130px;border-radius:50%;background:linear-gradient(145deg,#4ADE80,#16A34A);border:5px solid #fff;
      display:flex;flex-direction:column;align-items:center;justify-content:center;color:#fff;box-shadow:0 16px 40px rgba(5,46,22,.55)">
      <div style="font-size:52px;font-weight:800;line-height:1">${c.ats.pontuacao}</div><div style="font-size:18px;font-weight:800;letter-spacing:.08em">ATS</div></div>
  </body></html>`
}

// ---------- Peças para outras lojas (tools/loja/artes-ios.mjs) ----------
/** Tudo o que as telas precisam de uma versão de textos, menos as capturas (c.brutas) e a geometria (c.layout). */
export function contexto(chave) {
  const t = ler(path.join(RAIZ, 'store/textos', `${chave}.json`))
  const pronto = path.join(TMP, chave); fs.mkdirSync(pronto, { recursive: true })
  const payload = payloadDe(chave)
  const { ats, vaga } = resultados(chave, payload)
  const modelo = payload.resume.meta.template
  const folhas = Object.fromEntries([...new Set([...MODELOS, modelo])].map((m) => [m, folha(chave, payload, m)]))
  return { chave, t, ui: payload.ui, ats, vaga, folhas, modelo, cc: payload.resume.meta.countryCode || 'US', rtl: chave === 'ar' }
}
export { RAIZ, TMP, ESTILO, esc, url, png, prepararMotor, celular, anel, nomeCurto, tela1, tela2, tela3, tela4, tela5 }

// ---------- Execução (Google Play) ----------
if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
prepararMotor()
const chaves = process.argv.slice(2).length ? process.argv.slice(2) : Object.keys(ANDROID)
let n = 0
for (const chave of chaves) {
  const t = ler(path.join(RAIZ, 'store/textos', `${chave}.json`))
  const brutas = Object.fromEntries([1, 2, 3, 5].map((i) => [i, path.join(BRUTAS, chave, `${i}.png`)]))
  if (!Object.values(brutas).every((f) => fs.existsSync(f))) { console.error(`${chave}: faltam capturas`); process.exitCode = 1; continue }
  const pronto = path.join(TMP, chave)
  const c = { ...contexto(chave), brutas }
  const { ats, vaga } = c
  ;[tela1, tela2, tela3, tela4, tela5].forEach((f, i) => png(f(c), 1080, 1920, path.join(pronto, `${i + 1}.png`)))
  png(destaque(c), 1024, 500, path.join(pronto, 'featureGraphic.png'))
  for (const loc of ANDROID[chave]) {
    const img = path.join(META, loc, 'images'), ps = path.join(img, 'phoneScreenshots')
    fs.rmSync(ps, { recursive: true, force: true }); fs.mkdirSync(ps, { recursive: true })
    for (let i = 1; i <= 5; i++) fs.copyFileSync(path.join(pronto, `${i}.png`), path.join(ps, `${i}_${loc}.png`))
    fs.copyFileSync(path.join(pronto, 'featureGraphic.png'), path.join(img, 'featureGraphic.png'))
    fs.copyFileSync(path.join(RAIZ, 'store/arte/icone-512.png'), path.join(img, 'icon.png'))
    n++
  }
  console.log('ok', chave, `ATS ${ats.pontuacao}`, `vaga ${vaga.percentual}%`)
}
console.log(`Artes em ${n} locales do Google Play.`)
}
