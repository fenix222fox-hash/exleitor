# Como contribuir

Obrigado pelo interesse no ExLeitor.

## Antes de abrir um PR

1. Abra uma issue descrevendo o bug ou a melhoria
2. Crie um branch a partir de `main`
3. Mantenha o idioma da interface: português no `values/strings.xml` e inglês em `values-en`
4. Não commite `local.properties`, keystores, APKs ou arquivos gerados pelo build

## Ambiente

- JDK 17
- Android SDK com `platforms/android-36` e `build-tools/36.1.0`

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

O CI do GitHub Actions roda esses mesmos passos em pushes e pull requests para `main`.

## Assinatura da release estável

A release estável é assinada com o keystore de release. Não commite o arquivo nem as senhas.

O build lê, nesta ordem:

1. Variáveis de ambiente `EXLEITOR_KEYSTORE_FILE`, `EXLEITOR_KEYSTORE_PASSWORD`, `EXLEITOR_KEY_ALIAS` e `EXLEITOR_KEY_PASSWORD`
2. `keystore.properties` na raiz, com `storeFile`, `storePassword`, `keyAlias` e `keyPassword`

Sem esses valores, `assembleRelease` usa a assinatura de debug para o CI continuar funcionando. Esse APK não serve como atualização da versão estável.

No GitHub Actions, a tag estável (`v1.7.0`, sem sufixo) exige os secrets:

- `KEYSTORE_BASE64`: keystore em Base64
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

Tags com hífen, como `v1.7.0-test.1`, continuam publicando o APK de debug.

## Pull requests

- Descreva o problema e a mudança
- Inclua o que foi testado
- Atualize o `CHANGELOG.md` quando a mudança for visível para quem usa o app
- Capturas de tela devem ocultar capas e conteúdo adulto

## Código de conduta

Trate outras pessoas com respeito. Conteúdo ilegal, exploração de menores ou instruções para burlar autenticação de terceiros não serão aceitos.
