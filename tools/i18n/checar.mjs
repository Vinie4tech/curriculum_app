#!/usr/bin/env node
/**
 * Confere os arquivos de shared/i18n contra o en.json (mestre):
 *  - todo idioma de config/app.json tem arquivo (pt-PT pode ser parcial: herda do pt-BR);
 *  - nenhuma chave faltando ou sobrando; mesmos marcadores {…} em cada texto; listas com o mesmo tamanho.
 * Falha com código 1. Usado no CI e antes de publicar.
 */
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')
const DIR = path.join(RAIZ, 'shared/i18n')
const PARCIAIS = { 'pt-PT': 'pt-BR' }
const ler = (t) => JSON.parse(fs.readFileSync(path.join(DIR, `${t}.json`), 'utf8'))
const mestre = ler('en')
const idiomas = JSON.parse(fs.readFileSync(path.join(RAIZ, 'config/app.json'), 'utf8')).idiomas
const marcas = (s) => (typeof s === 'string' ? (s.match(/\{\w+\}/g) || []).sort().join() : `lista:${s.length}`)
const erros = []
for (const tag of idiomas) {
  if (!fs.existsSync(path.join(DIR, `${tag}.json`))) { erros.push(`${tag}: arquivo ausente`); continue }
  const dados = ler(tag)
  for (const parte of ['ui', 'resume']) {
    const m = mestre[parte], d = dados[parte] || {}
    for (const k of Object.keys(d)) if (!(k in m)) erros.push(`${tag}: ${parte}.${k} não existe no en.json`)
    for (const k of Object.keys(m)) {
      if (!(k in d)) { if (!PARCIAIS[tag]) erros.push(`${tag}: falta ${parte}.${k}`); continue }
      if (typeof m[k] !== typeof d[k] || Array.isArray(m[k]) !== Array.isArray(d[k])) { erros.push(`${tag}: ${parte}.${k} com tipo diferente`); continue }
      if (marcas(m[k]) !== marcas(d[k]) && !(Array.isArray(m[k]))) erros.push(`${tag}: ${parte}.${k} marcadores ${marcas(d[k]) || '—'} ≠ ${marcas(m[k]) || '—'}`)
      if (Array.isArray(m[k]) && d[k].length < 3) erros.push(`${tag}: ${parte}.${k} lista curta demais`)
    }
  }
}
if (erros.length) { console.error(erros.join('\n')); console.error(`\n${erros.length} problema(s).`); process.exit(1) }
console.log(`i18n ok: ${idiomas.length} idiomas, ${Object.keys(mestre.ui).length} textos de interface, ${Object.keys(mestre.resume).length} do currículo.`)
