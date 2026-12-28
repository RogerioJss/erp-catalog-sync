# 0001 — Paginação por cursor, e não por número de página

**Situação:** aceita em 28/12/2026.

## Contexto
O catálogo muda enquanto é lido. Com página numerada (`page=3`), um livro que já foi lido e depois mudou
vai para o fim da ordenação. Todos os outros andam uma posição para trás, e o que estava no começo da
página seguinte cai na página que já passou. Ele é pulado, sem nenhum erro.

## Decisão
A lista é ordenada por data de alteração e, no empate, pelo código do livro. Cada página devolve um
cursor com esses dois valores do último item, e a próxima começa logo depois dele.

O código do livro desempata porque vários livros mudam no mesmo milissegundo. Só com a data, seria
preciso escolher entre pular os empatados e repeti-los.

## Consequências
- Nenhum livro existente é pulado, mesmo que o catálogo mude entre as páginas.
- Um livro que muda durante a leitura pode aparecer duas vezes. Quem consome precisa aceitar repetição,
  o que a gravação idempotente resolve na etapa seguinte.
- Não dá para pular direto para a página 10. A sincronização não precisa disso.
