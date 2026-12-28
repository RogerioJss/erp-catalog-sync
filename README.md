# erp-catalog-sync

Sincronização incremental de catálogo (produto, preço e estoque) entre um ERP e uma loja: só o que mudou,
sem duplicar e sem perder registro quando algo cai no meio.

> **Em construção.** Prontos: o simulador do ERP, a carga incremental e o tratamento de falhas. Próxima etapa:
> conciliação, API de consulta e métricas. O domínio é fictício: uma livraria com dados gerados.

## Como funciona

```mermaid
flowchart LR
    ERP[erp-simulator] -- "páginas do que mudou" --> Leitor[sync-service: leitura]
    Leitor -- "blocos de 500 livros" --> Fila[(RabbitMQ)]
    Fila --> Gravador[sync-service: gravação]
    Gravador -- "upsert se for mais novo" --> Banco[(PostgreSQL)]
    Gravador -- "livro inválido ou bloco sem solução" --> Falhas[(fila de falhas)]
    Falhas -. "reenvio" .-> Fila
    Banco -. "data da última rodada completa" .-> Leitor
```

1. A cada minuto, o serviço pede ao ERP o que mudou desde a última rodada completa.
2. Cada página vira um bloco na fila, sem juntar o catálogo na memória.
3. O consumidor grava o bloco. Livro repetido ou atrasado não sobrescreve um mais novo.
4. A rodada só conta como completa quando todos os blocos foram gravados. Se algo falhar, a próxima
   recomeça do mesmo ponto.

## Quando algo dá errado

| O que acontece | O que o serviço faz |
|---|---|
| ERP ou banco oscila | Tenta de novo até 3 vezes, com espera crescente |
| Um livro vem inválido | Grava os outros e manda só ele para a fila de falhas, com o motivo |
| A falha não passa | Guarda o bloco na fila de falhas e refaz a rodada do mesmo ponto |
| O serviço morre no meio | A rodada parada há 3 minutos é encerrada e outra começa |
| Duas cópias do serviço | Só uma rodada por vez; a outra cópia ajuda a gravar |

## Rodar

Precisa só do Docker:

```bash
docker compose up --build
```

Acompanhar as rodadas e os livros:

```bash
docker compose exec postgres psql -U catalog -c "SELECT * FROM sync_run ORDER BY id DESC LIMIT 5"
docker compose exec postgres psql -U catalog -c "SELECT * FROM book ORDER BY source_updated_at DESC LIMIT 5"
```

O painel do RabbitMQ fica em http://localhost:15673 (`guest`/`guest`). As falhas ficam na fila
`catalog.book-blocks.failed`. Para devolver todas à fila principal:

```bash
docker compose exec sync-service wget -qO- --post-data= http://localhost:8080/admin/failed-blocks/replay
```

O reenvio resolve falha nossa, como banco fora do ar. Um livro inválido volta para a fila de falhas até o ERP
corrigi-lo.

Rodar com duas cópias: `docker compose up --build --scale sync-service=2`

## O simulador do ERP

Imita a API de um ERP com 50 mil livros. A cada 10 segundos, 50 deles mudam de preço e estoque.

| Rota | Para quê |
|---|---|
| `GET /api/books?updatedSince=&cursor=&size=` | Lista em páginas; `updatedSince` traz só o que mudou |
| `POST /admin/changes?amount=10` | Muda livros na hora |
| `PUT /admin/faults` | Liga falhas: `delayMillis`, `failNextRequests`, `omittedSkus`, `pricelessSkus` |
| `DELETE /admin/faults` | Desliga as falhas |

As rotas `/admin` existem para teste e demonstração, por isso não têm autenticação.

## Decisões

- [0001 — Paginação por cursor](docs/decisoes/0001-paginacao-por-cursor.md)
- [0002 — Gravação idempotente por versão](docs/decisoes/0002-gravacao-idempotente-por-versao.md)
- [0003 — A rodada só avança completa](docs/decisoes/0003-rodada-so-avanca-completa.md)
- [0004 — Três destinos para uma falha](docs/decisoes/0004-tres-destinos-para-uma-falha.md)
- [0005 — Uma rodada por vez](docs/decisoes/0005-uma-rodada-por-vez.md)

## Testes

```bash
./mvnw verify
```

Os testes do `sync-service` usam PostgreSQL e RabbitMQ de verdade, com Testcontainers, então precisam do
Docker ligado.
