#!/usr/bin/env node
/**
 * Artes da App Store no mesmo padrão das do Google Play (tools/loja/artes.mjs: mesmas 5 telas, legendas e motor),
 * a partir das capturas reais do app iOS (tools/loja/capturas-ios.mjs):
 *   capturas  iPhone 6,9" 1320×2868 e iPad 13" 2064×2752 (os dois tamanhos que a App Store exige)
 *   header    "Header and Search Results" da página do produto: 5244×2950 e 3840×1646, sem texto (a loja sobrepõe
 *             nome e ícone e corta a arte conforme o aparelho, então os celulares ficam no centro)
 * Saída (fora do Git): fastlane/screenshots/ios/<locale>/N_{iphone69,ipad13}.png (lida pelo `fastlane ios imagens`)
 * e fastlane/screenshots/header-ios/<locale>/header-{5244x2950,3840x1646}.png (enviada à mão no App Store Connect).
 *   node tools/loja/artes-ios.mjs [chave ...]
 */
import fs from 'node:fs'
import path from 'node:path'
import { execFileSync } from 'node:child_process'
import { RAIZ, TMP, ESTILO, url, png, prepararMotor, contexto, celular, tela1, tela2, tela3, tela4, tela5 } from './artes.mjs'

const BRUTAS = path.join(RAIZ, 'store/screenshots/brutas-ios')
const SAIDA = path.join(RAIZ, 'fastlane/screenshots/ios')
const HEADER = path.join(RAIZ, 'fastlane/screenshots/header-ios')
// chave dos textos → locales da App Store (o mesmo MAPA de tools/loja/gerar.mjs)
const LOCALES = {
  'en-US': ['en-US', 'en-AU', 'en-CA'], 'en-GB': ['en-GB'], 'pt-BR': ['pt-BR'], 'pt-PT': ['pt-PT'], 'es-ES': ['es-ES'], 'es-419': ['es-MX'],
  fr: ['fr-FR', 'fr-CA'], de: ['de-DE'], it: ['it'], nl: ['nl-NL'], pl: ['pl'], ro: ['ro'], ru: ['ru'], uk: ['uk'], tr: ['tr'], ar: ['ar-SA'],
  hi: ['hi'], id: ['id'], vi: ['vi'], th: ['th'], ja: ['ja'], ko: ['ko'], 'zh-Hans': ['zh-Hans'],
}
// Quadro lógico × escala = pixels exigidos. O palco de 1080 × 1920 da Play desce (dy) e, no iPad, cresce (k) e centraliza (x).
const APARELHOS = [
  { pasta: 'iphone', sufixo: 'iphone69', px: [1320, 2868], escala: 1320 / 1080,
    layout: { w: 1080, h: 2347, x: 0, dy: 190, k: 1, aparelho: 'iphone' } },
  { pasta: 'ipad', sufixo: 'ipad13', px: [2064, 2752], escala: 2064 / 1548,
    layout: { w: 1548, h: 2064, x: (1548 - 1080 * 1.4) / 2, dy: -330, k: 1.4, aparelho: 'ipad' } },
]

/** Renderiza e ajusta ao tamanho exato (o Chrome arredonda o fator de escala). */
function renderizar(html, [w, h], escala, [pw, ph], saida) {
  png(html, w, h, saida, escala)
  if (process.platform === 'darwin') execFileSync('sips', ['-z', String(ph), String(pw), saida], { stdio: 'ignore' })
  else execFileSync('convert', [saida, '-resize', `${pw}x${ph}!`, saida])
}

/** Três iPhones no centro, sem texto: prévia no meio (maior), ATS e vaga dos lados. */
function header(c, brutas, w, h) {
  const fw = (alto) => (alto - 28) * 1320 / 2868 + 28 // moldura com 14 px de borda e a tela na proporção do iPhone
  const alto = h * 0.86, lado = alto * 0.86
  return ESTILO(c.chave, w, h) + `<body class="escuro iphone"><div class="pontos" style="-webkit-mask-image:none"></div>
    ${celular(brutas[2], w / 2 - fw(alto) / 2 - fw(lado) * 0.8, (h - lado) / 2, fw(lado), -5)}
    ${celular(brutas[3], w / 2 + fw(alto) / 2 - fw(lado) * 0.2, (h - lado) / 2, fw(lado), 5)}
    ${celular(brutas[1], w / 2 - fw(alto) / 2, (h - alto) / 2, fw(alto), 0, 'z-index:2')}
  </body></html>`
}

prepararMotor()
const chaves = process.argv.slice(2).length ? process.argv.slice(2) : Object.keys(LOCALES)
let n = 0
for (const chave of chaves) {
  if (!LOCALES[chave]) { console.error(`${chave}: chave desconhecida`); process.exitCode = 1; continue }
  const brutasDe = (a) => Object.fromEntries([1, 2, 3, 4, 5].map((i) => [i, path.join(BRUTAS, a, chave, `${i}.png`)]))
  const faltam = APARELHOS.filter((a) => !Object.values(brutasDe(a.pasta)).every((f) => fs.existsSync(f))).map((a) => a.pasta)
  if (faltam.length) { console.error(`${chave}: faltam capturas (${faltam.join(', ')}): node tools/loja/capturas-ios.mjs ${chave}`); process.exitCode = 1; continue }
  const base = contexto(chave)
  const pronto = path.join(TMP, chave, 'ios'); fs.mkdirSync(pronto, { recursive: true })
  for (const a of APARELHOS) {
    const c = { ...base, brutas: brutasDe(a.pasta), layout: a.layout }
    ;[tela1, tela2, tela3, tela4, tela5].forEach((f, i) =>
      renderizar(f(c), [a.layout.w, a.layout.h], a.escala, a.px, path.join(pronto, `${i + 1}_${a.sufixo}.png`)))
  }
  // Header: logico × 4 = 5244 × 2950; lógico × 3 = 3840 × 1646.
  const iphone = brutasDe('iphone')
  renderizar(header(base, iphone, 1311, 738), [1311, 738], 4, [5244, 2950], path.join(pronto, 'header-5244x2950.png'))
  renderizar(header(base, iphone, 1280, 549), [1280, 549], 3, [3840, 1646], path.join(pronto, 'header-3840x1646.png'))
  for (const loc of LOCALES[chave]) {
    const dir = path.join(SAIDA, loc), dirH = path.join(HEADER, loc)
    for (const d of [dir, dirH]) { fs.rmSync(d, { recursive: true, force: true }); fs.mkdirSync(d, { recursive: true }) }
    for (const f of fs.readdirSync(pronto)) fs.copyFileSync(path.join(pronto, f), path.join(f.startsWith('header') ? dirH : dir, f))
    n++
  }
  console.log('ok', chave, `ATS ${base.ats.pontuacao}`, `vaga ${base.vaga.percentual}%`)
}
console.log(`Artes em ${n} locales da App Store.`)
