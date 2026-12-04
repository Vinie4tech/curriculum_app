#!/bin/sh
# Xcode Cloud: projeto apps/ios/Curriculo.xcodeproj, scheme Curriculo, ação Archive (iOS).
# Início automático pela tag ios/v<versao>-b<build> (config/app.json), ex.: ios/v2.0.0-b200.
# O .xcodeproj é gerado do project.yml (XcodeGen) e versionado só para o Xcode Cloud achar projeto, scheme e
# Package.resolved; aqui ele é regenerado, então dá para criar e mover arquivos sem um Mac.
set -eu
cd "${CI_PRIMARY_REPOSITORY_PATH:?CI_PRIMARY_REPOSITORY_PATH não definido}"
export HOMEBREW_NO_AUTO_UPDATE=1 HOMEBREW_NO_INSTALL_CLEANUP=1 HOMEBREW_NO_ENV_HINTS=1

if ! command -v node >/dev/null 2>&1; then
  brew install node >/dev/null
fi

# Tag de outra versão no commit errado geraria o build errado: para antes de baixar qualquer pacote.
# Início manual por branch não tem tag e segue com o que está em config/app.json.
esperada="ios/v$(node -p "require('./config/app.json').versao")-b$(node -p "require('./config/app.json').build")"
if [ -n "${CI_TAG:-}" ] && [ "$CI_TAG" != "$esperada" ]; then
  echo "Tag ${CI_TAG} não bate com config/app.json (esperada ${esperada})." >&2
  exit 1
fi
echo "Build ${esperada} (tag: ${CI_TAG:-nenhuma})"

node apps/ios/scripts/preparar.mjs

# Firebase: o plist entra por variável secreta do Xcode Cloud (base64), nunca pelo Git.
if [ -n "${GOOGLE_SERVICE_INFO_PLIST_B64:-}" ]; then
  printf '%s' "$GOOGLE_SERVICE_INFO_PLIST_B64" | base64 --decode > apps/ios/Config/GoogleService-Info.plist
  echo "GoogleService-Info.plist instalado"
elif [ -n "${CI_TAG:-}" ]; then
  # Build de loja sem Firebase perde Analytics e Crashlytics em silêncio: melhor falhar.
  echo "GOOGLE_SERVICE_INFO_PLIST_B64 não definida no workflow: build de loja sem Firebase." >&2
  exit 1
fi

if ! command -v xcodegen >/dev/null 2>&1; then
  brew install xcodegen >/dev/null
fi
(cd apps/ios && xcodegen generate --quiet)
echo "Projeto regenerado com $(xcodegen --version)"
