# 0004 — Três destinos para uma falha

**Situação:** aceita em 28/12/2026.

## Contexto
Nem toda falha é igual. Uma oscilação de rede passa sozinha. Um livro sem preço nunca vai entrar, por mais
que se tente. Tratar as duas do mesmo jeito leva a insistir no impossível ou a desistir cedo demais.

## Decisão
1. **Passa sozinha: tentar de novo.** ERP fora do ar ou banco indisponível ganham até 3 novas tentativas, com
   espera que dobra a cada vez. Resposta 4xx do ERP não é repetida: o pedido está errado e continuaria errado.
2. **O dado é inválido: isolar.** Se o banco recusa o bloco por causa do dado, os livros são gravados um a
   um. Só o inválido vai para a fila de falhas, com o motivo, e os outros entram. A rodada fecha.
3. **Não deu depois de tudo: guardar e refazer.** O bloco vai para a fila de falhas e a rodada vira `FAILED`.
   A próxima recomeça do mesmo ponto.

A fila de falhas guarda sempre o mesmo tipo de mensagem, então um único comando devolve tudo para a fila
principal.

## Consequências
- Um livro inválido não segura os outros 499 do bloco nem trava a sincronização.
- O reenvio serve para falha nossa, como o banco fora do ar. Um livro inválido reenviado volta para a fila de
  falhas, porque a mensagem continua errada. Ele entra quando o ERP o corrigir e a data dele mudar.
- Reenviar é seguro em qualquer momento: a gravação por versão ignora o que já ficou velho (decisão 0002).
- O reenvio publica antes de confirmar a retirada. Se cair entre as duas coisas, a mensagem se repete, o que
  não faz mal; na ordem contrária, ela se perderia.
- Alguém precisa olhar a fila de falhas. A métrica `sync_failed_blocks` existe para gerar esse alerta.
