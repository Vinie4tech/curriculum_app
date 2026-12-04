# Plano: revival do Gerador de Currículo (nativo Android/iOS, base única, 20 idiomas)

**Data:** 04/12/2026
**Status:** proposta para revisão
**Referência de arquitetura:** `busao-app-core/docs/PLANO-APPS-NATIVOS.md` (mesmo modelo: contrato único + apps nativos que só renderizam)

## 0. Diagnóstico do app atual

| Área | Situação hoje | Problema |
|---|---|---|
| Stack | Quasar 2 + Cordova, Vue 3, webpack | Cordova está em fim de vida; WebView, sem cara de app nativo |
| Código | Tudo em `src/layouts/MainLayout.vue` (963 linhas): formulário em 6 passos + geração de PDF | Impossível evoluir sem reescrever |
| PDF | `jsPDF` desenhando texto em coordenadas fixas, A4 | Um único modelo, quebra de página manual, sem RTL (árabe), sem fontes cirílicas/CJK confiáveis |
| Idioma | Só pt-BR, textos fixos no template | Nada de i18n |
| Campos | Sexo, estado civil, CEP, bairro, pretensão salarial, "viajar pela empresa" | Muitos são **proibidos ou mal vistos** fora do Brasil (EUA, Reino Unido) e alguns até no Brasil (LGPD). Faltam: resumo profissional, skills, links, projetos, certificações, idiomas |
| ATS | Não existe preocupação | O motivo nº 1 de alguém procurar um app de currículo hoje |
| Loja | `com.vinie.curriculumapp`, versão 0.0.1, `versionCode 3` | **Manter o mesmo appId** no Android: preserva avaliações, histórico e quem já instalou |

Conclusão: vale reescrever do zero, mas mantendo o pacote da loja.

## 1. Pesquisa: o que é "currículo padrão de mercado" em 2026

### 1.1 Regras de ATS (valem em quase todo lugar)

As fontes concordam em ([Jobscan](https://jobscan.co/blog/20-ats-friendly-resume-templates/), [Enhancv](https://enhancv.com/blog/create-ATS-friendly-resume/), [Simplify](https://simplify.jobs/blog/how-to-write-ats-resume-2026)):

- **uma coluna**; layouts de duas colunas embaralham a ordem de leitura em boa parte dos parsers;
- fontes comuns (Arial/Calibri/Georgia/equivalentes livres), corpo 10–12 pt, títulos 14–16 pt;
- **títulos de seção convencionais** ("Experience", "Education", "Skills"), sem nomes criativos;
- sem tabelas, caixas de texto, ícones, gráficos de barras de skill, cabeçalho/rodapé com dados importantes;
- **PDF com texto real** (nunca imagem) ou DOCX; teste prático: copiar o texto do PDF e ver se a ordem faz sentido;
- datas explícitas e consistentes (`MM/AAAA` ou `mês AAAA`).

Isso define o produto: **todo modelo "ATS" do app é de uma coluna, texto real, títulos padrão**. Modelos "criativos" podem existir, mas com aviso.

### 1.2 Diferenças por país (o que muda de verdade)

| País | Nome do documento | Papel | Foto | Dados pessoais | Tamanho | Particularidades |
|---|---|---|---|---|---|---|
| 🇺🇸 EUA | Résumé | **Letter** | **Não** | Sem idade, sexo, estado civil, nacionalidade (anti-discriminação) | 1 pág. (até ~10 anos), 2 sênior | Resultados quantificados, verbos de ação, cidade/estado só |
| 🇧🇷 Brasil | Currículo | A4 | Opcional (tendência: sem) | Sem CPF/RG (LGPD); idade/estado civil em queda | 1–2 pág. | Objetivo/cargo no topo, LinkedIn, CNH quando relevante. Muitas vagas via Gupy/plataformas → **export em texto** |
| 🇵🇹 Portugal | Curriculum Vitae | A4 | Opcional, comum | NIF se tiver (mostra que já pode trabalhar), nacionalidade/autorização de residência | 1–2 pág. | Europass conhecido mas não obrigatório; brasileiro precisa trocar vocabulário (pt-PT) ([Santander](https://www.santander.pt/salto/curriculo-portugal), [Jobseeker](https://www.jobseeker.com/pt/curriculo/artigos/curriculo-portugal-portugues)) |
| 🇩🇪 Alemanha | Lebenslauf | A4 | Opcional, ainda comum no Mittelstand | Data de nascimento e nacionalidade ainda aparecem; nada obrigatório | 1–2 pág. | Tabular, cronologia reversa, datas exatas `MM/AAAA`, **sem lacunas**, linha final "Ort, Datum" + assinatura ([Make it in Germany](https://www.make-it-in-germany.com/en/working-in-germany/job/application/print), [How to Germany](https://www.how-to-germany.com/work/cv/)) |
| 🇷🇺 Rússia | Резюме | A4 | Comum (visto como plus) | Cidade, cidadania, disposição a mudar/viajar | 1–2 pág. | Estrutura "tipo hh.ru": **Желаемая должность** + salário desejado no topo, **Ключевые навыки** (7–12 tags), experiência com responsabilidades e conquistas ([hh.ru](https://hh.ru/article/301132), [Habr](https://habr.com/ru/articles/877270/)) |
| 🇪🇬 Egito | CV / السيرة الذاتية | A4 | Comum | Nacionalidade, **status militar** (homens: concluído/isento/adiado), estado civil comum | 1–2 pág. | Inglês domina em TI e multinacionais; árabe para setor local/público → **RTL obrigatório** e opção bilíngue ([Africarrières](https://africarrieres.com/egypt/en/guide/pratique/writing-cv), [resume-example](https://resume-example.com/cv/egypt-country)) |

Observação honesta: quase todas as fontes de 2026 são blogs de ferramentas de currículo; não há norma oficial de foto em nenhum desses países. Por isso o app trata essas regras como **recomendação com aviso**, nunca como bloqueio.

O "campo brasileiro" antigo `viajar pela empresa / trabalhar em outra cidade` não morre: vira o campo genérico **disponibilidade** (mudança, viagens, remoto, início), que é padrão na Rússia e útil no Brasil e no Egito.

## 2. Ideia central do produto

> **Preencha uma vez, gere o currículo certo para qualquer país, no idioma certo, aprovado por ATS.**

Três escolhas independentes (essa é a chave da internacionalização):

| Escolha | Exemplo | Afeta |
|---|---|---|
| **Idioma do app** | árabe | interface |
| **Idioma do currículo** | inglês | títulos das seções, formato de mês, textos-modelo |
| **Perfil de país** (mercado alvo) | Egito / Alemanha / "Internacional" | quais campos imprimir, foto, papel, ordem, avisos |

Um brasileiro indo para Portugal: app pt-BR → currículo pt-PT → perfil Portugal. Um egípcio de TI aplicando para a Alemanha: app ar → currículo en → perfil Alemanha.

O usuário guarda **todos** os dados que quiser num cadastro único; o perfil de país decide o que aparece no PDF e avisa ("Nos EUA, não inclua foto nem data de nascimento — removido deste currículo").

## 3. Arquitetura (espelhada no Busão)

Mesmo princípio do Busão: **o contrato é a única fonte de verdade**, os apps nativos só leem e renderizam. Aqui a "base única" tem quatro partes, todas em `packages/` e consumidas pelos dois apps.

```
packages/
  contract/        schema Zod do currículo (compatível com JSON Resume) → codegen Kotlin @Serializable e Swift Codable
  profiles/        perfis de país: <pais>.json (campos, foto, papel, ordem, avisos, nome do documento)
  presets/         presets de área: ti.json, saude.json, vendas.json… (seções, sugestões de skills, frases-modelo)
  templates/       modelos HTML + CSS (paged media), um por layout, mais fontes livres embutidas
  i18n/            strings da interface e dos currículos, 20 idiomas → gera strings.xml (Android) e .xcstrings (iOS)
  ats-rules/       regras do verificador ATS em JSON (mesmas nos dois apps)
apps/
  android/         Kotlin + Compose, multi-módulo (mesmo build-logic do Busão)
  ios/             Swift + SwiftUI, XcodeGen + CurriculoKit (SwiftPM)
tools/
  render-gate/     Playwright: renderiza todo template × idioma × perfil e roda o teste de ATS (seção 6)
store/
  metadata/<android|ios>/<locale>/   textos de loja nos 20 idiomas (fastlane, como no Busão)
legacy/
  quasar/          app atual congelado até o nativo substituir na Play
```

### 3.1 Android (igual ao Busão)

```
:app
:core:model          gerado do contract
:core:data           armazenamento local (arquivos JSON por currículo + DataStore), import/export
:core:render         WebView offscreen → PDF (PrintDocumentAdapter), DOCX, TXT
:core:designsystem   Material 3, tema, componentes do formulário
:core:ads            reaproveitado do Busão
:feature:onboarding  país → idioma do currículo → área → nível
:feature:editor      seções, listas reordenáveis, sugestões
:feature:templates   galeria com prévia ao vivo
:feature:ats         verificador e comparação com a vaga
:feature:export      PDF/DOCX/TXT, compartilhar, salvar
:feature:settings
```

### 3.2 iOS (igual ao Busão)

`CurriculoKit` (SwiftPM: modelo gerado, armazenamento, regras ATS, montagem do HTML) + app SwiftUI. PDF com `WKWebView` + `UIPrintPageRenderer` (A4/Letter paginado). Build pelo Xcode Cloud, como o Busão faz no Linux.

### 3.3 Decisão principal: como gerar o PDF igual nos dois sistemas

**Recomendação: modelos em HTML/CSS compartilhados, impressos pelo motor nativo de cada plataforma.**

- um único código de layout para Android, iOS (e web no futuro);
- PDF com **texto real e selecionável** (requisito do ATS);
- **árabe (RTL), cirílico, hindi, CJK** funcionam de graça pelo motor do navegador (`dir="rtl"`, shaping de fontes). Fazer isso à mão num gerador de PDF próprio é o maior risco técnico do projeto;
- a prévia no editor é o próprio HTML: o que o usuário vê é o que sai;
- quebra de página com CSS (`break-inside: avoid` por item de experiência).

Alternativa considerada: **Typst** compilado como biblioteca nativa (Rust + UniFFI). Tipografia melhor e saída determinística, mas adiciona ~15 MB e uma toolchain Rust nos dois builds. Fica como plano B se a paginação via WebView der problema.

Os modelos HTML são preenchidos por um template engine mínimo e lógico-zero (Mustache), cujas implementações existem em Kotlin e Swift; o HTML final é montado **dentro** do app, offline.

DOCX: gerado a partir do mesmo modelo de dados (um `document.xml` de uma coluna por template). TXT: texto limpo para colar em formulários (Gupy, hh.ru, Workday).

### 3.4 Dados e privacidade

- **100% offline, sem conta.** Currículo tem dado sensível; isso também é argumento de loja.
- Cada currículo é um arquivo JSON local; vários currículos (um por vaga), duplicar, "duplicar e traduzir".
- Backup/import em `.json` **compatível com JSON Resume** ([jsonresume.org](https://jsonresume.org/schema)), que é o padrão aberto conhecido. Extensões nossas ficam em `meta`/campos opcionais.
- Regra de evolução do schema igual à do Busão: MINOR só adiciona campo opcional; decodificação tolerante (`ignoreUnknownKeys`).

## 4. Modelo de dados (contrato v1)

Baseado no JSON Resume, com extensões para os perfis de país:

```jsonc
{
  "schemaVersion": "1.0",
  "meta": { "resumeLocale": "de-DE", "countryProfile": "DE", "areaPreset": "it", "template": "classic", "paper": "A4" },
  "basics": {
    "name": "", "headline": "", "email": "", "phone": "", "url": "",
    "location": { "city": "", "region": "", "countryCode": "" },
    "profiles": [{ "network": "LinkedIn", "url": "" }],
    "summary": "",
    "photo": null
  },
  "personal": {                      // só impresso quando o perfil de país permitir
    "birthDate": null, "nationality": null, "maritalStatus": null,
    "gender": null, "militaryStatus": null, "taxId": null,          // NIF (PT), nunca CPF/RG
    "drivingLicense": null, "workAuthorization": null
  },
  "target": { "position": "", "salary": null, "availability": { "relocate": null, "travel": null, "remote": null, "startDate": null } },
  "work":          [{ "name": "", "position": "", "location": "", "startDate": "2022-03", "endDate": null, "highlights": [] }],
  "education":     [{ "institution": "", "area": "", "studyType": "", "startDate": "", "endDate": "", "score": null }],
  "skills":        [{ "name": "Backend", "keywords": ["Kotlin", "PostgreSQL"] }],
  "languages":     [{ "language": "en", "fluency": "C1" }],       // CEFR, entendido no mundo todo
  "projects": [], "certificates": [], "awards": [], "publications": [], "volunteer": [], "references": []
}
```

Decisões:

- datas sempre `AAAA-MM`; o app formata conforme o idioma (`03/2022`, `März 2022`, `март 2022`, `مارس 2022`);
- idiomas em **CEFR (A1–C2) + nativo**, com rótulo traduzido;
- `personal` é separado para o perfil de país decidir campo a campo.

## 5. Perfis de país, presets de área e modelos

### 5.1 Perfil de país (`packages/profiles/<pais>.json`)

```jsonc
{
  "id": "DE",
  "documentName": { "de": "Lebenslauf", "en": "CV" },
  "paper": "A4",
  "photo": "optional",                   // forbidden | discouraged | optional | expected
  "personalFields": { "birthDate": "optional", "nationality": "optional", "maritalStatus": "discouraged", "gender": "hidden", "militaryStatus": "hidden" },
  "sectionOrder": ["summary", "work", "education", "skills", "languages", "certificates"],
  "dateStyle": "MM/YYYY",
  "pages": { "recommendedMax": 2 },
  "extras": { "signatureLine": true, "gapsWarning": true },
  "defaultTemplate": "tabular",
  "tips": ["de.tip.no_gaps", "de.tip.exact_dates"]
}
```

Perfis da primeira versão: **Internacional (padrão), EUA, Reino Unido, Canadá, Brasil, Portugal, Espanha, França, Alemanha/Áustria/Suíça (DACH), Itália, Rússia, Egito, Golfo (EAU/Arábia Saudita), Índia, México/LatAm**. "Internacional" = regras dos EUA com papel A4: o mais seguro para multinacional.

### 5.2 Presets de área (`packages/presets/`)

Cada preset define seções extras, ordem, sugestões de skills e **frases-modelo traduzidas** (com lacunas: "Reduzi ___ em ___% ao ___").

| Preset | O que muda |
|---|---|
| **TI / Tecnologia** | Skills agrupadas (linguagens, frameworks, cloud, ferramentas) logo após o resumo; **Projetos** com link; GitHub/portfólio no topo; certificações (AWS, Azure, Google). Nunca foto em perfil EUA/UK |
| Saúde | Registro profissional (licença/conselho), plantões, especializações |
| Engenharia / Indústria | Certificações de segurança, CNH/categoria de habilitação, normas |
| Vendas / Comercial | Metas e números em destaque, carteira, CRM |
| Administrativo / Finanças | Sistemas (ERP), idiomas, certificações |
| Educação | Disciplinas, níveis, publicações |
| Hotelaria / Serviços | Disponibilidade de turnos, idiomas em destaque |
| Primeiro emprego / Estudante | Educação primeiro, projetos acadêmicos, voluntariado, 1 página |
| Acadêmico / Pesquisa | CV longo: publicações, bolsas, congressos (fora do limite de páginas) |

### 5.3 Modelos (layouts)

| Modelo | ATS | Uso |
|---|---|---|
| **Clássico** | ✅ | Padrão para tudo. Uma coluna, títulos em versalete, sem cor |
| **Moderno** | ✅ | Uma coluna, cor de destaque nos títulos e uma linha fina |
| **Compacto** | ✅ | Júnior / 1 página, margens e espaçamento menores |
| **Tabular** | ✅ | DACH e Rússia: datas à esquerda, mas no **mesmo fluxo de texto** (não tabela), então o ATS lê em ordem |
| **Executivo** | ✅ | Sênior, 2 páginas, resumo + "principais resultados" |
| **Europass-like** | ✅ | Vagas públicas/instituições da UE |
| Criativo (2 colunas) | ⚠️ | Só para quem envia em mãos/design. Aviso explícito de ATS |

Todos com suporte a RTL e opção **bilíngue** (duas versões do mesmo currículo, uma em cada idioma, exportadas juntas — caso típico do Egito e do Golfo).

## 6. Formas práticas de chegar a um bom currículo

1. **Onboarding de 4 toques:** "Para onde você vai se candidatar?" (país) → idioma do currículo (sugerido pelo país) → área → nível (estudante, júnior, pleno, sênior). O app monta seções, ordem e modelo.
2. **Editor guiado por seção**, com exemplos reais da área e do idioma em cada campo, contador de caracteres e "dica do recrutador" do perfil do país.
3. **Banco de frases e verbos de ação** por idioma e área (o grande diferencial para quem não sabe escrever currículo). Offline, em JSON.
4. **Verificador ATS local** (sem IA, sem internet), regras em `packages/ats-rules`:
   - contato completo; e-mail com cara profissional;
   - datas faltando, sobrepostas ou fora de ordem; lacunas (aviso forte no perfil DE);
   - bullets sem número/resultado; bullets longos demais; primeira pessoa ("eu");
   - páginas acima do recomendado pelo perfil;
   - campos proibidos no perfil (foto/idade nos EUA);
   - modelo não ATS selecionado.
   Resultado: nota 0–100 + lista do que corrigir, com atalho para o campo.
5. **"Colar a vaga":** o usuário cola o anúncio, o app extrai palavras-chave (tokenização + stopwords por idioma + dicionário de skills) e mostra quais faltam no currículo. Local, sem IA.
6. **Duplicar e adaptar:** um currículo base, cópias por vaga. "Duplicar e traduzir": copia a estrutura, troca títulos e formatos, e marca os textos livres como "a traduzir".
7. **Exportar do jeito que a vaga pede:** PDF (A4/Letter automático), DOCX, TXT para colar, e compartilhar direto.
8. **Importar:** JSON Resume; depois, PDF do LinkedIn ("Salvar como PDF" tem estrutura estável e dá para parsear).
9. **Fase posterior, opcional:** IA para reescrever bullets e traduzir textos livres, via Worker na Cloudflare (mesma infra do Busão), sempre com consentimento explícito. Não é necessária para o MVP.

### 6.1 Gate de qualidade do PDF (como o gate de dados do Busão)

Em `tools/render-gate`, no CI, para cada **modelo × idioma × perfil** com currículos-fixture (um por persona da seção 8):

1. renderiza o HTML com Playwright em PDF (A4 e Letter);
2. extrai o texto com `pdftotext` e confere: todos os títulos presentes, **na ordem certa**, nenhum campo perdido, árabe e cirílico extraídos corretamente, número de páginas dentro do perfil;
3. compara screenshot com o snapshot aprovado (regressão visual).

Um modelo que quebra a leitura de ATS não sai na loja.

## 7. Os 20 idiomas

Escolhidos por tamanho de mercado de emprego, volume de buscas por "resume/CV maker" nas lojas e os países pedidos:

| # | Idioma | Locales | Observação |
|---|---|---|---|
| 1 | Inglês | en-US, en-GB | Letter vs A4, "résumé" vs "CV" |
| 2 | Português | pt-BR, pt-PT | Vocabulário diferente (pt-PT: "Habilitações", "Experiência Profissional", "Contactos") |
| 3 | Espanhol | es-ES, es-419 | |
| 4 | Francês | fr-FR | |
| 5 | Alemão | de-DE | |
| 6 | Italiano | it-IT | |
| 7 | Neerlandês | nl-NL | |
| 8 | Polonês | pl-PL | Cláusula RODO (consentimento de dados) no rodapé, padrão local |
| 9 | Russo | ru-RU | |
| 10 | Ucraniano | uk-UA | |
| 11 | Turco | tr-TR | |
| 12 | Árabe | ar | **RTL** em toda a interface e no PDF |
| 13 | Hindi | hi-IN | Na Índia o currículo costuma ser em inglês; o app em hindi ajuda o download |
| 14 | Indonésio | id-ID | |
| 15 | Vietnamita | vi-VN | |
| 16 | Tailandês | th-TH | |
| 17 | Japonês | ja-JP | O 履歴書 (rirekisho) tem formulário JIS próprio: modelo dedicado na fase 2 |
| 18 | Coreano | ko-KR | |
| 19 | Chinês simplificado | zh-Hans | |
| 20 | Romeno | ro-RO | |

Processo de tradução:

- fonte em `packages/i18n/source/{pt-BR,en}.json`; chaves estáveis (`section.work.title`, `tip.us.no_photo`);
- tradução inicial por LLM com glossário de RH por idioma (os títulos de seção precisam ser **os que o ATS e o recrutador local esperam**, não tradução literal);
- revisão humana ao menos dos títulos de seção, rótulos de dados pessoais e textos de loja (freelancer por idioma ou usuários nativos);
- o gerador escreve `values-<locale>/strings.xml` e `Localizable.xcstrings`; CI falha se faltar chave.

Fontes livres embutidas: Inter/Source Sans (latino e cirílico), Noto Sans Arabic, Noto Sans Devanagari, Noto Sans Thai, Noto Sans CJK (baixada sob demanda para não inflar o app).

## 8. Validação com as seis personas pedidas

| Persona | Escolhas | O que o app faz |
|---|---|---|
| **Dmitri, Rússia**, dev backend | App ru → currículo ru → perfil Rússia → TI → pleno | Topo com "Желаемая должность" e salário desejado opcional; "Ключевые навыки" como lista de 7–12 tags; cidade, cidadania, disposição a mudar; foto opcional. Export TXT para colar no hh.ru |
| **Ana, Brasil**, analista administrativa | App pt-BR → pt-BR → Brasil → Administrativo → júnior | Sem CPF/RG (aviso LGPD), foto desligada por padrão, objetivo no topo, CNH se marcar, 1 página. Modelo Clássico |
| **Mike, EUA**, gerente de vendas | App en-US → en-US → EUA → Vendas → sênior | **Letter**, sem foto/idade/estado civil (campos ocultos e avisados), resumo + bullets com números; verificador cobra métricas. Modelo Executivo |
| **João, Portugal** (ou brasileiro emigrando) | App pt-BR → **pt-PT** → Portugal → qualquer | Títulos em pt-PT, NIF opcional, autorização de residência, foto opcional, opção Europass-like |
| **Lukas, Alemanha**, engenheiro | App de → de → DACH → Engenharia | Modelo Tabular, datas `MM/YYYY`, alerta de lacunas, foto opcional 4,5×6, linha final "Ort, Datum" com assinatura |
| **Omar, Egito**, dev | App ar → **en** (ou bilíngue ar+en) → Egito → TI | Interface RTL; currículo em inglês com nacionalidade e status militar; versão árabe RTL opcional exportada junto |

Esses seis currículos viram as fixtures do gate da seção 6.1.

## 9. Monetização e loja

- Reaproveitar `core:ads` do Busão (AdMob + UMP). **Sem anúncio no editor**; banner na lista de currículos; intersticial só depois do export, no máximo 1 a cada 3 min.
- Gratuito: tudo que é ATS (Clássico, Moderno, Compacto, Tabular), PDF, TXT, verificador.
- Pro (compra única ou assinatura barata): sem anúncios, Executivo/Europass/Criativo, DOCX, "colar a vaga", currículos ilimitados, carta de apresentação.
- **ASO é o que mais vai mexer em downloads:** ficha da loja nos 20 idiomas, título com a palavra local ("Resume Builder", "Lebenslauf erstellen", "Конструктор резюме", "صانع السيرة الذاتية"), screenshots geradas automaticamente por idioma (o Busão já tem geradores de screenshot e fastlane).
- Android: **mesmo appId `com.vinie.curriculumapp`**, `versionCode` pulando para 100 para marcar a nova geração.

## 10. Fases

| Fase | Entrega | Critério de saída |
|---|---|---|
| **0. Base** | `packages/contract`, 3 perfis (Internacional, Brasil, EUA), preset TI e Administrativo, modelos Clássico e Moderno em HTML, `render-gate` rodando no CI | Os 3 perfis geram PDF correto no Playwright e passam no teste de ATS |
| **1. Android MVP** | Onboarding, editor, galeria, PDF, TXT, ATS básico; pt-BR, en, es | Publicado na Play no lugar do app Cordova (mesmo appId), teste interno → produção em etapas |
| **2. iOS MVP** | Paridade com o Android | TestFlight → App Store |
| **3. Mundo** | 20 idiomas, todos os perfis da 5.1, RTL, modelo Tabular, bilíngue, fichas de loja | Gate verde para as 6 personas; fichas publicadas nas 20 línguas |
| **4. Produtividade** | "Colar a vaga", duplicar e traduzir, DOCX, import JSON Resume/LinkedIn, Pro | Métricas de retenção e conversão |
| **5. Extra** | Carta de apresentação, rirekisho japonês, IA opcional via Worker, versão web (SEO, como o site do Busão) | — |

## 11. Riscos

| Risco | Mitigação |
|---|---|
| Paginação HTML → PDF diferente entre Android e iOS | Mesmas fontes embutidas, CSS de paged media simples, gate compara as duas saídas; plano B Typst |
| Tradução ruim de títulos de seção | Glossário de RH por idioma + revisão humana dos títulos antes da publicação |
| Regra de país errada ou desatualizada | Tudo é recomendação com aviso, nunca bloqueio; regras ficam em JSON (corrigir sem mexer em código) |
| Tamanho do app com fontes CJK | Download sob demanda só quando o idioma do currículo pede |
| Migrar quem já tem o app | O app antigo não salva dados de forma persistente útil; aviso na nota de versão é suficiente |

## 12. Decisões que preciso de você

1. Confirmar **HTML/CSS compartilhado + impressão nativa** como motor de PDF (recomendado) em vez de Typst.
2. Repositório: começar em `curriculum_app` (mover o Quasar para `legacy/`) ou criar um novo repo com o `build-logic` copiado do Busão?
3. Modelo de receita: anúncios + Pro (recomendado) ou só anúncios.
4. Existe versão iOS publicada hoje? Se sim, qual bundle ID (para manter, como no Android).
