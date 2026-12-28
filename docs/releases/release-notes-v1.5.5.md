## ExLeitor 1.5.5 (versionCode 29)

Correções da auditoria v1.5.3 (issues restantes):

### Corrigido
- **#16 — Download HTTP 206 incompleto tratado como concluído:** `GalleryDownloadWorker` agora valida o `Content-Range` total; uma subfaixa parcial não fecha a página como se estivesse completa.
- **#21 — Fallback sem Range repete indefinidamente:** `downloadImageToStorage` limita a retomada sem Range a no máximo uma tentativa; depois retorna erro tipado (`FAILED`).
- **#22 — Limite de 150 MiB vira retry de rede:** `IOException` do limite de tamanho virou `SourceException` não-transiente → download marcado `FAILED` e informado ao usuário (não `Result.retry()`).
- **#20 — Migração 4→5 perde origem EX_HENTAI:** `addDownloadSourceSite` faz backfill de `sourceSite` a partir de `galleries.sourceSite` após adicionar a coluna.
- **#25 — Retry offline fica em Loading sem trabalho:** `ReaderViewModel.retry()` não publica `Loading` quando `offlineOnly` e não há arquivos locais (não inicia trabalho remoto).
- **#23 — Paginação mistura filtro editado com cursor anterior:** `SearchViewModel` mantém um snapshot do filtro aplicado associado ao cursor; `loadMore` usa o snapshot até um novo submit/refresh.

### Build
- APK assinado com a chave de release, `assembleRelease` + `lintVital` verde.
- Código no `main` (commit `b31d1ee`).

### Ainda abertas
#17 (último bloco impede blocos intermediários) e #24 (rotas descartam sourceSite) aguardam correção.
