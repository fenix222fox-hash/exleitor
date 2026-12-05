# Diagnóstico nas versões beta

Em versões cujo nome contém `beta`, a tela **Ajustes → Downloads e dados** mostra **Logs de diagnóstico (beta)**. O registro fica no armazenamento privado do app até ser exportado, limitado a aproximadamente 512 KB com um arquivo rotativo.

O botão **Salvar e compartilhar logs** abre o seletor de documentos do Android. Escolha a pasta e salve `exleitor-beta-logs.txt`; depois, o Android mostra os apps disponíveis para compartilhar o arquivo. O ExLeitor não envia os logs sozinho: revise o destino e conclua o envio no app escolhido.

Os eventos registram ações gerais e resultados para início do app, busca, populares, detalhe, leitura, resolução de imagens, login, favoritos, ajustes, backup, downloads e falhas/retries de imagens. Os campos são códigos predefinidos. Consultas, títulos, URLs, identificadores de galeria, cookies, credenciais e mensagens de exceção não são gravados. O arquivo contém a versão do app e a versão do Android para ajudar a reproduzir problemas.

O recurso não aparece em builds estáveis (`BETA_DIAGNOSTICS=false`).
