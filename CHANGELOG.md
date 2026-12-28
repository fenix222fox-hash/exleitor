# Changelog

Todas as mudanças relevantes deste projeto ficam registradas aqui.

O formato segue [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/), e o versionamento segue [SemVer](https://semver.org/lang/pt-BR/).

## [1.7.0-test.2] - 2026-12-28

### Alterado

- Ajustes passam a ser uma lista de seções, sem chips cortados
- Opções curtas usam botões segmentados; idioma abre um diálogo
- Conta mostra o estado da sessão com ícone e cor
- Biblioteca alinha título e ajustes na mesma barra
- Filtros da biblioteca ficam em uma linha, com folha inferior
- Estados vazios de Favoritos, Histórico e Downloads ganham ícone
- Chips selecionados e a barra inferior usam a mesma cor de destaque

## [1.7.0] - 2026-12-28

### Corrigido

- Favorito e status de download na tela de detalhes passam a observar a galeria aberta
- Deep links do ExHentai abrem o catálogo correto, inclusive sem barra no final da URL
- Falha ao carregar mais em Populares não apaga a lista já carregada
- Login pelo formulário do fórum deixa de ser tratado como redirecionamento de autenticação
- ExHentai interrompe a operação quando a sessão não pode ser confirmada
- Logout também limpa os cookies do WebView
- Pausar um download não sobrescreve um download já concluído
- Notificações de novas galerias não reiniciam o intervalo a cada abertura do app
- Exportação CBZ funciona mesmo sem a linha da galeria na biblioteca
- O leitor recebe os argumentos da rota de forma explícita
- A rolagem automática vertical chega ao fim da galeria

### Alterado

- Tema Material 3 com paleta própria e cores dinâmicas
- Tipografia, cards, estados vazios e barra de navegação revisados
- Novo ícone adaptativo, com camada monocromática
- README, changelog, templates de issue/PR e workflow de release

### Notas

- Builds de teste da 1.7.0 são publicados como pre-release até a versão final

## Versões anteriores

As notas das versões 1.5.5 a 1.6.3 estão em [`docs/releases`](docs/releases).
