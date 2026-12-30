# ExLeitor 1.8.0-test.2

Build de teste. `versionCode` 48. Pacote `com.buddyapps.ehreader`.

**Arquivo:** `ExLeitor-v1.8.0-test.2.apk`

Este APK de teste continua com a assinatura de debug. Ele não instala por cima da 1.7.2. Pode instalar por cima da 1.8.0-test.1, porque as duas usam a mesma chave de debug.

## Correção do leitor

No Moto G(20), o leitor ficava só com o fundo escuro. A lista de páginas e a URL da imagem eram resolvidas, e salvar a página funcionava. O Coil começava pela miniatura e cancelava esse pedido quando a URL final chegava. O retry tratava o cancelamento como falha de conexão, repetia o pedido já cancelado e a tela não mostrava carregamento nem erro.

Agora o leitor espera a URL da página, mostra um indicador enquanto a imagem carrega e, se falhar, mostra a mensagem e o botão Tentar novamente. Pedidos cancelados não são repetidos. Os logs de imagem registram o host, o código HTTP e a classe da exceção, sem query, token ou cookie.

## Como exportar os logs

1. Abra Ajustes, Downloads e dados
2. Em Logs de diagnóstico, toque em Exportar logs
