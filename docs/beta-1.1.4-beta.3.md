# ExLeitor 1.1.4-beta.3

## Novidades
- Builds beta registram eventos gerais de busca, populares, galeria, leitor, resolução de imagens, favoritos, downloads, login, ajustes e backup.
- Em Ajustes → Downloads e dados, **Salvar e compartilhar logs** exporta `exleitor-beta-logs.txt` pelo seletor de arquivos do Android e abre o menu de compartilhamento.
- O app não envia nada sozinho. O usuário escolhe o destino e confirma o envio no app selecionado.
- Logs locais limitados a 512 KB, com rotação. Não registram consultas, títulos, URLs, identificadores de galeria, cookies, credenciais nem mensagens de exceção.

## Verificação
- `./gradlew testDebugUnitTest`: passou (21 testes, sem falhas), incluindo verificações de que erros com texto potencialmente privado viram apenas categorias genéricas.
- `./gradlew lintDebug assembleRelease`: passou.
- O fluxo de seletor/compartilhamento precisa ser conferido no aparelho; não há emulador disponível no Simularbox.
