# erp-catalog-sync

Sincronização incremental de catálogo (produto, preço e estoque) entre um ERP e uma loja: só o que mudou,
sem duplicar e sem perder registro quando algo cai no meio.

> **Em construção.** Prontos: o simulador do ERP e a carga incremental. Próxima etapa: novas tentativas,
> fila de falhas e rodadas simultâneas. O domínio é fictício: uma livraria com dados gerados.

## Como funciona

```mermaid
flowchart LR
    ERP[erp-simulator] -- "páginas do que mudou" --> Leitor[sync-service: leitura]
    Leitor -- "blocos de 500 livros" --> Fila[(RabbitMQ)]
    Fila --> Gravador[sync-service: gravação]
    Gravador -- "upsert se for mais novo" --> Banco[(PostgreSQL)]
    Banco -. "data da última rodada completa" .-> Leitor
```

1. A cada minuto, o serviço pede ao ERP o que mudou desde a última rodada completa.
2. Cada página vira um bloco na fila, sem juntar o catálogo na memória.
3. O consumidor grava o bloco. Livro repetido ou atrasado não sobrescreve um mais novo.
4. A rodada só conta como completa quando todos os blocos foram gravados. Se algo falhar, a próxima
   recomeça do mesmo ponto.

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

O painel do RabbitMQ fica em http://localhost:15673 (`guest`/`guest`).

## O simulador do ERP

Imita a API de um ERP com 50 mil livros. A cada 10 segundos, 50 deles mudam de preço e estoque.

| Rota | Para quê |
|---|---|
| `GET /api/books?updatedSince=&cursor=&size=` | Lista em páginas; `updatedSince` traz só o que mudou |
| `POST /admin/changes?amount=10` | Muda livros na hora |
| `PUT /admin/faults` | Liga falhas: `delayMillis`, `failNextRequests`, `omittedSkus` |
| `DELETE /admin/faults` | Desliga as falhas |

As rotas `/admin` existem para teste e demonstração, por isso não têm autenticação.

## Decisões

- [0001 — Paginação por cursor](docs/decisoes/0001-paginacao-por-cursor.md)
- [0002 — Gravação idempotente por versão](docs/decisoes/0002-gravacao-idempotente-por-versao.md)
- [0003 — A rodada só avança completa](docs/decisoes/0003-rodada-so-avanca-completa.md)

## Testes

```bash
./mvnw verify
```

Os testes do `sync-service` usam PostgreSQL e RabbitMQ de verdade, com Testcontainers, então precisam do
Docker ligado.
