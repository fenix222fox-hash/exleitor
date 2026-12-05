## ExLeitor 1.1.4-beta.1

Build de teste para avaliação antes do próximo release estável.

### Correções e segurança
- Completa as traduções em inglês que estavam faltando em busca, detalhes, downloads, login, erros e acessibilidade.
- Restringe a WebView de login a HTTPS nos domínios oficiais do E-Hentai/ExHentai.
- Desativa acesso da WebView a arquivos locais, conteúdo misto e janelas abertas por JavaScript.

### Verificações
- 17 testes unitários passaram.
- `lintDebug` concluiu sem erros.
- APK assinado com versionCode 10.

Ainda é necessário validar a navegação, o login e os downloads no dispositivo real.
