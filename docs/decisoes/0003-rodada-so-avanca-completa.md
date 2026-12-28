# 0003 — O ponto de partida só avança com a rodada completa

**Situação:** aceita em 28/12/2026.

## Contexto
Cada rodada pede ao ERP o que mudou desde a anterior. Ler e gravar são feitos por partes diferentes, com
uma fila no meio: quando a leitura termina, ainda há blocos por gravar. Se o ponto de partida avançasse
ali e um bloco se perdesse, aqueles livros nunca mais seriam pedidos.

## Decisão
Cada bloco gravado é registrado em `sync_run_block`, na mesma transação dos livros. A rodada só vira
`COMPLETED` quando o número de blocos registrados é igual ao de blocos enviados, e só rodada `COMPLETED`
serve de ponto de partida.

- **Tabela de blocos, e não um contador.** Uma mensagem reentregue somaria duas vezes no contador e
  fecharia a rodada antes da hora. Na tabela, a chave (rodada, bloco) não se repete.
- **A conferência vem depois do commit do bloco.** Dentro da transação, dois consumidores terminando
  juntos não enxergariam o bloco um do outro, e nenhum fecharia a rodada.
- **O ponto de partida é a data do último livro lido**, no relógio do ERP. Usar o nosso relógio perderia
  mudanças se os dois não estivessem acertados.

## Consequências
- Qualquer falha no meio custa só refazer a rodada. Nada se perde.
- O último livro de cada rodada é pedido de novo na seguinte, porque o filtro inclui a própria data.
- Um ERP que grava com data retroativa precisaria de uma margem para trás. O simulador não faz isso.
