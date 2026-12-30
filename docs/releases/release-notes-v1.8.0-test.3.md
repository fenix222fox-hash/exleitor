# ExLeitor 1.8.0-test.3

Build de teste. `versionCode` 49. Pacote `com.buddyapps.ehreader`.

**Arquivo:** `ExLeitor-v1.8.0-test.3.apk`

## Correção

Depois de entrar, abrir o ExHentai, sair e voltar ao E-Hentai, o leitor mostrava "Falha ao carregar a imagem". A página da galeria e a URL da imagem eram resolvidas, mas o pedido da imagem falhava e o Coil não registrava o motivo.

Ao sair, o app agora limpa os cookies da sessão, volta o catálogo para o E-Hentai e apaga o cache de imagens e as URLs já resolvidas. Sem login, uma rota antiga do ExHentai abre pelo E-Hentai. O Referer da imagem segue o catálogo atual. Se a imagem falhar, o log passa a registrar host, status HTTP, tipo da resposta e a exceção, sem query, token ou cookie.

Telas de busca que ficaram na pilha não disparam mais uma busca cada vez que uma configuração muda. Só a tela visível recarrega.

## Instalação

Se a `1.8.0-test.2` foi instalada com outra chave de debug, o Android pode pedir para desinstalar antes. Exporte os logs antes, se ainda precisar deles.

## Como exportar os logs

1. Abra Ajustes, Downloads e dados
2. Em Logs de diagnóstico, toque em Exportar logs
