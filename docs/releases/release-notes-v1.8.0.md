# ExLeitor 1.8.0

Versão estável. `versionCode` 50. Pacote `com.buddyapps.ehreader`.

**Arquivo:** `ExLeitor-v1.8.0.apk`

Esta versão usa a mesma chave de assinatura da 1.7.0, 1.7.1 e 1.7.2, e instala por cima delas.

Quem usa a 1.6.3 ou um build `1.8.0-test.*` precisa exportar o backup e desinstalar o app uma vez antes de instalar a 1.8.0. Esses APKs foram assinados com outra chave. O backup fica em Ajustes, Downloads e dados.

## Correções

- Datas do E-Hentai são lidas em UTC e mostradas no fuso do aparelho, inclusive comentários e o tempo relativo
- A busca recolhe a barra e os filtros ao rolar, e não repete chips já selecionados
- A página de login cabe na largura da tela
- O leitor espera a URL da página, mostra um indicador enquanto a imagem carrega e, se falhar, mostra o erro e o botão Tentar novamente
- Pedidos de imagem cancelados não são tratados como falha de conexão
- Depois de entrar, abrir o ExHentai, sair e voltar ao E-Hentai, o leitor volta a carregar as imagens
- Ao sair, o app limpa os cookies da sessão, volta o catálogo para o E-Hentai e apaga o cache de imagens
- Sem login, uma galeria marcada como ExHentai abre pelo E-Hentai
- Só a tela de busca visível recarrega quando uma configuração muda

## Novidades

- Cores distintas para as 10 categorias
- Comentários nos detalhes da galeria, com autor, data local e nota
- Favoritos da conta E-Hentai nas pastas 0 a 9 da biblioteca
- Login manual com cookies `ipb_member_id`, `ipb_pass_hash` e `igneous`
- No leitor, salvar a página atual e tocar no indicador para ir a um número de página
- Botão nos detalhes para carregar a prévia só daquela galeria, mesmo com a prévia global desligada
- Coração de favorito também nos cartões de Populares
- Logs de diagnóstico em Ajustes, Downloads e dados, com exportação e limpeza. Na versão estável, “Salvar logs de diagnóstico” vem desligado. Cookies, senhas e cabeçalhos de autenticação são removidos antes de gravar.

## Instalação

1. Se o aparelho tem a 1.7.0, 1.7.1 ou 1.7.2, instale `ExLeitor-v1.8.0.apk` por cima
2. Se o aparelho tem a 1.6.3 ou um `1.8.0-test.*`, exporte o backup, desinstale e instale a 1.8.0
