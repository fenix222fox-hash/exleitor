## ExLeitor 1.5.8 (versionCode 32)

Correção definitiva do crash ao abrir a tela de detalhes da galeria.

### Corrigido
- **App fecha com tela branca ao abrir uma galeria:** o `GalleryDetailViewModel` usava `checkNotNull(savedStateHandle.get<...>)` para `gid` e `token` no construtor. Como esses valores agora vêm como parâmetros diretos da rota (não pelo SavedStateHandle), o `checkNotNull` lançava exceção na criação da ViewModel, causando o crash contínuo reportado pelo Android. Os valores agora são inicializados com defaults seguros e populados via `loadGallery()` chamado pela tela após a composição.

### Build
- APK assinado com a chave de release, `assembleRelease` + `lintVital` verde.
- Código no `main` (commit `45c0fbe`).
