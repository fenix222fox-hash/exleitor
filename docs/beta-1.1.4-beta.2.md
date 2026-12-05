# Beta 1.1.4-beta.2

## Correção
- Capas e imagens de galeria agora repetem automaticamente falhas transitórias do CDN (HTTP 408, 429 e 5xx) e erros de conexão, com espera curta e crescente.
- A política de repetição foi aplicada apenas ao cliente de imagens do Coil; buscas, detalhes e demais páginas HTML mantêm seus próprios limites e backoff.

## Verificação
- `./gradlew testDebugUnitTest`: passou, incluindo testes de 503 seguido de sucesso e de 403 sem repetição.
- `./gradlew lintDebug assembleRelease`: passou.
