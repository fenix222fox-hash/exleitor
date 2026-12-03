# ExLeitor

Leitor Android para E-Hentai/ExHentai, escrito em Kotlin com Jetpack Compose e Material 3.
Busca, detalhe de galeria, leitor com zoom e downloads para leitura offline.
O parsing é próprio (Jsoup): a app não usa biblioteca de scraping pronta.

## Requisitos

- JDK 17
- Android SDK com `platforms/android-36`, `build-tools/36.1.0` e `platform-tools`
- Internet para o Gradle baixar as dependências na primeira compilação

## Compilar

```bash
./gradlew assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/app-debug.apk`.

Para gerar um release assinado, crie `keystore.properties` na raiz:

```properties
storeFile=release.jks
storePassword=...
keyAlias=exleitor
keyPassword=...
```

e rode:

```bash
./gradlew assembleRelease
```

## Estrutura

- `app/src/main/java/com/buddyapps/ehreader/data/network` — OkHttp com cookies persistentes, User-Agent, referer, concorrência limitada, backoff e detecção de 429/403/503.
- `data/parser` — `Selectors.kt` (todos os seletores) e `EHentaiParser.kt` (uma função por tipo de página).
- `data/source` — `HentaiSource` + `EHentaiSource` (blocos de 20 páginas e cache de URLs resolvidas).
- `data/local`, `data/download` — Room (favoritos, histórico, progresso, downloads) e WorkManager.
- `domain/model` — modelos, `UiState` e erros de fonte.
- `ui/search`, `ui/popular`, `ui/gallery`, `ui/reader`, `ui/library`, `ui/settings` — cada tela com ViewModel + `StateFlow`.
- `ui/navigation` — rotas tipadas (`@Serializable`) com transição de container compartilhada entre card e detalhe.

## Configuração

Em **Ajustes** é possível entrar com usuário/senha do ExHentai (credenciais em
`EncryptedSharedPreferences`), alternar entre E-Hentai e ExHentai, escolher
cor dinâmica/estática, modo claro/escuro, qualidade de imagem e modo de leitura.

## Documentação

Os seletores usados no parsing e o local onde aparecem estão em [docs/selectors.md](docs/selectors.md).

> Este app é apenas um cliente de leitura. O acesso ao catálogo depende das regras
> e da disponibilidade do site de origem, e o conteúdo é destinado a maiores de 18 anos.
