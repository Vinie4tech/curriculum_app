#!/usr/bin/env node
/**
 * Envia o header da página do produto e a arte dos resultados de busca da App Store (fastlane ainda não faz isso):
 *   fastlane/screenshots/header-ios/<locale>/header-5244x2950.png → PRODUCT_PAGE_HEADER_ASSET
 *   a mesma arte → APP_STORE_SEARCH_RESULTS_ASSET (3840×1646 é recusada)
 * na versão editável (PREPARE_FOR_SUBMISSION). API: appAssetLibraryImages (upload) + appAssetLibraryPlacements.
 * Chave: asc-api.json na raiz (key_id, issuer_id, key ou key_content).
 *   node tools/loja/header-ios.mjs [locale ...]
 */
import fs from 'node:fs'
import path from 'node:path'
import crypto from 'node:crypto'
import { fileURLToPath } from 'node:url'

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')
const CONFIG = JSON.parse(fs.readFileSync(path.join(RAIZ, 'config/app.json'), 'utf8'))
const APP = CONFIG.ios.appStoreId
const PASTA = path.join(RAIZ, 'fastlane/screenshots/header-ios')
// A busca recusa 3840×1646 (SPEC_MISMATCH); a mesma arte do header serve aos dois lugares.
const ARTES = [['header-5244x2950.png', 'PRODUCT_PAGE_HEADER_ASSET'], ['header-5244x2950.png', 'APP_STORE_SEARCH_RESULTS_ASSET']]

const k = JSON.parse(fs.readFileSync(process.env.ASC_API_JSON || path.join(RAIZ, 'asc-api.json'), 'utf8'))
const pem = (() => { const c = k.key || k.key_content; return c.includes('BEGIN') ? c : Buffer.from(c, 'base64').toString() })()
function token() {
  const b64 = (o) => Buffer.from(JSON.stringify(o)).toString('base64url'), t = Math.floor(Date.now() / 1000)
  const corpo = `${b64({ alg: 'ES256', kid: k.key_id, typ: 'JWT' })}.${b64({ iss: k.issuer_id, iat: t, exp: t + 900, aud: 'appstoreconnect-v1' })}`
  return `${corpo}.${crypto.sign('sha256', Buffer.from(corpo), { key: pem, dsaEncoding: 'ieee-p1363' }).toString('base64url')}`
}
async function api(metodo, caminho, corpo) {
  const r = await fetch('https://api.appstoreconnect.apple.com' + caminho, {
    method: metodo, headers: { Authorization: `Bearer ${token()}`, 'Content-Type': 'application/json' }, body: corpo ? JSON.stringify(corpo) : undefined })
  const txt = await r.text()
  if (!r.ok) throw new Error(`${metodo} ${caminho}: ${r.status} ${txt.slice(0, 600)}`)
  return txt ? JSON.parse(txt) : {}
}

async function enviarImagem(arquivo) {
  const bytes = fs.readFileSync(arquivo)
  const r = await api('POST', '/v1/appAssetLibraryImages', { data: { type: 'appAssetLibraryImages',
    attributes: { category: 'CREATIVE_ASSETS', fileName: path.basename(arquivo), fileSize: bytes.length },
    relationships: { assetLibrary: { data: { type: 'appAssetLibraries', id: APP } } } } })
  const img = r.data
  for (const op of img.attributes.uploadOperations) {
    const parte = bytes.subarray(op.offset, op.offset + op.length)
    const res = await fetch(op.url, { method: op.method, headers: Object.fromEntries(op.requestHeaders.map((h) => [h.name, h.value])), body: parte })
    if (!res.ok) throw new Error(`upload ${res.status}`)
  }
  await api('PATCH', `/v1/appAssetLibraryImages/${img.id}`, { data: { type: 'appAssetLibraryImages', id: img.id,
    attributes: { uploaded: true } } })
  return img.id
}

const versao = (await api('GET', `/v1/apps/${APP}/appStoreVersions?filter[appStoreState]=PREPARE_FOR_SUBMISSION&filter[platform]=IOS`)).data[0]
if (!versao) throw new Error('Nenhuma versão editável na App Store')
const locs = (await api('GET', `/v1/appStoreVersions/${versao.id}/appStoreVersionLocalizations?limit=50`)).data
const pedidos = process.argv.slice(2)
for (const loc of locs) {
  const locale = loc.attributes.locale
  if (pedidos.length && !pedidos.includes(locale)) continue
  const dir = path.join(PASTA, locale)
  if (!fs.existsSync(dir)) { console.log(`${locale}: sem arte, pulado`); continue }
  const atuais = (await api('GET', `/v1/appStoreVersionLocalizations/${loc.id}/placements?limit=50`)).data
  for (const [nome, tipo] of ARTES) {
    const f = path.join(dir, nome)
    if (!fs.existsSync(f)) continue
    // Substitui o que já houver nesse lugar.
    for (const p of atuais.filter((p) => p.attributes?.placementType === tipo)) await api('DELETE', `/v1/appAssetLibraryPlacements/${p.id}`)
    const img = await enviarImagem(f)
    await api('POST', '/v1/appAssetLibraryPlacements', { data: { type: 'appAssetLibraryPlacements', attributes: { placementType: tipo },
      relationships: { appStoreVersionLocalization: { data: { type: 'appStoreVersionLocalizations', id: loc.id } }, image: { data: { type: 'appAssetLibraryImages', id: img } } } } })
  }
  console.log(`ok ${locale}`)
}
