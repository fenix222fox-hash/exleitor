# ExLeitor 1.1.4-beta.4

## Novidades e correções
- Adicionada a preferência **Ajustes → Conta e login → Layout das galerias** com modos Compacto e Estendido.
- Estendido (`inline_set=dm_e`) fica selecionado por padrão e solicita listagens com miniaturas e mais detalhes; Compacto usa `inline_set=dm_l`.
- A escolha é salva, incluída no backup e aplicada em Buscar e Populares. As listas são atualizadas quando o catálogo ou o layout muda.

## Verificação
- `./gradlew testDebugUnitTest lintDebug assembleRelease`: passou.
- O modo estendido precisa ser confirmado visualmente no aparelho, em E-Hentai com cache de imagens limpo.
