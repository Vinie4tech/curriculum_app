#!/bin/sh
# Xcode Cloud: projeto apps/ios/Curriculo.xcodeproj, scheme Curriculo, ação Archive (iOS).
# O .xcodeproj é gerado do project.yml (XcodeGen): dá para criar e mover arquivos sem um Mac.
set -eu
cd "${CI_PRIMARY_REPOSITORY_PATH:?CI_PRIMARY_REPOSITORY_PATH não definido}"

if ! command -v node >/dev/null 2>&1; then
  brew install node >/dev/null
fi
node apps/ios/scripts/preparar.mjs

# Firebase: o plist entra por variável secreta do Xcode Cloud (base64), nunca pelo Git.
if [ -n "${GOOGLE_SERVICE_INFO_PLIST_B64:-}" ]; then
  printf '%s' "$GOOGLE_SERVICE_INFO_PLIST_B64" | base64 --decode > apps/ios/Config/GoogleService-Info.plist
  echo "GoogleService-Info.plist instalado"
fi

if ! command -v xcodegen >/dev/null 2>&1; then
  brew install xcodegen >/dev/null
fi
(cd apps/ios && xcodegen generate --quiet)
echo "Projeto regenerado com $(xcodegen --version)"
