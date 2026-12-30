# ExLeitor 1.8.0-test.1

Build de teste. `versionCode` 47. Pacote `com.buddyapps.ehreader`.

**Arquivo:** `ExLeitor-v1.8.0-test.1.apk`

Este APK de teste é montado pelo workflow de pre-release com a assinatura de debug. Ele não instala por cima da 1.7.2. Para testar, use outro aparelho ou desinstale a versão estável antes. Exporte o backup antes de desinstalar.

## Como exportar os logs

1. Abra Ajustes, Downloads e dados
2. Em Logs de diagnóstico, deixe "Salvar logs de diagnóstico" ligado
3. Toque em Exportar logs e salve ou compartilhe o arquivo `.txt`

Os logs removem cookies, senhas e cabeçalhos de autenticação.

## Correções

- Datas do E-Hentai são lidas em UTC e convertidas para o fuso do aparelho, inclusive o tempo relativo
- Em Buscar, a barra e os filtros recolhem ao rolar para baixo e voltam ao rolar para cima
- Chips de filtro já selecionados na linha principal não aparecem de novo abaixo
- Cada categoria tem uma cor própria
- O login no navegador interno cabe na largura da tela
- Tamanhos em Downloads e dados usam GB quando passam de 1024 MB
- Tamanho do arquivo nos detalhes usa o decimal do idioma
- Populares ganhou o coração de favorito

## Novidades

- Comentários da galeria, com autor, horário local e nota
- Favoritos da conta E-Hentai em Biblioteca, com pastas 0 a 9
- Entrar com cookies em Conta e login
- No leitor, salvar a página em Imagens e tocar no indicador para ir a uma página
- Nos detalhes, "Carregar prévia das páginas" quando a opção global está desligada
