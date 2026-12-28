# ExLeitor 1.7.0

## Correções

- Favorito e status de download na tela de detalhes passam a observar a galeria aberta.
- Deep links do ExHentai abrem o catálogo correto, inclusive sem barra no final da URL.
- Falha ao carregar mais em Populares não apaga a lista já carregada.
- Login pelo formulário do fórum deixa de ser tratado como redirecionamento de autenticação.
- ExHentai interrompe a operação quando a sessão não pode ser confirmada.
- Logout também limpa os cookies do WebView.
- Pausar um download não sobrescreve um download já concluído.
- Notificações de novas galerias não reiniciam o intervalo a cada abertura do app.
- Exportação CBZ funciona mesmo sem a linha da galeria na biblioteca.
- O leitor recebe os argumentos da rota de forma explícita e a rolagem automática chega ao fim da galeria.

## Interface

- Tema Material 3 com paleta própria e cores dinâmicas.
- Tipografia, cards, estados vazios e barra de navegação revisados.
- Novo ícone adaptativo, com camada monocromática para ícones temáticos.

## Repositório

- Notas de versão reunidas em `docs/releases`.
- CI passa a executar lint e publicar o APK de debug.
