# Changelog

Todas as mudanças relevantes deste projeto ficam registradas aqui.

O formato segue [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/), e o versionamento segue [SemVer](https://semver.org/lang/pt-BR/).

## [1.8.1-test.4] - 2026-12-30

Build de teste.

### Corrigido

- Os filtros avançados abrem numa folha, e a grade da busca não fica cortada
- Sair da conta passa a registrar logout no log
- Uma falha não tratada grava a exceção no log de diagnóstico

## [1.8.1-test.3] - 2026-12-30

Build de teste.

### Corrigido

- Com os filtros avançados abertos, a grade da busca volta a usar a altura restante

### Adicionado

- Puxar para atualizar na Busca, em Populares e nos favoritos da conta
- A próxima página carrega sozinha ao chegar perto do fim da lista

## [1.8.1-test.2] - 2026-12-30

Build de teste.

### Corrigido

- O login pelo site volta a mostrar a página, inclusive o desafio do Cloudflare, com carregamento e nova tentativa
- A grade da busca ocupa o espaço até a barra inferior
- Sem login, o menu de catálogo mostra o ExHentai com o aviso para entrar na conta
- Na lista de idioma, a primeira opção diz Todos
- Filtros avançados e Limpar tudo ficam na mesma linha

## [1.8.1-test.1] - 2026-12-30

Build de teste.

### Corrigido

- O login pelo site fica legível no celular, sem precisar ampliar a página
- Nos filtros avançados, o teclado não esconde o botão Aplicar filtros, e a ação do teclado aplica os filtros
- As tags dos detalhes ficam mais contrastadas nos temas claro, escuro e AMOLED
- Populares mostra a última lista salva na hora e atualiza em segundo plano

### Adicionado

- Troca rápida de catálogo na barra da Busca. O ExHentai só aparece com a conta conectada. A troca limpa o cache de imagens
- Toque longo nas tags dos detalhes para selecionar várias e buscar juntas

## [1.8.0] - 2026-12-30

Versão estável. Instala por cima da 1.7.0, 1.7.1 e 1.7.2. Quem usa a 1.6.3 ou um build `1.8.0-test.*` precisa exportar o backup e desinstalar uma vez.

### Corrigido

- Datas do E-Hentai passam a ser lidas em UTC e mostradas no fuso do aparelho
- A busca recolhe a barra e os filtros ao rolar, e não repete chips já selecionados
- A página de login cabe na largura da tela
- O leitor espera a URL da página, mostra carregamento e, se a imagem falhar, mostra o erro e Tentar novamente
- Pedidos de imagem cancelados não são repetidos
- Ao sair, a sessão é limpa, o catálogo volta para o E-Hentai e o cache de imagens é apagado
- Sem login, uma galeria marcada como ExHentai abre pelo E-Hentai
- Só a tela de busca visível recarrega quando uma configuração muda

### Adicionado

- Cores distintas por categoria
- Comentários nos detalhes da galeria
- Favoritos da conta E-Hentai na biblioteca
- Login com cookies
- Salvar a página atual e ir para um número de página no leitor
- Botão para carregar a prévia só daquela galeria
- Logs de diagnóstico com exportação e limpeza, desligados por padrão na versão estável
- Coração de favorito também em Populares

## [1.7.2] - 2026-12-29

### Alterado

- A prévia das páginas nos detalhes vem desligada. O interruptor fica em Ajustes, Leitor.
- Com a prévia desligada, a grade não aparece e as miniaturas não são baixadas.

## [1.7.1] - 2026-12-28

### Alterado

- Detalhes da galeria: capa maior, categoria sob o título, uploader tocável e ação “Abrir no site”
- Tags no estilo do site, com o namespace numa coluna fixa e os chips ao lado
- A prévia das páginas vira uma grade, com carregamento, erro e “Ver todas”
- O botão principal diz “Ler” na primeira página e “Continuar” depois
- Avaliação em estrelas com número de votos, favoritos e data completa
- O botão de download mostra fila, porcentagem, pausa e “Baixado”

### Removido

- Chip de idioma duplicado e o cartão “Última leitura”

## [1.7.0] - 2026-12-28

Versão estável. A chave de assinatura mudou: quem usa a 1.6.3 ou um build de teste precisa desinstalar uma vez. Exporte o backup antes, em Ajustes, Downloads e dados.

### Adicionado

- Leitura da direita para a esquerda, zonas de toque, teclas de volume, pré-carga e indicador de página
- Histórico de busca, buscas salvas com filtros e sugestão de tags
- Verificação de atualização pelas releases do GitHub
- Splash na abertura e ícone adaptativo novo

### Alterado

- Redesign Material 3, Ajustes em lista de seções e Biblioteca alinhada
- Detalhes da galeria com tags agrupadas e ações sem duplicar favorito e download
- A abertura deixa de esperar cookies criptografados e o agendamento de avisos
- Importar backup mescla favoritos e progresso, em vez de substituir os dados atuais

### Corrigido

- Favorito e download na tela de detalhes observam a galeria aberta
- Deep links do ExHentai abrem o catálogo certo e não vazam para a navegação seguinte
- Pausar um download não sobrescreve um download concluído, e retomar funciona enquanto o worker anterior ainda cancela
- O progresso do leitor é gravado ao sair
- O atualizador só baixa APK do GitHub e confere pacote, certificado e versionCode
- Cookies do WebView são limpos ao concluir ou cancelar o login
- Senhas antigas salvas deixam de ser usadas
- O leitor carrega o bloco seguinte mesmo quando o total de páginas ainda é desconhecido
- Abrir Sobre não fecha mais o app

## [1.7.0-test.5] - 2026-12-28

### Adicionado

- Leitura da direita para a esquerda, zonas de toque, teclas de volume e pré-carga
- Histórico de busca, buscas salvas com filtros e sugestão de tags
- Verificação de atualização pelas releases do GitHub

### Corrigido

- A última linha de Downloads e dados não fica mais sob a barra de navegação
- Detalhes da galeria sem ações duplicadas, com idioma localizado e tags agrupadas
- README com o ícone novo e capturas censuradas do build de teste
- As teclas de volume viram a página no leitor, quando a opção está ligada

## [1.7.0-test.4] - 2026-12-28

### Corrigido

- Abrir Sobre não fecha mais o app: o cabeçalho usa um PNG, não o ícone adaptativo
- A abertura mostra a splash com o ícone em vez de uma tela escura vazia
- Cookies criptografados e o agendamento de avisos saem do caminho da primeira tela
- Populares usa a mesma barra de título da Biblioteca
- A última linha de Downloads e dados respeita a barra de navegação
- O controle de brilho desativado mostra “Brilho: Sistema”

## [1.7.0-test.3] - 2026-12-28

### Alterado

- Cards de Ajustes ficam contínuos, com divisórias finas
- Sliders usam a cor de destaque do app
- Leitor em tela cheia, com scrubber e botões de modo, rolagem e ajustes
- Brilho do sistema vira um interruptor; cache de disco usa tamanhos fixos
- Downloads e dados usam linhas de ação, com confirmação nas ações destrutivas
- Sobre mostra ícone, versão e links sem URL crua
- Cards da busca usam coração para favorito e data relativa
- Filtro da biblioteca fica na mesma linha da ordenação

## [1.7.0-test.2] - 2026-12-28

### Alterado

- Ajustes passam a ser uma lista de seções, sem chips cortados
- Opções curtas usam botões segmentados; idioma abre um diálogo
- Conta mostra o estado da sessão com ícone e cor
- Biblioteca alinha título e ajustes na mesma barra
- Filtros da biblioteca ficam em uma linha, com folha inferior
- Estados vazios de Favoritos, Histórico e Downloads ganham ícone
- Chips selecionados e a barra inferior usam a mesma cor de destaque

## [1.7.0-auditoria] - 2026-12-28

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
