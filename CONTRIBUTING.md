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

## Pull requests

- Descreva o problema e a mudança
- Inclua o que foi testado
- Atualize o `CHANGELOG.md` quando a mudança for visível para quem usa o app
- Capturas de tela devem ocultar capas e conteúdo adulto

## Código de conduta

Trate outras pessoas com respeito. Conteúdo ilegal, exploração de menores ou instruções para burlar autenticação de terceiros não serão aceitos.
