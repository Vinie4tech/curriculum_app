#!/usr/bin/env node
/**
 * Textos de loja: fonte única em store/textos/<chave>.json. Este script
 *   1. valida limites das lojas (nome 30, subtítulo 30, palavras-chave 100, promo 170, curta 80, descrição 4000);
 *   2. gera fastlane/metadata/{android,ios}/<locale>/… no formato do supply (Play) e do deliver (App Store);
 *   3. sincroniza o nome na tela inicial ("tela") com Android (values-…/strings.xml), iOS (InfoPlist.strings) e i18n (app.name).
 *
 *   node tools/loja/gerar.mjs          valida e gera
 *   node tools/loja/gerar.mjs check    só valida
 * Nada é enviado às lojas aqui: isso é o fastlane (ver fastlane/Fastfile), sempre com confirmação.
 */
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')
const TEXTOS = path.join(RAIZ, 'store/textos')
const META = path.join(RAIZ, 'fastlane/metadata')

// chave dos textos → locales da App Store, locales do Google Play e idioma do app (null = não é idioma do app)
const MAPA = {
  'en-US': { ios: ['en-US', 'en-AU', 'en-CA'], android: ['en-US', 'en-AU', 'en-CA', 'en-IN'], app: 'en' },
  'en-GB': { ios: ['en-GB'], android: ['en-GB'], app: null },
  'pt-BR': { ios: ['pt-BR'], android: ['pt-BR'], app: 'pt-BR' },
  'pt-PT': { ios: ['pt-PT'], android: ['pt-PT'], app: 'pt-PT' },
  'es-ES': { ios: ['es-ES'], android: ['es-ES'], app: 'es' },
  'es-419': { ios: ['es-MX'], android: ['es-419', 'es-US'], app: null },
  fr: { ios: ['fr-FR', 'fr-CA'], android: ['fr-FR', 'fr-CA'], app: 'fr' },
  de: { ios: ['de-DE'], android: ['de-DE'], app: 'de' },
  it: { ios: ['it'], android: ['it-IT'], app: 'it' },
  nl: { ios: ['nl-NL'], android: ['nl-NL'], app: 'nl' },
  pl: { ios: ['pl'], android: ['pl-PL'], app: 'pl' },
  ro: { ios: ['ro'], android: ['ro'], app: 'ro' },
  ru: { ios: ['ru'], android: ['ru-RU'], app: 'ru' },
  uk: { ios: ['uk'], android: ['uk'], app: 'uk' },
  tr: { ios: ['tr'], android: ['tr-TR'], app: 'tr' },
  ar: { ios: ['ar-SA'], android: ['ar'], app: 'ar' },
  hi: { ios: ['hi'], android: ['hi-IN'], app: 'hi' },
  id: { ios: ['id'], android: ['id'], app: 'id' },
  vi: { ios: ['vi'], android: ['vi'], app: 'vi' },
  th: { ios: ['th'], android: ['th'], app: 'th' },
  ja: { ios: ['ja'], android: ['ja-JP'], app: 'ja' },
  ko: { ios: ['ko'], android: ['ko-KR'], app: 'ko' },
  'zh-Hans': { ios: ['zh-Hans'], android: ['zh-CN'], app: 'zh-Hans' },
}
const LIMITES = { nome: 30, subtitulo: 30, palavras: 100, promo: 170, curta: 80, destaque: 60, tela: 20, novidades: 500 }
const LOJA = JSON.parse(fs.readFileSync(path.join(RAIZ, 'config/app.json'), 'utf8')).loja
const ANDROID_VALUES = { en: 'values', 'pt-BR': 'values-pt-rBR', 'pt-PT': 'values-pt-rPT', id: 'values-in', 'zh-Hans': 'values-zh-rCN' }

const n = (s) => [...s].length
const erros = []
const textos = {}
for (const chave of Object.keys(MAPA)) {
  const f = path.join(TEXTOS, `${chave}.json`)
  if (!fs.existsSync(f)) { erros.push(`${chave}: falta ${f}`); continue }
  const t = JSON.parse(fs.readFileSync(f, 'utf8'))
  t.descricaoTexto = t.descricao.join('\n')
  for (const [campo, max] of Object.entries(LIMITES)) {
    if (typeof t[campo] !== 'string' || !t[campo].trim()) erros.push(`${chave}.${campo}: vazio`)
    else if (n(t[campo]) > max) erros.push(`${chave}.${campo}: ${n(t[campo])} > ${max}`)
  }
  if (n(t.descricaoTexto) > 4000) erros.push(`${chave}.descricao: ${n(t.descricaoTexto)} > 4000`)
  if (/,\s/.test(t.palavras)) erros.push(`${chave}.palavras: sem espaço depois da vírgula`)
  if (t.subtitulo.trim().toLowerCase() === t.nome.trim().toLowerCase()) erros.push(`${chave}.subtitulo: igual ao nome`)
  if (!Array.isArray(t.legendas) || t.legendas.length !== 5) erros.push(`${chave}.legendas: são 5`)
  // Promessas que as lojas recusam ou que o app não cumpre.
  if (/#1|melhor app|best app|nº ?1/i.test(t.nome + t.subtitulo + t.curta)) erros.push(`${chave}: superlativo proibido no título`)
  textos[chave] = t
}
for (const f of fs.readdirSync(TEXTOS)) {
  if (!MAPA[f.replace(/\.json$/, '')]) erros.push(`store/textos/${f}: sem locale no MAPA`)
}
if (erros.length) { console.error(erros.join('\n')); process.exit(1) }
if (process.argv[2] === 'check') { console.log(`Textos de loja ok: ${Object.keys(textos).length} versões.`); process.exit(0) }

const escrever = (f, s) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, s.trim() + '\n') }
// Sobrescreve só os .txt: as imagens (tools/loja/artes.mjs) ficam nas mesmas pastas.
let nAndroid = 0, nIos = 0
for (const [chave, m] of Object.entries(MAPA)) {
  const t = textos[chave]
  for (const loc of m.android) {
    const d = path.join(META, 'android', loc)
    escrever(path.join(d, 'title.txt'), t.nome)
    escrever(path.join(d, 'short_description.txt'), t.curta)
    escrever(path.join(d, 'full_description.txt'), t.descricaoTexto)
    nAndroid++
  }
  for (const loc of m.ios) {
    const d = path.join(META, 'ios', loc)
    escrever(path.join(d, 'name.txt'), t.nome)
    escrever(path.join(d, 'subtitle.txt'), t.subtitulo)
    escrever(path.join(d, 'keywords.txt'), t.palavras)
    escrever(path.join(d, 'promotional_text.txt'), t.promo)
    escrever(path.join(d, 'description.txt'), t.descricaoTexto)
    escrever(path.join(d, 'release_notes.txt'), t.novidades)
    escrever(path.join(d, 'support_url.txt'), LOJA.suporte)
    escrever(path.join(d, 'marketing_url.txt'), LOJA.marketing)
    escrever(path.join(d, 'privacy_url.txt'), LOJA.privacidade)
    nIos++
  }
  if (!m.app) continue
  // Nome na tela inicial: Android, iOS e o app.name do i18n.
  const xmlEsc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/'/g, "\\'").replace(/"/g, '\\"')
  const valores = ANDROID_VALUES[m.app] ?? `values-${m.app}`
  const sx = path.join(RAIZ, 'apps/android/app/src/main/res', valores, 'strings.xml')
  if (fs.existsSync(sx)) fs.writeFileSync(sx, fs.readFileSync(sx, 'utf8').replace(/<string name="app_name">[^<]*<\/string>/, `<string name="app_name">${xmlEsc(t.tela)}</string>`))
  else erros.push(`falta ${sx}`)
  const ip = path.join(RAIZ, 'apps/ios/Curriculo', `${m.app}.lproj`, 'InfoPlist.strings')
  if (fs.existsSync(ip)) fs.writeFileSync(ip, fs.readFileSync(ip, 'utf8').replace(/"CFBundleDisplayName" = "[^"]*";/, `"CFBundleDisplayName" = "${t.tela.replace(/"/g, '\\"')}";`))
  else erros.push(`falta ${ip}`)
  const ij = path.join(RAIZ, 'shared/i18n', `${m.app}.json`)
  const j = JSON.parse(fs.readFileSync(ij, 'utf8'))
  j.ui['app.name'] = t.tela
  fs.writeFileSync(ij, JSON.stringify(j, null, 2) + '\n')
}
if (erros.length) { console.error(erros.join('\n')); process.exit(1) }
console.log(`Gerado: ${nAndroid} locales do Google Play e ${nIos} da App Store em fastlane/metadata; nomes da tela inicial sincronizados.`)
