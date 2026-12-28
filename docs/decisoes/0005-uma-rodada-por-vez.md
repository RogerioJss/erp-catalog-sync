# 0005 — Uma rodada por vez, garantida pelo banco

**Situação:** aceita em 28/12/2026.

## Contexto
Com duas cópias do serviço no ar, as duas disparariam uma rodada por minuto e leriam a mesma coisa do ERP.
O agendador do Spring só evita repetição dentro do mesmo processo.

## Opções
- **Biblioteca de trava (ShedLock):** resolve, mas acrescenta dependência e tabela para algo que o banco já faz.
- **Trava consultiva do PostgreSQL:** presa à conexão, e a rodada continua depois que a leitura termina,
  em outros consumidores.
- **Índice único parcial em `sync_run`:** no máximo uma linha com `status = 'RUNNING'`.

## Decisão
Índice único parcial. Iniciar a rodada é um `INSERT ... ON CONFLICT DO NOTHING`: quem conseguir inserir, roda.

Se o serviço morrer no meio, a linha ficaria `RUNNING` para sempre e travaria tudo. Por isso, antes de iniciar,
cada cópia encerra a rodada que está há mais de 3 minutos sem gravar nenhum bloco. Conta a falta de progresso,
e não a duração: uma carga completa demorada não é abandonada.

## Consequências
- Se o serviço morrer, a sincronização volta em até 3 minutos, mais o intervalo entre rodadas.
- Uma rodada lenta pode ser encerrada por engano. Não corrompe nada: os blocos dela continuam sendo gravados
  por versão, só não contam para avançar o ponto de partida.
