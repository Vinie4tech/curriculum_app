#!/usr/bin/env node
/**
 * Gate de ATS (docs/PLANO-REVIVAL.md, 6.1). Para cada currículo de shared/samples e cada modelo:
 *   1. gera o PDF com o Chrome headless a partir do MESMO shared/render usado pelos apps;
 *   2. extrai o texto com pdftotext e confere: títulos das seções presentes e na ordem certa, campos proibidos
 *      pelo perfil ausentes, campos esperados presentes e número de páginas;
 *   3. roda o verificador e o texto puro dentro do navegador (--dump-dom) e confere que não há erro.
 *
 *   node tools/render-gate/gate.mjs                 todos os exemplos × todos os modelos
 *   node tools/render-gate/gate.mjs mike-us         só um exemplo
 * Saída em tools/render-gate/saida/ (PDF e TXT para olhar). Falha com código 1.
 * Requer google-chrome (ou CHROME=/caminho) e pdftotext/pdfinfo (poppler-utils).
 */
import { execFileSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import vm from 'node:vm'

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')
const SHARED = path.join(RAIZ, 'shared')
const SAIDA = path.join(RAIZ, 'tools/render-gate/saida')
const CHROME = process.env.CHROME || 'google-chrome'
const MODELOS = ['classic', 'modern', 'compact', 'tabular', 'executive']

const ler = (f) => JSON.parse(fs.readFileSync(f, 'utf8'))
const profiles = ler(path.join(SHARED, 'profiles.json'))
const presets = ler(path.join(SHARED, 'presets.json'))
// O mesmo motor dos apps, carregado no Node só para as funções puras (ordem das seções).
const motor = {}
vm.runInNewContext(fs.readFileSync(path.join(SHARED, 'render/curriculo.js'), 'utf8'), { window: motor })

/** Mesma cadeia de reserva dos apps: idioma → (pt-PT → pt-BR) → en. */
export function cadeia(tag) {
  const c = [tag]
  if (tag === 'pt-PT') c.push('pt-BR')
  c.push('en')
  return [...new Set(c)]
}
function textos(tag, parte) {
  const r = {}
  for (const t of cadeia(tag).reverse()) {
    const f = path.join(SHARED, 'i18n', `${t}.json`)
    if (fs.existsSync(f)) Object.assign(r, ler(f)[parte] || {})
  }
  return r
}

/** O que cada persona tem de mostrar (e esconder) no PDF. */
const ESPERADO = {
  'mike-us': { paginasMax: 1, ausentes: ['1987', 'Married', 'Date of birth'], presentes: ['Michael Turner', '$18M', 'linkedin.com/in/michaelturner'] },
  'ana-br': { paginasMax: 2, ausentes: ['CPF', 'RG'], presentes: ['Ana Carolina Souza', 'Cargo pretendido', 'CNH'] },
  'joao-pt': { paginasMax: 2, ausentes: [], presentes: ['NIF', '123 456 789', 'Autorização de residência'] },
  'lukas-de': { paginasMax: 2, ausentes: [], presentes: ['Lebenslauf', 'Stuttgart, ', '21.07.1993'] },
  'dmitri-ru': { paginasMax: 2, ausentes: [], presentes: ['от 350 000', 'Дмитрий Иванов'] },
  'omar-eg': { paginasMax: 2, ausentes: [], presentes: ['Egyptian', 'Completed'] },
  'omar-eg-ar': { paginasMax: 2, ausentes: [], presentes: ['عمر حسن'] },
}

function prepararPasta() {
  fs.rmSync(SAIDA, { recursive: true, force: true })
  fs.mkdirSync(SAIDA, { recursive: true })
  for (const f of ['curriculo.js', 'curriculo.css']) fs.copyFileSync(path.join(SHARED, 'render', f), path.join(SAIDA, f))
  // Sem a CSP do index.html: o Chrome trata file:// como origem opaca e bloquearia o dados-*.js.
  fs.writeFileSync(path.join(SAIDA, 'base.html'), fs.readFileSync(path.join(SHARED, 'render/index.html'), 'utf8').replace(/<meta http-equiv="Content-Security-Policy"[^>]*>\n/, ''))
}

function pagina(nome, payload, extra) {
  const js = `window.__P = ${JSON.stringify(payload)};\n${extra}`
  fs.writeFileSync(path.join(SAIDA, `${nome}.js`), js)
  const html = fs.readFileSync(path.join(SAIDA, 'base.html'), 'utf8').replace('<script src="curriculo.js"></script>', `<script src="curriculo.js"></script>\n<script src="${nome}.js"></script>`)
  const f = path.join(SAIDA, `${nome}.html`)
  fs.writeFileSync(f, html)
  return f
}

const chrome = (args) => execFileSync(CHROME, ['--headless=new', '--disable-gpu', '--no-sandbox', '--allow-file-access-from-files', '--virtual-time-budget=3000', ...args], { stdio: ['ignore', 'pipe', 'pipe'], maxBuffer: 32 << 20 }).toString()

const falhas = []
const filtro = process.argv[2]
prepararPasta()

for (const arq of fs.readdirSync(path.join(SHARED, 'samples')).filter((f) => f.endsWith('.json')).sort()) {
  const id = arq.replace(/\.json$/, '')
  if (filtro && id !== filtro) continue
  const resume = ler(path.join(SHARED, 'samples', arq))
  const lang = resume.meta.resumeLanguage
  const labels = textos(lang, 'resume')
  const ui = textos('pt-BR', 'ui')
  const esperado = ESPERADO[id] || { presentes: [], ausentes: [] }
  const perfil = profiles.profiles.find((p) => p.id === resume.meta.country)
  const preset = presets.presets.find((p) => p.id === resume.meta.area) || {}
  const ordem = motor.Curriculo.ordemSecoes(perfil.sectionOrder || profiles.default.sectionOrder, preset.skillsFirst, resume.meta.level)

  for (const modelo of [resume.meta.template, ...MODELOS.filter((m) => m !== resume.meta.template)]) {
    const nome = `${id}-${modelo}`
    const r = { ...resume, meta: { ...resume.meta, template: modelo } }
    const payload = { resume: r, profiles, presets, labels, ui, nomePais: resume.meta.country, hoje: '2026-12-04', vaga: 'Kotlin Jetpack Compose CI/CD Kubernetes Scrum English' }
    const erro = (m) => falhas.push(`${nome}: ${m}`)

    // 1. PDF
    const pdf = path.join(SAIDA, `${nome}.pdf`)
    chrome(['--no-pdf-header-footer', `--print-to-pdf=${pdf}`, 'file://' + pagina(nome, payload, 'window.__R = Curriculo.chamar("renderizar", window.__P);')])
    // Sem as marcas invisíveis de direção (RLE/PDF/LRM) que o pdftotext insere em texto da direita para a esquerda.
    const txt = execFileSync('pdftotext', ['-enc', 'UTF-8', pdf, '-']).toString().replace(/[\u200e\u200f\u202a-\u202e\u2066-\u2069]/g, '')
    fs.writeFileSync(pdf.replace(/\.pdf$/, '.txt'), txt)
    const paginas = +/Pages:\s+(\d+)/.exec(execFileSync('pdfinfo', [pdf]).toString())[1]
    const normal = txt.replace(/\s+/g, ' ')

    // 2. Títulos (linha inteira, sem diferenciar maiúsculas) na ordem do perfil
    const linhas = txt.split('\n').map((l) => l.trim().toLocaleLowerCase(lang))
    const minusc = normal.toLocaleLowerCase(lang)
    let pos = -1
    for (const sec of ordem) {
      const t = labels[`section.${sec}`]
      const i = linhas.indexOf(t.toLocaleLowerCase(lang))
      if (i < 0) { if (['work', 'education'].includes(sec)) erro(`título "${t}" não extraído`); continue }
      if (i < pos) erro(`seção "${t}" fora de ordem`)
      pos = Math.max(pos, i)
    }
    for (const p of esperado.presentes) if (!minusc.includes(p.toLocaleLowerCase(lang))) erro(`falta "${p}" no texto extraído`)
    for (const a of esperado.ausentes) if (normal.includes(a)) erro(`"${a}" não deveria aparecer (perfil ${resume.meta.country})`)
    if (esperado.paginasMax && paginas > esperado.paginasMax && modelo !== 'executive') erro(`${paginas} páginas (máximo ${esperado.paginasMax})`)

    // 3. Verificador, texto e comparação com a vaga, no navegador
    const dom = chrome(['--dump-dom', 'file://' + pagina(nome + '-api', payload,
      `document.addEventListener('DOMContentLoaded', function () {
         var out = { verificar: JSON.parse(Curriculo.chamar('verificar', window.__P)), texto: JSON.parse(Curriculo.chamar('texto', window.__P)), vaga: JSON.parse(Curriculo.chamar('compararVaga', window.__P)) };
         var pre = document.createElement('pre'); pre.id = 'resultado'; pre.textContent = JSON.stringify(out); document.body.appendChild(pre);
       });`)])
    const m = /<pre id="resultado">([\s\S]*?)<\/pre>/.exec(dom)
    if (!m) { erro('API não respondeu'); continue }
    const api = JSON.parse(m[1].replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&amp;/g, '&'))
    for (const [k, v] of Object.entries(api)) if (v.erro) erro(`${k}: ${v.erro}`)
    if (api.texto?.texto && !api.texto.texto.includes(resume.basics.name)) erro('texto puro sem o nome')
    if (api.verificar?.itens?.some((i) => i.nivel === 'erro')) erro('verificador acusa erro: ' + api.verificar.itens.filter((i) => i.nivel === 'erro').map((i) => i.id).join(', '))
    if (api.verificar?.itens?.some((i) => i.texto.startsWith('ats.'))) erro('mensagem do verificador sem tradução')

    const situacao = falhas.some((f) => f.startsWith(nome + ':')) ? '✗' : '✓'
    console.log(`${situacao} ${nome.padEnd(26)} ${paginas} pág.  ATS ${String(api.verificar?.pontuacao).padStart(3)}  vaga ${api.vaga?.percentual}%`)
  }
}

if (falhas.length) {
  console.error('\nFalhas:\n' + falhas.map((f) => '  ' + f).join('\n'))
  process.exit(1)
}
console.log('\nGate de ATS: tudo certo.')
