# ExLeitor 1.1.7

## Correções e melhorias

- Reforçada a integridade do Room: migrações 1→2, 2→3, 3→4 e 4→5, exclusão atômica de downloads, chaves estrangeiras e índices.
- Downloads mais confiáveis: migração de arquivos com validação, erros por página tratados individualmente, retomada e prevenção de workers duplicados.
- Erros de armazenamento seguro e permissões agora são informados; falhas de foreground de download não são ocultadas.
- Biblioteca preserva filtros e seleção ao girar, permite buscar e ordenar downloads e exibe os metadados preservados.
- Capas com estado de erro e tentativa ao tocar; melhorias de acessibilidade e dimensionamento dos cartões.
- Leitor mostra o título, permite tentar novamente ao falhar a resolução de página, preserva melhor a interação e evita sobreposição de controles.
- Ajustados rate-limit e retry em Busca/Populares, filtros avançados, idioma, datas e mensagens de erro.
- Deep links para galerias E-Hentai/ExHentai, compartilhamento com o domínio original e melhorias de login, backup e diagnósticos.
- Instrumentados testes de migração do Room 1→2 e 2→3.

## Verificação

`test`, `lint`, `compileDebugAndroidTestKotlin` e `assembleRelease` executados com sucesso. Os testes instrumentados foram compilados; não foram executados em dispositivo/emulador nesta build.
