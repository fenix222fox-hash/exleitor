# ExLeitor 1.8.1

Versão estável. `versionCode` 55. Pacote `com.buddyapps.ehreader`.

**Arquivo:** `ExLeitor-v1.8.1.apk`

Esta versão usa a mesma chave de assinatura da 1.8.0 e instala por cima dela.

Quem usa um build `1.8.1-test.*` precisa exportar o backup e desinstalar o app uma vez antes de instalar a 1.8.1. Esses APKs de teste foram assinados com outra chave. O backup fica em Ajustes, Downloads e dados.

## Desde a 1.8.0

- O login pelo site fica legível no celular e mostra a página do fórum, inclusive o desafio do Cloudflare
- Os filtros avançados abrem numa folha com Aplicar filtros, e a grade da busca permanece visível
- A Busca ganha troca rápida de catálogo. Sem login, o ExHentai aparece com o aviso para entrar na conta
- Toque longo nas tags dos detalhes seleciona várias tags e busca todas juntas
- O filtro de idioma abre uma lista, com Todos primeiro
- As tags dos detalhes ficam mais contrastadas
- Populares mostra a última lista salva e atualiza em segundo plano
- Puxar para baixo atualiza a Busca, Populares e os favoritos da conta
- A próxima página carrega sozinha perto do fim da lista
- Uma busca sem resultados mostra a lista vazia. O site responde “No hits found”, e o app tratava isso como erro
- Falhas de busca passam a registrar a classe e o motivo no log, sem cookies
- Sair da conta registra logout. Uma falha não tratada grava a exceção no log de diagnóstico

## Instalação

1. Se o aparelho tem a 1.8.0, instale `ExLeitor-v1.8.1.apk` por cima
2. Se o aparelho tem um `1.8.1-test.*`, exporte o backup, desinstale e instale a 1.8.1
