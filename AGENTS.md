# Regras do Projeto - Repomix

## Regra Obrigatória de Contexto
Antes de analisar, refatorar, adicionar features ou corrigir bugs em qualquer arquivo deste projeto:

1. Sempre rode primeiro: `npx repomix` (ou `repomix` se estiver instalado globalmente)
2. Leia o arquivo `repomix-output.xml` gerado
3. Só depois comece a planejar ou editar o código
4. Nunca tente entender o projeto só com `ls`, `find` ou leitura parcial de arquivos quando o projeto tiver mais de ~15-20 arquivos relevantes

## Quando usar
- Projetos com mais de 20 arquivos
- Qualquer tarefa de refatoração ou feature que toque em vários módulos
- Quando eu pedir para "entender o projeto", "mapear a arquitetura" ou "fazer uma mudança grande"

## Exceção
Só pode pular o Repomix se eu explicitamente disser "não use Repomix" ou se o projeto for extremamente pequeno (menos de 10 arquivos de código).
