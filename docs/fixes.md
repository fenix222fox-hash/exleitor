# Correções da versão 1.0.1

Ordem executada, com `assembleDebug` após cada item. A suite `./gradlew test` passa ao final.

## 1. Faixa preta no rodapé

- `ui/navigation/EhNavHost.kt`: a `NavigationBar` permanece no `bottomBar` do `Scaffold`
  raiz; o conteúdo continua consumindo `innerPadding` via `Modifier.padding(padding)`.
  O Scaffold agora preenche a tela e usa `contentWindowInsets = WindowInsets(0, 0, 0, 0)`,
  para que a barra seja desenhada até a borda inferior sob o gesto do sistema.
- `ui/search/SearchScreen.kt`, `ui/popular/PopularScreen.kt`, `ui/library/LibraryScreen.kt`,
  `ui/gallery/GalleryDetailScreen.kt`, `ui/reader/ReaderScreen.kt`,
  `ui/settings/SettingsScreen.kt`: os Scaffolds internos também declaram
  `contentWindowInsets = WindowInsets(0, 0, 0, 0)`, eliminando o duplo padding dos
  insets do sistema que deixava uma faixa sem conteúdo no rodapé. Nenhuma tela
  recebe padding externo.

## 2. Downloads fora do cache/filesDir

- `data/repository/LibraryRepository.kt`: `getGalleryDownloadDir()` passa a usar
  `context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)/downloads/<gid>`.
  A resolução verifica disponibilidade/escrita e cai para `filesDir` se o
  armazenamento externo não estiver montado — não é preciso permissão de
  armazenamento para o diretório privado do app. `deleteDownload()` remove também
  o diretório legado. Novo `migrateLegacyDownloadFiles()` move/copia os arquivos
  antigos e reescreve o `localPath` no Room.
- `data/local/LibraryDao.kt`: `getAllDownloadedPages()` e `updatePageLocalPath()`
  para a migração e a reescrita da existência dos arquivos.
- `data/local/AppDatabase.kt`: versão do banco de 1 para 2.
- `di/AppModule.kt`: `Migration(1, 2)` reescreve o prefixo `localPath` de
  `filesDir/downloads/` para `getExternalFilesDir(PICTURES)/downloads/`.
- `EhReaderApp.kt`: dispara a migração dos arquivos em segundo plano no startup.

## 3. Login nos dois domínios

- `data/network/AuthRepository.kt`: faz um GET na página de login para obter os
  cookies de sessão, envia um POST real com `UserName`/`PassWord`/`CookieDate`,
  confirma os cookies `ipb_member_id`/`ipb_pass_hash`, verifica a sessão no
  E-Hentai lendo o nome da conta e visita o ExHentai para o cookie `igneous`
  (domínio separado). Falha no ExHentai não invalida a sessão do E-Hentai.
- `data/network/RequestCoordinator.kt`: `postForm()` aceita `origin`, envia
  `User-Agent`, `Referer`, `Origin` e `Upgrade-Insecure-Requests`.
- `data/network/PersistentCookieJar.kt`: cookies expirados são removidos e
  persistidos ao carregar; o jar continua gravando em `EncryptedSharedPreferences`.
- `data/parser/Selectors.kt` e `data/parser/EHentaiParser.kt`: novo seletor
  `ACCOUNT_NAME_LINK` e `parseAccountName()` para a verificação de sessão.
- `ui/settings/SettingsViewModel.kt`: novo `loginError` com a mensagem detalhada
  de falha.
- `ui/settings/SettingsScreen.kt`: erro visível em linha, indicador de progresso
  durante o login e estado de acesso ao ExHentai.
- `res/values/strings.xml`: strings em pt-BR para erros de login e acesso ao
  ExHentai (nenhum texto solto na UI).

## 4. Pager horizontal travado pelo zoom

- `ui/reader/ZoomablePage.kt`: `detectTransformGestures` foi substituído por um
  gesto próprio com `awaitEachGesture`. Com uma única figura e sem zoom, o evento
  **não é consumido**, então o `HorizontalPager` continua dono do arrasto
  horizontal. Pinça e pan (somente com `scale > 1`) consomem o gesto; duplo toque
  continua alternando 1x/2.5x.

## 5. Modo vertical

- `ui/reader/ReaderScreen.kt`: o modo contínuo é um `LazyColumn` com
  `rememberLazyListState`, altura de cada item pela proporção real da imagem e
  progresso preservado: ao entrar, rola para a última página lida e, ao rolar,
  salva `firstVisibleItemIndex + 1` no ViewModel/Room.
- `ui/reader/ZoomablePage.kt`: novo callback `onImageSize` (via `onSuccess` do
  Coil) que informa largura/altura para o cálculo da proporção.

## 6. Verificação de busca, tags e populares

- Nenhuma das mudanças anteriores tocou o fluxo de `SearchViewModel`,
  `PopularViewModel` ou a extração de tags. A suíte encontrou uma falha
  pré-existente: `parseGalleryList` não lia a contagem de páginas no layout
  compacto `.gl4c`.
- `data/parser/Selectors.kt`: `LIST_META_CONTAINER` agora inclui `.gl4c`.
  `./gradlew test` passa nos três testes do parser (lista/cursor, detalhe/tags
  e leitor/limite de requisições), e `assembleDebug` compila sem warnings.

## Build

- `versionName = 1.0.1`, `versionCode = 2`.
- O APK assinado da 1.0.1 foi gerado no checkout, mas a tag/release ainda não constava no GitHub. Essas correções passam a integrar o release 1.0.2.

# Revisão de bugs — 1.0.2

## Leitor, progresso e carregamento

- `ui/reader/ReaderScreen.kt`: sincroniza o pager horizontal após carregar o progresso do Room. O modo vertical espera até a página salva estar disponível antes de marcar a restauração como concluída; o progresso usa o número real da página e não o índice da lista. Falhas ao carregar blocos continuam visíveis com retry sem esconder as páginas já carregadas.
- `ui/reader/ReaderViewModel.kt`: mantém páginas e progresso em retries e refaz a requisição do bloco que falhou. Pré-carrega o próximo bloco a partir da página atual; no modo vertical carrega blocos sequenciais até a página salva, para que a rolagem contínua consiga alcançá-la. Salva progresso usando o resumo da galeria recebido pela rota.
- `ui/reader/ZoomablePage.kt`: entrega um `File` local ao Coil para imagens baixadas, mantendo URLs remotas para páginas online.

## Login

- `data/network/AuthRepository.kt`: verifica a sessão pela resposta HTTP do E-Hentai e pelos cookies de autenticação válidos. A leitura do nome no cabeçalho é opcional e usa o usuário digitado como fallback; falhas inesperadas aparecem como erro em vez de deixar a operação sem resultado. Cancelamento de tela não é tratado como falha de login.

## Versão e validação

- `app/build.gradle.kts`: versão 1.0.2, `versionCode = 3`.
- Nenhuma dependência nova foi necessária.
- `./gradlew testDebugUnitTest assembleDebug assembleRelease` passa; `apksigner verify` confirma a assinatura do APK da 1.0.2.


# Login, pasta de downloads e idioma — 1.0.3

- `ui/settings/LoginWebView.kt`: tela de login incorporada em WebView do Android para usar o formulário oficial; os cookies são lidos ao pedir verificação, sem ponte JavaScript e sem copiar senha para o app.
- `data/network/PersistentCookieJar.kt` e `AuthRepository.kt`: importa somente cookies de sessão permitidos, mantém no armazenamento criptografado do app e valida a sessão no E-Hentai; informa falha quando o site não autenticou.
- `ui/settings/SettingsScreen.kt` e `SettingsViewModel.kt`: remove os campos locais de usuário/senha, oferece login pelo site e escolha de pasta através do seletor de diretórios do Android com permissão persistente.
- `data/settings/SettingsRepository.kt`: salva a URI SAF selecionada.
- `data/repository/LibraryRepository.kt` e `data/download/GalleryDownloadWorker.kt`: cria diretórios/arquivos no destino SAF ou usa a pasta padrão privada; verifica, lê no leitor e exclui downloads por URI.
- `ui/reader/ZoomablePage.kt`: carrega imagens locais `content://` via URI, mantendo suporte aos caminhos `File` das versões existentes.
- `domain/model/Models.kt`, `ui/search/SearchViewModel.kt` e `SearchScreen.kt`: inclui seleção de idioma integrada à consulta e recomposição da lista; mantém o filtro de traduzidos.
- `strings.xml`, `libs.versions.toml` e `app/build.gradle.kts`: novos textos, dependência AndroidX DocumentFile e versão 1.0.3 (código 4).
- Testes novos cobrem geração de consultas de idioma e filtragem dos cookies importados; `testDebugUnitTest`, `assembleDebug` e `assembleRelease` passaram. A autenticação ao vivo requer login da conta no próprio dispositivo.


# Ícone do launcher — 1.0.4

- `app/src/main/res/drawable-nodpi/ic_launcher_art.jpg`: imagem enviada pelo usuário, recortada para remover a marca d'água fora do ícone.
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` e `ic_launcher_round.xml`: usam a nova arte no ícone adaptativo padrão e redondo.
- `app/src/main/res/drawable/ic_launcher_background.xml`: fundo branco que acompanha a arte.
- `app/build.gradle.kts`: versão 1.0.4, código 5.


# Biblioteca, ajustes e login em tela cheia — 1.1.0

- `ui/settings/SettingsScreen.kt`: abre o login em diálogo de tela inteira, com WebView expansível e botão de verificação fixo; acrescenta seleção de pasta, painel de armazenamento, limpeza de cache, backup/restauração JSON, idioma e controles avançados do leitor.
- `ui/library/LibraryScreen.kt` e `LibraryViewModel.kt`: adicionam aba Histórico, filtros por texto/idioma, ordenação, visualização em grade/lista, ações de estado vazio e seleção múltipla para remover/compartilhar favoritos, histórico e downloads. Downloads concluídos abrem em modo offline.
- `data/repository/LibraryRepository.kt`, `LibraryDao.kt` e `ReaderViewModel.kt`: calculam o espaço ocupado, removem downloads antigos, permitem abrir páginas locais sem iniciar requisições de rede e removem histórico selecionado.
- `ui/reader/ReaderScreen.kt` e `ZoomablePage.kt`: aplicam brilho de janela temporário, filtros de contraste/saturação, rolagem automática e bloqueio de rotação; restauram brilho/orientação ao sair.
- `data/network/AuthRepository.kt` e `PersistentCookieJar.kt`: informam prazo de sessão e permitem renovar/verificar a sessão.
- `data/download/DownloadNotificationHelper.kt`: respeita opções de avisos para conclusão e falha.
- `SettingsViewModel.kt`: mede/limpa armazenamento e cache, cria/restaura backup de favoritos, histórico e preferências.
- `MainActivity.kt` e `res/values-en/strings.xml`: aplicam o idioma selecionado à Activity e incluem traduções inglesas para as telas principais.
- `EhNavHost.kt` e `strings.xml`: conectam as ações de biblioteca, rótulos e navegação offline.
- `app/build.gradle.kts`: versão 1.1.0, `versionCode = 6`.
- `./gradlew testDebugUnitTest assembleDebug assembleRelease` passa; o APK release foi assinado e gerado em `app/build/outputs/apk/release/app-release.apk`.
