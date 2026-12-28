# 0006 — Conciliação diária com limite de segurança

**Situação:** aceita em 28/12/2026.

## Contexto
A carga incremental confia na data de alteração do ERP. Ela não enxerga duas coisas: o livro que muda sem a
data mudar e o livro que some do ERP. Quem some não manda aviso, e continuaria à venda.

## Decisão
Uma vez por dia, às 3h, o serviço lê o catálogo inteiro e compara com o banco.

- **Corrigir.** Se o conteúdo é diferente, vale o do ERP, mesmo com data igual ou mais antiga. Exceção: se o
  livro foi gravado depois que a conciliação começou, o banco pode estar mais atual que a página lida, e só
  uma data mais nova o substitui.
- **Desativar, e não apagar.** O livro que não apareceu fica com `active = false`. O histórico permanece, e se
  ele voltar é reativado.
- **Parar se sumir demais.** Se faltarem mais de 5% dos livros ativos, nada é desativado e a conciliação termina
  como `BLOCKED`. É mais provável o ERP ter respondido errado do que a loja ter perdido tantos livros num dia.

A conciliação grava direto, sem passar pela fila. Ela precisa saber quando terminou para concluir o que
sumiu, e não tem pressa.

## Consequências
- Uma mudança sem data pode levar até um dia para aparecer.
- Uma redução legítima de mais de 5% do catálogo exige alguém conferir e aumentar o limite.
- Só uma conciliação roda por vez, com a mesma técnica da decisão 0005. Uma abandonada não consegue desativar
  nada, porque a desativação confere se ela ainda está em andamento.
