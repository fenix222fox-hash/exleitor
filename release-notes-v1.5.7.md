## ExLeitor 1.5.7 (versionCode 31)

Correção de crash na tela de detalhes da galeria.

### Corrigido
- **Tela de detalhes não abria / falha contínua:** o `GalleryDetailViewModel` havia perdido a chamada automática de `load()` no `init`, deixando a tela em estado de carregamento infinito e causando falha ao abrir qualquer galeria. O carregamento automático foi restaurado.

### Build
- APK assinado com a chave de release, `assembleRelease` + `lintVital` verde.
- Código no `main` (commit `4a2ea77`).
