#!/usr/bin/env node
// Escreve Config/App.generated.xcconfig a partir de config/app.json (fonte única de IDs, a mesma do Android).
// Rodado pelo ci_post_clone.sh no Xcode Cloud; rode à mão depois de mudar versão ou IDs.
import { readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const ios = join(dirname(fileURLToPath(import.meta.url)), '..');
const app = JSON.parse(readFileSync(join(ios, '../../config/app.json'), 'utf8'));
const ad = app.ios.admob;
// Só "//" é comentário em .xcconfig: a barra única dos IDs do AdMob passa como está.
const x = (v) => String(v ?? '');
const linhas = [
  '// Gerado por scripts/preparar.mjs a partir de config/app.json. Não edite.',
  `CURRICULO_BUNDLE_ID = ${app.ios.bundleId}`,
  `MARKETING_VERSION = ${app.versao}`,
  `CURRENT_PROJECT_VERSION = ${app.build}`,
  `DEVELOPMENT_TEAM = ${app.ios.team}`,
  `CURRICULO_LOJA_ADMOB_APP_ID = ${x(ad.appId)}`,
  `CURRICULO_LOJA_AD_BANNER = ${x(ad.banner)}`,
  `CURRICULO_LOJA_AD_INTERSTITIAL = ${x(ad.intersticial)}`,
  `CURRICULO_LOJA_AD_NATIVE = ${x(ad.nativo)}`,
  `CURRICULO_LOJA_AD_APP_OPEN = ${x(ad.appOpen)}`,
  `CURRICULO_LOJA_AD_REWARDED_INTERSTITIAL = ${x(ad.intersticialPremiado)}`,
  // Blocos de teste só para os formatos que têm unidade real (IDs oficiais do Google para iOS).
  `CURRICULO_TESTE_AD_NATIVE = ${ad.nativo ? 'ca-app-pub-3940256099942544/3986624511' : ''}`,
  `CURRICULO_TESTE_AD_APP_OPEN = ${ad.appOpen ? 'ca-app-pub-3940256099942544/5575463023' : ''}`,
  `CURRICULO_TESTE_AD_REWARDED_INTERSTITIAL = ${ad.intersticialPremiado ? 'ca-app-pub-3940256099942544/6978759866' : ''}`,
  '',
];
writeFileSync(join(ios, 'Config/App.generated.xcconfig'), linhas.join('\n'));
console.log(`Config/App.generated.xcconfig: ${app.ios.bundleId} ${app.versao} (${app.build})`);
