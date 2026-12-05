# ExLeitor 1.1.4-beta.5

## Correções
- O parser reconhece agora as capas no modo Estendido do E-Hentai, onde o HTML usa imagens dentro de células `.gl1e`.
- Os eventos de busca/populares registram apenas o catálogo, o layout e a quantidade de URLs de capa encontradas. Esses valores ajudam a distinguir falha no parsing de falha ao baixar; não registram títulos nem URLs.

## Verificação
- `./gradlew testDebugUnitTest lintDebug assembleRelease`: passou.
- Adicionado teste de regressão com uma linha realista do formato estendido e verificação da URL de capa.
