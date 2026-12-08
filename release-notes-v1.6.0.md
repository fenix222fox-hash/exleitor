# ExLeitor 1.6.0

## Correção de inicialização
- Corrige o encerramento imediato do app ao abrir causado pela resolução do tipo `SourceSite` nas rotas tipadas do Navigation Compose.
- Marca `SourceSite` como serializável e preserva sua classe no R8/ProGuard para que a resolução por nome completo continue funcionando no APK de release.
- Mantém o minify e o shrink de recursos ativados na build de release.

## Verificação
- `testDebugUnitTest` passou.
- `assembleRelease` passou, incluindo `lintVitalRelease`.
