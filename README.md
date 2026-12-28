<p align="center">
  <img src="docs/images/banner.png" alt="ExLeitor — leitor Android para E-Hentai e ExHentai" width="920" />
</p>

<p align="center">
  <a href="https://github.com/fenix222fox-hash/exleitor/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/fenix222fox-hash/exleitor/ci.yml?branch=main&label=CI" alt="Status do CI"></a>
  <a href="https://github.com/fenix222fox-hash/exleitor/releases"><img src="https://img.shields.io/github/v/release/fenix222fox-hash/exleitor?include_prereleases&label=release" alt="Última release"></a>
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

O **ExLeitor** é um cliente Android para pesquisar, organizar e ler galerias do E-Hentai e do ExHentai. A interface usa Kotlin, Jetpack Compose e Material 3, com tema claro/escuro e cores dinâmicas.

As capturas abaixo ocultam as capas para preservar o conteúdo visual. O app é destinado a maiores de 18 anos.

## Capturas de tela

<p align="center">
  <img src="docs/screenshots/01-browse.jpg" alt="Busca e resultados, com capas censuradas" width="155" />
  <img src="docs/screenshots/02-popular.jpg" alt="Lista de populares, com capas censuradas" width="155" />
  <img src="docs/screenshots/03-library.jpg" alt="Biblioteca" width="155" />
  <img src="docs/screenshots/04-appearance.jpg" alt="Ajustes de aparência" width="155" />
</p>
<p align="center">
  <img src="docs/screenshots/05-reader.jpg" alt="Preferências do leitor" width="155" />
  <img src="docs/screenshots/06-downloads.jpg" alt="Downloads e dados" width="155" />
  <img src="docs/screenshots/07-about.jpg" alt="Sobre e links do projeto" width="155" />
</p>

## Recursos

- Busca por galerias, tags e artistas, com populares, filtros e buscas salvas
- Cards em lista ou grade, com miniaturas e atalho de favorito
- Detalhes da galeria com tags, metadados e prévia das páginas
- Leitor com zoom, modo horizontal ou contínuo, rolagem automática e retomada do progresso
- Biblioteca com favoritos, histórico, downloads, filtros e ordenação
- Downloads offline com pausa, retomada e exportação CBZ
- Login pelo formulário oficial e escolha entre E-Hentai e ExHentai
- Preferências de qualidade de imagem, aparência, idioma e armazenamento
- Ícone adaptativo com suporte a ícones temáticos

## Download

Os APKs publicados ficam em [Releases](https://github.com/fenix222fox-hash/exleitor/releases).

- Builds estáveis aparecem como release normal
- Builds de teste aparecem como **pre-release** e servem para validar mudanças antes da versão final

No Android, permita a instalação de apps dessa fonte se o sistema pedir. O pacote usa o `applicationId` `com.buddyapps.ehreader`.

## Compilar

Requisitos: JDK 17 e Android SDK com `platforms/android-36`, `build-tools/36.1.0` e `platform-tools`.

```bash
./gradlew assembleDebug
```

O APK de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`.

Para um release assinado, configure `keystore.properties` na raiz e rode:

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
  data/        rede, parser, Room, downloads e preferências
  domain/      modelos e contrato da fonte
  ui/          telas Compose, navegação e tema
docs/          seletores, capturas, changelog antigo e notas de versão
.github/       CI, release, templates de issue e de pull request
```

## Documentação

- [Changelog](CHANGELOG.md)
- [Como contribuir](CONTRIBUTING.md)
- [Notas da versão 1.7.0](docs/releases/release-notes-v1.7.0.md)
- [Seletores usados no parsing](docs/selectors.md)
- [Correções das versões anteriores](docs/fixes.md)
- [Logs de diagnóstico nas versões beta](docs/beta-diagnostics.md)

## Licença

O código-fonte original do ExLeitor é licenciado sob [Apache-2.0](LICENSE). Capturas, artes e conteúdo de terceiros são materiais ilustrativos e não fazem parte dessa concessão. Bibliotecas de terceiros mantêm suas próprias licenças.

> Este app é apenas um cliente de leitura. O acesso ao catálogo depende das regras e da disponibilidade dos sites de origem.

---

## English

**ExLeitor** is an Android reader for E-Hentai and ExHentai, built with Kotlin, Jetpack Compose, and Material 3.

- Download APKs from [Releases](https://github.com/fenix222fox-hash/exleitor/releases)
- Requires Android 8.0 or newer
- Build with JDK 17: `./gradlew assembleDebug`
- Licensed under [Apache-2.0](LICENSE)
- Adult content: the app is intended for users 18+

See the Portuguese sections above for features, screenshots, and project layout.
