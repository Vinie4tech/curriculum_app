# Xcode Cloud (iOS)

Build de loja pela tag `ios/v<versao>-b<build>`, com os valores de `config/app.json` (hoje `ios/v2.0.0-b200`).
O hook `apps/ios/ci_scripts/ci_post_clone.sh` recusa uma tag que não bata com o `config/app.json` do commit.

## Lançar uma versão

1. Suba `versao` e/ou `build` em `config/app.json` (o build precisa ser maior que o último enviado nessa versão).
2. `node apps/ios/scripts/preparar.mjs && (cd apps/ios && xcodegen generate)` e faça commit (inclui o `.xcodeproj`).
3. `git tag ios/v2.0.0-b200 && git push origin ios/v2.0.0-b200`

## Projeto versionado

`apps/ios/Curriculo.xcodeproj` é gerado do `project.yml`, mas fica no Git porque o Xcode Cloud precisa achar o projeto,
o scheme compartilhado `Curriculo` e o `Package.resolved` (sem ele o Xcode Cloud não resolve os pacotes SwiftPM).
O hook regenera o projeto a cada build. Depois de mudar `project.yml` ou versões de pacotes, rode `xcodegen generate`
e faça commit do resultado.

## Workflow (configurar uma vez no App Store Connect › Xcode Cloud)

- Produto: app `com.vinie.curriculumapp`, repositório `Vinie4tech/curriculum_app`.
- Projeto: `apps/ios/Curriculo.xcodeproj`, scheme `Curriculo`.
- Início: **Tag Changes**, padrão `ios/` (prefixo). Sem início por branch, para não gerar build a cada push.
- Ação: Archive, iOS, qualquer dispositivo, distribuição App Store Connect.
- Pós-ação: TestFlight (testes internos).
- Variável secreta `GOOGLE_SERVICE_INFO_PLIST_B64` = `base64 -i GoogleService-Info.plist`. Build por tag falha sem ela;
  build manual por branch segue sem Firebase.
