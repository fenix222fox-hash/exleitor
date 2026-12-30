<p align="center">
  <img src="docs/images/app-icon.png" alt="Ícone do ExLeitor" width="128" />
</p>

<h1 align="center">ExLeitor</h1>

<p align="center">
  Leitor Android para E-Hentai e ExHentai, com Kotlin, Jetpack Compose e Material 3.
</p>

<p align="center">
  <a href="https://github.com/fenix222fox-hash/exleitor/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/fenix222fox-hash/exleitor/ci.yml?branch=main&label=CI" alt="Status do CI"></a>
  <a href="https://github.com/fenix222fox-hash/exleitor/releases/latest"><img src="https://img.shields.io/github/v/release/fenix222fox-hash/exleitor?label=release" alt="Última release estável"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/licen%C3%A7a-Apache--2.0-blue.svg" alt="Licença Apache 2.0"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.1">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0 ou superior">
</p>

<p align="center">
  <a href="https://github.com/fenix222fox-hash/exleitor/releases">Baixar APK</a>
  ·
  <a href="#english">English</a>
  ·
  <a href="CHANGELOG.md">Changelog</a>
  ·
  <a href="CONTRIBUTING.md">Contribuir</a>
</p>

O **ExLeitor** pesquisa, organiza e lê galerias do E-Hentai e do ExHentai. As capturas abaixo vêm do build de teste e têm capas e páginas censuradas. O app é destinado a maiores de 18 anos.

## Download

<p>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/fenix222fox-hash/exleitor"><img src="docs/images/badge-obtainium.png" alt="Get it on Obtainium" height="48" /></a>
  <a href="https://appteka.org/app/344r355027"><img src="https://img.shields.io/badge/Appteka-Download-2E7D32?style=for-the-badge&logo=android&logoColor=white" alt="Baixe no Appteka" height="48" /></a>
  <a href="https://t.me/exleitor"><img src="https://img.shields.io/badge/Telegram-Canal-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Canal no Telegram" height="48" /></a>
</p>

Os APKs ficam em [Releases](https://github.com/fenix222fox-hash/exleitor/releases). Também está no [Appteka](https://appteka.org/app/344r355027). Novas versões, notas e APKs também saem no canal do [Telegram](https://t.me/exleitor), com um grupo para dúvidas, bugs e sugestões. O selo do Obtainium abre o [Obtainium](https://github.com/ImranR98/Obtainium) e adiciona este repositório, para o app acompanhar as releases. O ExLeitor ainda não está listado no IzzyOnDroid.

- Builds estáveis aparecem como release normal
- Builds de teste aparecem como **pre-release**
- O arquivo segue o nome `ExLeitor-<tag>.apk`, por exemplo `ExLeitor-v1.8.1.apk`
- A 1.8.1 instala por cima da 1.8.0. Quem tem um build `1.8.1-test.*` precisa desinstalar uma vez antes de instalar. Exporte o backup em Ajustes, Downloads e dados, para manter favoritos.

No Android, permita a instalação de apps dessa fonte se o sistema pedir. O pacote usa o `applicationId` `com.buddyapps.ehreader`.

## Recursos

- Busca com histórico recente, buscas salvas com filtros e sugestão de tags
- Cards em lista ou grade, com favorito e data relativa
- Detalhes com tags agrupadas, data relativa e ações sem duplicar favorito e download
- Leitor horizontal, da direita para a esquerda ou contínuo, com zoom, zonas de toque e teclas de volume
- Pré-carga das páginas vizinhas, tela ligada durante a leitura e indicador de página
- Biblioteca com favoritos, histórico, downloads, filtros e ordenação
- Downloads offline com pausa, retomada e exportação CBZ
- Login pelo formulário oficial e escolha entre E-Hentai e ExHentai
- Verificação de atualização pelas releases do GitHub, com opção de incluir builds de teste
- Ícone adaptativo, splash e tema claro, escuro ou dinâmico

## Capturas de tela

As capas, miniaturas e a página do leitor estão pixeladas.

| Busca | Populares | Biblioteca |
| --- | --- | --- |
| <img src="docs/screenshots/01-search.jpg" alt="Busca com capas censuradas" width="180" /> | <img src="docs/screenshots/02-popular.jpg" alt="Populares com capas censuradas" width="180" /> | <img src="docs/screenshots/03-library.jpg" alt="Biblioteca vazia" width="180" /> |

| Detalhes | Leitor | Ajustes |
| --- | --- | --- |
| <img src="docs/screenshots/04-detail.jpg" alt="Detalhes da galeria com capa censurada" width="180" /> | <img src="docs/screenshots/05-reader.jpg" alt="Leitor com a página censurada" width="180" /> | <img src="docs/screenshots/06-settings.jpg" alt="Lista de ajustes" width="180" /> |

| Leitor nos ajustes | Aparência | Sobre | Downloads |
| --- | --- | --- | --- |
| <img src="docs/screenshots/07-reader-settings.jpg" alt="Ajustes do leitor" width="160" /> | <img src="docs/screenshots/08-appearance.jpg" alt="Aparência" width="160" /> | <img src="docs/screenshots/09-about.jpg" alt="Sobre" width="160" /> | <img src="docs/screenshots/10-downloads.jpg" alt="Downloads e dados" width="160" /> |

## Compilar

Requisitos: JDK 17 e Android SDK com `platforms/android-36`, `build-tools/36.1.0` e `platform-tools`.

```bash
./gradlew assembleDebug
```

O APK de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`.

Para um release assinado, configure `keystore.properties` na raiz, ou as variáveis `EXLEITOR_KEYSTORE_FILE`, `EXLEITOR_KEYSTORE_PASSWORD`, `EXLEITOR_KEY_ALIAS` e `EXLEITOR_KEY_PASSWORD`, e rode:

```bash
./gradlew assembleRelease
```

Testes e lint:

```bash
./gradlew testDebugUnitTest lintDebug
```

## Estrutura

```text
app/src/main/java/com/buddyapps/ehreader/
  data/        rede, parser, Room, downloads, atualização e preferências
  domain/      modelos e contrato da fonte
  ui/          telas Compose, navegação e tema
docs/          capturas, seletores, notas de versão e textos de distribuição
fastlane/      metadados Fastlane para lojas que leem essa estrutura
.github/       CI, release, templates de issue e de pull request
```

## Documentação

- [Changelog](CHANGELOG.md)
- [Como contribuir](CONTRIBUTING.md)
- [Notas da versão 1.8.1](docs/releases/release-notes-v1.8.1.md)
- [Notas da versão 1.8.0](docs/releases/release-notes-v1.8.0.md)
- [Notas da versão 1.7.0](docs/releases/release-notes-v1.7.0.md)
- [Seletores usados no parsing](docs/selectors.md)
- [Pedido de inclusão no IzzyOnDroid](docs/distribution/izzyondroid-request.md)
- [Textos de divulgação](docs/distribution/promo.md)

## Licença

O código-fonte original do ExLeitor é licenciado sob [Apache-2.0](LICENSE). Capturas e conteúdo de terceiros não fazem parte dessa concessão.

> Este app é apenas um cliente de leitura. O acesso ao catálogo depende das regras e da disponibilidade dos sites de origem.

---

## English

**ExLeitor** is an Android reader for E-Hentai and ExHentai, built with Kotlin, Jetpack Compose, and Material 3.

- Download APKs from [Releases](https://github.com/fenix222fox-hash/exleitor/releases), including pre-releases
- Also on [Appteka](https://appteka.org/app/344r355027)
- Telegram channel with every release, notes and APKs, plus a discussion group: [t.me/exleitor](https://t.me/exleitor)
- Add the repository in Obtainium with the badge in the Portuguese download section. ExLeitor is not listed on IzzyOnDroid.
- Requires Android 8.0 or newer
- Build with JDK 17: `./gradlew assembleDebug`
- Licensed under [Apache-2.0](LICENSE)
- Adult content: the app is intended for users 18+. README screenshots hide covers and reader pages.

See the Portuguese sections above for features, screenshots, and project layout.
