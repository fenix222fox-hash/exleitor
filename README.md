<p align="center">
  <img src="docs/images/app-icon.png" alt="Ícone do ExLeitor" width="192" />
</p>

<h1 align="center">ExLeitor</h1>

<p align="center">Leitor Android para E-Hentai e ExHentai, feito em Kotlin, Jetpack Compose e Material 3.</p>

<p align="center">
  <a href="https://github.com/fenix222fox-hash/exleitor/releases/latest">⬇️ Baixar APK mais recente</a>
  · Android 8.0 ou superior
</p>

O app oferece busca e navegação por galerias, detalhes com tags, leitura com zoom e downloads para acesso offline. O parsing das páginas é implementado no próprio projeto com Jsoup.

## Telas

<p align="center">
  <img src="docs/screenshots/01-browse.jpg" alt="Busca e lista de galerias" width="220" />
  <img src="docs/screenshots/02-popular.jpg" alt="Galerias populares" width="220" />
  <img src="docs/screenshots/03-library.jpg" alt="Biblioteca" width="220" />
</p>

<p align="center"><em>Busca, populares e biblioteca</em></p>

<p align="center">
  <img src="docs/screenshots/04-appearance.jpg" alt="Ajustes de aparência e idioma" width="220" />
  <img src="docs/screenshots/05-reader.jpg" alt="Ajustes do leitor" width="220" />
  <img src="docs/screenshots/06-downloads.jpg" alt="Downloads, notificações e backup" width="220" />
</p>

<p align="center"><em>Ajustes: aparência, leitor e downloads</em></p>

## Recursos

- Busca por galerias, tags e artistas, além da lista de populares.
- Layout de galerias configurável: Compacto ou Estendido com miniaturas.
- Detalhes com capa, tags, artistas, tradutores e contagem de páginas.
- Leitor horizontal com zoom e modo contínuo vertical.
- Biblioteca com favoritos, histórico de leitura e downloads.
- Login pelo formulário oficial dentro do app e seleção entre E-Hentai e ExHentai.
- Pasta de downloads personalizada, preferências de leitura e backup da biblioteca.
- Nas versões beta, logs de diagnóstico exportáveis e compartilháveis, sem consultas, títulos, URLs ou dados de login.
- Interface em Material 3, cores dinâmicas e suporte a tema claro e escuro.

## Compilar

Requisitos: JDK 17 e Android SDK com `platforms/android-36`, `build-tools/36.1.0` e `platform-tools`.

```bash
./gradlew assembleDebug
```

O APK de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Para um release assinado, configure `keystore.properties` na raiz do projeto e rode `./gradlew assembleRelease`.

## Estrutura

- `app/src/main/java/com/buddyapps/ehreader/data/network` — OkHttp com cookies persistentes, User-Agent, referer, concorrência limitada, backoff e detecção de 429/403/503.
- `data/parser` — `Selectors.kt` centraliza os seletores; `EHentaiParser.kt` tem funções por tipo de página.
- `data/source` — `HentaiSource` e `EHentaiSource`, com páginas carregadas em blocos e cache de URLs resolvidas.
- `data/local`, `data/download` — Room (favoritos, histórico, progresso e downloads) e WorkManager.
- `ui/search`, `ui/popular`, `ui/gallery`, `ui/reader`, `ui/library`, `ui/settings` — telas com ViewModel e `StateFlow`.
- `ui/navigation` — navegação tipada com transição de container compartilhada entre card e detalhe.

## Documentação

- [Seletores usados no parsing](docs/selectors.md)
- [Correções das versões anteriores](docs/fixes.md)
- [Logs de diagnóstico nas versões beta](docs/beta-diagnostics.md)
- [Notas do release 1.1.7](docs/release-notes-v1.1.7.md)
- [Notas do release 1.1.6](docs/release-notes-v1.1.6.md)
- [Notas do release 1.1.3](docs/release-notes-v1.1.3.md)

## Licença

O código-fonte original do ExLeitor é licenciado sob [Apache-2.0](LICENSE). Capturas de tela, artes/imagens e conteúdo de terceiros são materiais ilustrativos e não fazem parte dessa concessão; bibliotecas de terceiros mantêm suas próprias licenças.

> Este app é apenas um cliente de leitura. O acesso ao catálogo depende das regras e da disponibilidade dos sites de origem. O conteúdo é destinado a maiores de 18 anos.
