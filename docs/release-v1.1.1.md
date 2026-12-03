# ExLeitor 1.1.1

## Novidades

- A busca avançada aceita período de publicação com datas inicial e final no formato `AAAA-MM-DD`. Os resultados são filtrados pela data publicada exibida pelo site; o carregamento percorre até 10 páginas por tentativa e a paginação continua disponível.
- A opção de notificações de novidades agora agenda uma consulta periódica às galerias mais recentes a cada 12 horas, com rede disponível. A primeira consulta registra o ponto inicial sem disparar notificações antigas; a opção é reconciliada na inicialização e desligá-la cancela o trabalho.
- No Android 13 ou posterior, ativar os avisos solicita a permissão de notificações do sistema.

## Validação

- `./gradlew testDebugUnitTest`
- `./gradlew assembleDebug`
- `./gradlew assembleRelease`
- Verificação de assinatura do APK release com `apksigner verify`.

A consulta periódica depende de conexão e das permissões de notificação do sistema. O site não fornece um filtro de data de publicação na busca, então o intervalo é aplicado aos resultados recebidos, percorrendo até 10 páginas quando necessário.
