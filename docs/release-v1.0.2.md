# ExLeitor 1.0.2

## Corrigido

- O leitor horizontal e o modo contínuo restauram a página salva depois que o Room termina de carregar.
- O modo vertical carrega os blocos anteriores necessários para alcançar a página salva e busca o bloco seguinte antes de chegar ao fim da lista.
- Tentar novamente preserva o que já foi carregado e refaz o bloco que falhou.
- Erros em blocos posteriores aparecem com ação de retry sem fechar as páginas já abertas.
- Imagens baixadas são abertas pelo Coil como arquivos locais.
- O login não depende de um único seletor de nome no cabeçalho; a sessão é conferida pelos cookies e pela resposta do E-Hentai, com tratamento de erro e cancelamento.

## Validação

- `./gradlew testDebugUnitTest assembleDebug assembleRelease`
- APK assinado verificado: `com.buddyapps.ehreader`, versão 1.0.2, `versionCode 3`.
- Nenhuma dependência nova.
