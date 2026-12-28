# 0002 — Gravação idempotente, que só aceita versão mais nova

**Situação:** aceita em 28/12/2026.

## Contexto
O mesmo livro chega mais de uma vez: porque mudou durante a leitura, porque o RabbitMQ reentregou a
mensagem ou porque uma rodada foi refeita. E chega fora de ordem, já que dois consumidores gravam ao
mesmo tempo. Gravar sempre o último que chegou deixaria preço velho por cima do novo.

## Decisão
Um único comando, `INSERT ... ON CONFLICT (sku) DO UPDATE ... WHERE` a data gravada é menor que a recebida.
A comparação acontece dentro do banco, na linha travada, e não em um `SELECT` antes do `UPDATE`.

Os livros de cada bloco são gravados em ordem de código. Assim, dois blocos com os mesmos livros travam
as linhas na mesma sequência e não entram em deadlock.

## Consequências
- Repetir qualquer mensagem é seguro. O resto do projeto se apoia nisso.
- Depende de o ERP mudar a data sempre que muda o livro. Uma mudança sem data nova passa despercebida
  até a conciliação, que vem na etapa 4.
- Se a data de um livro voltar no tempo, a versão é ignorada. É o que acontece ao reiniciar só o
  simulador, que recria o catálogo: use `docker compose down` para recomeçar do zero.
