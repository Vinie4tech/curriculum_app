#!/usr/bin/env node
/**
 * Capturas reais do app iOS para a App Store (o par do store/screenshots/capturar.py, que faz as do Android).
 *   node tools/loja/capturas-ios.mjs [chave ...] [--sem-build] [--aparelhos iphone,ipad]
 * Para cada aparelho (iPhone 6,9" e iPad 13", os tamanhos que a App Store exige): liga o simulador, barra de status
 * limpa, roda CurriculoUITests/LojaTests com os currículos de store/screenshots/curriculos.json e desliga.
 * Saída: store/screenshots/brutas-ios/{iphone,ipad}/<chave>/{1..5}.png, lidas por tools/loja/artes-ios.mjs.
 */
import { spawnSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')
const IOS = path.join(RAIZ, 'apps/ios')
const DERIVADOS = path.join(IOS, 'build/DerivedData')
const TMP = path.join(RAIZ, 'store/screenshots/.tmp/ios')
const APARELHOS = [
  { pasta: 'iphone', nomes: ['iPhone 17 Pro Max', 'iPhone 16 Pro Max'] },
  { pasta: 'ipad', nomes: ['iPad Pro 13-inch (M5)', 'iPad Pro 13-inch (M4)'] },
]
// Mesmo mapa do capturar.py: chave dos textos de loja → idioma do app e locale do aparelho.
const LOCALE = { 'en-US': 'en-US', 'en-GB': 'en-GB', 'pt-BR': 'pt-BR', 'pt-PT': 'pt-PT', 'es-ES': 'es-ES', 'es-419': 'es-MX', fr: 'fr-FR', de: 'de-DE',
  it: 'it-IT', nl: 'nl-NL', pl: 'pl-PL', ro: 'ro-RO', ru: 'ru-RU', uk: 'uk-UA', tr: 'tr-TR', ar: 'ar-EG', hi: 'hi-IN', id: 'id-ID', vi: 'vi-VN',
  th: 'th-TH', ja: 'ja-JP', ko: 'ko-KR', 'zh-Hans': 'zh-CN' }
const APP = { 'en-US': 'en', 'en-GB': 'en', 'es-ES': 'es', 'es-419': 'es' }

function falhar(msg) { console.error(`✗ ${msg}`); process.exit(1) }
function rodar(cmd, args, opcoes = {}) {
  console.log(`$ ${cmd} ${args.join(' ')}`)
  const r = spawnSync(cmd, args, { stdio: 'inherit', ...opcoes })
  if (r.status !== 0) falhar(`${cmd} saiu com ${r.status}`)
}

const args = process.argv.slice(2)
const so = args.includes('--aparelhos') ? args[args.indexOf('--aparelhos') + 1].split(',') : null
const chaves = args.filter((a, i) => !a.startsWith('--') && args[i - 1] !== '--aparelhos')
const curriculos = JSON.parse(fs.readFileSync(path.join(RAIZ, 'store/screenshots/curriculos.json'), 'utf8'))
for (const c of chaves) if (!curriculos[c]) falhar(`chave desconhecida: ${c}`)

// Um arquivo por currículo (o app o lê direto do Mac com -lojaCurriculo) e o manifesto do teste.
fs.rmSync(TMP, { recursive: true, force: true })
fs.mkdirSync(TMP, { recursive: true })
const agora = Date.now()
const manifesto = {}
for (const [chave, { resume, vaga }] of Object.entries(curriculos)) {
  if (chaves.length && !chaves.includes(chave)) continue
  const arquivo = path.join(TMP, `${chave}.json`)
  fs.writeFileSync(arquivo, JSON.stringify({ ...resume, id: `loja-${chave}`, createdAt: agora - 86400000, updatedAt: agora - 3600000 }))
  manifesto[chave] = { curriculo: arquivo, idioma: APP[chave] || chave, locale: LOCALE[chave], vaga }
}
fs.writeFileSync(path.join(TMP, 'manifesto.json'), JSON.stringify(manifesto, null, 2))

if (!args.includes('--sem-build')) {
  rodar(process.execPath, [path.join(IOS, 'scripts/preparar.mjs')])
  rodar('xcodegen', ['generate', '--quiet'], { cwd: IOS })
  rodar('xcodebuild', ['-quiet', '-project', path.join(IOS, 'Curriculo.xcodeproj'), '-scheme', 'Curriculo', '-configuration', 'Debug',
    '-destination', 'generic/platform=iOS Simulator', '-derivedDataPath', DERIVADOS, 'build-for-testing'])
}

const lista = JSON.parse(spawnSync('xcrun', ['simctl', 'list', 'devices', 'available', '-j'], { encoding: 'utf8' }).stdout)
const disponiveis = Object.entries(lista.devices).filter(([rt]) => rt.includes('iOS')).flatMap(([, ds]) => ds)

for (const aparelho of APARELHOS.filter((a) => !so || so.includes(a.pasta))) {
  const sim = aparelho.nomes.map((n) => disponiveis.find((d) => d.name === n)).find(Boolean)
  if (!sim) falhar(`nenhum simulador disponível entre ${aparelho.nomes.join(', ')}`)
  const saida = path.join(RAIZ, 'store/screenshots/brutas-ios', aparelho.pasta)
  for (const c of Object.keys(manifesto)) fs.rmSync(path.join(saida, c), { recursive: true, force: true })
  console.log(`\n📸 ${sim.name}: ${Object.keys(manifesto).length} série(s)`)
  spawnSync('xcrun', ['simctl', 'shutdown', 'all'], { stdio: 'ignore' })
  rodar('xcrun', ['simctl', 'boot', sim.udid])
  rodar('xcrun', ['simctl', 'bootstatus', sim.udid, '-b'])
  rodar('xcrun', ['simctl', 'status_bar', sim.udid, 'override', '--time', '9:41', '--dataNetwork', 'wifi', '--wifiMode', 'active',
    '--wifiBars', '3', '--cellularMode', 'active', '--cellularBars', '4', '--batteryState', 'charged', '--batteryLevel', '100'])
  try {
    rodar('xcodebuild', ['-quiet', '-project', path.join(IOS, 'Curriculo.xcodeproj'), '-scheme', 'Curriculo', '-configuration', 'Debug',
      '-destination', `id=${sim.udid}`, '-derivedDataPath', DERIVADOS, '-only-testing:CurriculoUITests/LojaTests', 'test-without-building'],
    { env: { ...process.env, TEST_RUNNER_LOJA_MANIFESTO: path.join(TMP, 'manifesto.json'), TEST_RUNNER_LOJA_SHARED: path.join(RAIZ, 'shared'),
      TEST_RUNNER_LOJA_SAIDA: saida } })
  } finally {
    spawnSync('xcrun', ['simctl', 'shutdown', sim.udid], { stdio: 'ignore' })
  }
  const faltando = Object.keys(manifesto).filter((c) => [1, 2, 3, 4, 5].some((i) => !fs.existsSync(path.join(saida, c, `${i}.png`))))
  if (faltando.length) falhar(`${aparelho.pasta}: séries incompletas: ${faltando.join(', ')}`)
  console.log(`✓ ${aparelho.pasta}: ${Object.keys(manifesto).join(', ')}`)
}
console.log('\nPróximo passo: node tools/loja/artes-ios.mjs')
