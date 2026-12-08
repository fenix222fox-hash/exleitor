<p align="center">
  <img src="docs/images/app-icon.png" alt="Ícone do ExLeitor" width="112" />
</p>

<h1 align="center">ExLeitor</h1>

<p align="center">Leitor Android para E-Hentai e ExHentai, desenvolvido com Kotlin, Jetpack Compose e Material 3.</p>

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

O ExLeitor permite pesquisar e organizar galerias, ler online ou offline e acompanhar o progresso de leitura. As capturas abaixo têm as capas ocultadas para preservar o conteúdo visual.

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

- Busca por galerias, tags e artistas; lista de populares e filtros.
- Cards compactos ou estendidos com miniaturas e ação rápida de favorito.
- Detalhes da galeria com tags, artistas, tradutores e contagem de páginas.
- Leitor com zoom, orientação horizontal ou contínua e retomada do progresso salvo.
- Biblioteca com favoritos, histórico, downloads, filtros e ordenação.
- Downloads para leitura offline, retomada e exportação CBZ.
- Login pelo formulário oficial e seleção entre E-Hentai e ExHentai.
- Preferências para qualidade de imagem, aparência, idioma e armazenamento.
- Interface Material 3, tema claro/escuro e cores dinâmicas.

## Compilar

Requisitos: JDK 17 e Android SDK com `platforms/android-36`, `build-tools/36.1.0` e `platform-tools`.

```bash
./gradlew assembleDebug
```

O APK de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Para gerar um release assinado, configure `keystore.properties` na raiz do projeto e rode `./gradlew assembleRelease`.

## Documentação

- [Notas da versão 1.6.1](release-notes-v1.6.1.md)
- [Seletores usados no parsing](docs/selectors.md)
- [Correções das versões anteriores](docs/fixes.md)
- [Logs de diagnóstico nas versões beta](docs/beta-diagnostics.md)

## Licença

O código-fonte original do ExLeitor é licenciado sob [Apache-2.0](LICENSE). Capturas, artes e conteúdo de terceiros são materiais ilustrativos e não fazem parte dessa concessão; bibliotecas de terceiros mantêm suas próprias licenças.

> Este app é apenas um cliente de leitura. O acesso ao catálogo depende das regras e da disponibilidade dos sites de origem. Conteúdo destinado a maiores de 18 anos.
