## ExLeitor 1.5.6 (versionCode 30)

Redesign da tela de detalhes da galeria e correções de bugs da auditoria v1.5.3.

### Redesign da tela de detalhes (issue #27)
- **Cabeçalho compacto** — capa pequena (~100dp) à esquerda com título, autor/uploader e data ao lado. Sem texto sobreposto à imagem.
- **Linha de ações em ícones** — favoritar, histórico, monitorar e abrir no navegador, sempre visível abaixo do cabeçalho.
- **Chips de categoria e idioma** — em linha única abaixo das ações.
- **Metadados em grade de duas colunas** — idioma, uploader, data, favoritos, tamanho, páginas.
- **Tags clicáveis** — chip do namespace (somente leitura) + chip do valor (toca para buscar por essa tag).
- **BottomAppBar fixo** — botões "Ler" (destaque) + "Baixar" sempre visíveis durante a rolagem. O botão de download reflete o progresso (baixando/concluído/tamanho).
- **Pré-visualizações de página** mantidas com lazy loading.

### Corrigido
- **#17 — Último bloco impede carregar blocos intermediários no leitor:** `hasMore` controla apenas o prefetch sequencial; qualquer bloco dentro de `totalPages` pode ser carregado a qualquer momento.
- **#19 — Histórico/favorito remove metadados ainda usados por download:** `deleteGalleryIfUnreferenced` já preserva a galeria enquanto existir registro em `downloads`.
- **#24 — Rotas descartam o catálogo de origem da galeria:** `sourceSite` transportado em `EhRoute.Gallery` e `EhRoute.Reader`, threadado de Search/Popular/Library até o leitor.

### Build
- APK assinado com a chave de release, `assembleRelease` + `lintVital` verde.
- Código no `main` (commit `1b6b942`).

### Ainda abertas
Nenhuma das issues da auditoria v1.5.3 permanece aberta.
