<p align="center">
  <img src="docs/images/app-icon.png" alt="Ícone do ExLeitor" width="112" />
</p>

<h1 align="center">ExLeitor</h1>

<p align="center">Leitor Android para E-Hentai e ExHentai, feito com Kotlin, Jetpack Compose e Material 3.</p>

<p align="center">
  <a href="https://github.com/fenix222fox-hash/exleitor/releases/latest"><img src="https://img.shields.io/github/v/release/fenix222fox-hash/exleitor?label=release" alt="Última versão"></a>
  <a href="https://github.com/fenix222fox-hash/exleitor/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/fenix222fox-hash/exleitor/ci.yml?label=CI" alt="Status do CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/licen%C3%A7a-Apache--2.0-blue.svg" alt="Licença Apache 2.0"></a>
</p>

<p align="center">
  <a href="https://github.com/fenix222fox-hash/exleitor/releases/latest">Baixar APK</a>
  · Android 8.0 ou superior
  · <a href="https://github.com/fenix222fox-hash">Perfil do desenvolvedor</a>
</p>

O ExLeitor pesquisa e organiza galerias, lê online ou offline e guarda o progresso de leitura. As capturas abaixo ocultam as capas para preservar o conteúdo visual.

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

- Busca por galerias, tags e artistas, com lista de populares e filtros.
- Cards compactos ou em grade, com miniaturas e atalho de favorito.
- Detalhes da galeria com tags, artistas, tradutores e contagem de páginas.
- Leitor com zoom, modo horizontal ou contínuo e retomada do progresso.
- Biblioteca com favoritos, histórico, downloads, filtros e ordenação.
- Downloads para leitura offline, pausa, retomada e exportação CBZ.
- Login pelo formulário oficial e escolha entre E-Hentai e ExHentai.
- Preferências de qualidade de imagem, aparência, idioma e armazenamento.
- Interface Material 3, tema claro/escuro e cores dinâmicas.
- Ícone adaptativo com suporte a ícones temáticos.

## Compilar

Requisitos: JDK 17 e Android SDK com `platforms/android-36`, `build-tools/36.1.0` e `platform-tools`.

```bash
./gradlew assembleDebug
```

O APK de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Para gerar um release assinado, configure `keystore.properties` na raiz e rode `./gradlew assembleRelease`.

Testes e lint:

```bash
./gradlew testDebugUnitTest lintDebug
```

## Estrutura

- `app/src/main/java/com/buddyapps/ehreader/data` — rede, parser, Room, downloads e preferências
- `app/src/main/java/com/buddyapps/ehreader/domain` — modelos e contrato da fonte
- `app/src/main/java/com/buddyapps/ehreader/ui` — telas Compose, navegação e tema
- `docs/` — seletores, correções, capturas e notas de versão

## Documentação

- [Notas da versão 1.7.0](docs/releases/release-notes-v1.7.0.md)
- [Seletores usados no parsing](docs/selectors.md)
- [Correções das versões anteriores](docs/fixes.md)
- [Logs de diagnóstico nas versões beta](docs/beta-diagnostics.md)

## Licença

O código-fonte original do ExLeitor é licenciado sob [Apache-2.0](LICENSE). Capturas, artes e conteúdo de terceiros são materiais ilustrativos e não fazem parte dessa concessão; bibliotecas de terceiros mantêm suas próprias licenças.

> Este app é apenas um cliente de leitura. O acesso ao catálogo depende das regras e da disponibilidade dos sites de origem. Conteúdo destinado a maiores de 18 anos.
