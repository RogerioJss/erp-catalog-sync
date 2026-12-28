# erp-catalog-sync

[![CI](https://github.com/RogerioJss/erp-catalog-sync/actions/workflows/ci.yml/badge.svg)](https://github.com/RogerioJss/erp-catalog-sync/actions/workflows/ci.yml)

Mantém o catálogo de uma loja (produto, preço e estoque) igual ao do ERP, lendo só o que mudou. Mensagem
repetida, fora de ordem, ERP instável ou serviço caindo no meio não perdem nem duplicam registro.

`Java 21` `Spring Boot 4.2` `RabbitMQ` `PostgreSQL` `Testcontainers` `Docker`

## Em números

| 50 mil livros no catálogo | Tempo (mediana de 5) |
|---|---|
| Carga completa: ler e gravar tudo | 1.413 ms |
| Incremental, quando 1.000 livros mudaram | 63 ms |
| Incremental, quando 50 livros mudaram | **13 ms** |
| Conciliação diária: ler tudo e conferir livro a livro | 6,1 s |

Medido com os containers num Ryzen 7 5700X, com Docker no Windows, da primeira página lida até o último bloco
gravado. Para repetir: `bench/run.sh`.

Com um catálogo 10 vezes maior, de 500 mil livros, a incremental continua em milissegundos (26 ms para 50
mudanças) e o pico de memória do serviço passa de 278 para 294 MB. A carga completa e a conciliação crescem na
proporção do catálogo: 16 s e 59 s, numa medição só.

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
    Banco --> API[API de consulta]
```

1. A cada minuto, o serviço pede ao ERP o que mudou desde a última rodada completa.
2. Cada página vira um bloco na fila, sem juntar o catálogo na memória.
3. O consumidor grava o bloco. Livro repetido ou atrasado não sobrescreve um mais novo.
4. A rodada só conta como completa quando todos os blocos foram gravados. Se algo falhar, a próxima
   recomeça do mesmo ponto.
5. Uma vez por dia, a conciliação lê o catálogo inteiro, corrige o que mudou sem aviso e desativa o que sumiu.

O ERP é um simulador incluído no projeto, e o domínio é fictício: uma livraria com 50 mil livros gerados.

## Quando algo dá errado

| O que acontece | O que o serviço faz |
|---|---|
| ERP ou banco oscila | Tenta de novo até 3 vezes, com espera crescente |
| Um livro vem inválido | Grava os outros e manda só ele para a fila de falhas, com o motivo |
| A falha não passa | Guarda o bloco na fila de falhas e refaz a rodada do mesmo ponto |
| O serviço morre no meio | A rodada parada há 3 minutos é encerrada e outra começa |
| Duas cópias do serviço | Só uma rodada por vez; a outra cópia ajuda a gravar |
| Muitos livros somem do ERP de uma vez | A conciliação para sem desativar nenhum e registra o bloqueio |

## Rodar

Precisa só do Docker:

```bash
docker compose up --build
```

A primeira rodada carrega os 50 mil livros em segundos. Depois:

```bash
curl "http://localhost:8090/api/books?title=mapa&size=3"
curl "http://localhost:8090/api/sync-runs"
```

### Experimente quebrar

Um livro sem preço não impede os outros de entrar:

```bash
curl -X POST "http://localhost:8081/admin/changes?amount=1"
# troque BK-000001 pelo sku que voltou na resposta
curl -X PUT http://localhost:8081/admin/faults -H "Content-Type: application/json" \
     -d '{"pricelessSkus": ["BK-000001"]}'
curl -X POST http://localhost:8090/admin/sync-runs
```

O livro aparece na fila `catalog.book-blocks.failed`, no painel do RabbitMQ em http://localhost:15673
(`guest`/`guest`), com o motivo no cabeçalho.

Cinquenta preços mudam sem o ERP avisar, e só a conciliação percebe:

```bash
curl -X POST "http://localhost:8081/admin/changes?amount=50&keepDate=true"
curl -X POST http://localhost:8090/admin/reconciliations
curl http://localhost:8090/api/reconciliations
```

Com duas cópias do serviço, nas portas 8090 e 8091. Derrube uma no meio e acompanhe a outra assumir:

```bash
docker compose -f compose.yaml -f compose.two-copies.yaml up --build
```

## Rotas

**sync-service**, em http://localhost:8090

| Rota | Para quê |
|---|---|
| `GET /api/books?title=&page=&size=` | Busca livros ativos por parte do título |
| `GET /api/books/{sku}` | Um livro, ativo ou não |
| `GET /api/sync-runs` · `GET /api/reconciliations` | As últimas 20 rodadas e conciliações |
| `POST /admin/sync-runs` · `POST /admin/reconciliations` | Rodam na hora |
| `POST /admin/failed-blocks/replay` | Devolve as falhas à fila principal |
| `GET /actuator/prometheus` | Métricas |

**erp-simulator**, em http://localhost:8081

| Rota | Para quê |
|---|---|
| `GET /api/books?updatedSince=&cursor=&size=` | Lista em páginas; `updatedSince` traz só o que mudou |
| `POST /admin/changes?amount=&keepDate=` | Muda livros na hora; com `keepDate=true`, sem mudar a data |
| `PUT /admin/faults` · `DELETE /admin/faults` | Liga e desliga falhas: `delayMillis`, `failNextRequests`, `omittedSkus`, `pricelessSkus` |

As rotas `/admin` existem para teste e demonstração, por isso não têm autenticação.

### Métricas que valem alerta

| Métrica | O que diz |
|---|---|
| `sync_last_completed_age_seconds` | Há quanto tempo a última rodada fechou. É a que mostra dado velho |
| `sync_failed_blocks` | Mensagens paradas na fila de falhas |
| `sync_run_duration_seconds` | Quanto as rodadas demoram |
| `catalog_reconciliations_total` | Conciliações por resultado, inclusive `BLOCKED` |

## Decisões

Cada uma em uma página, com o contexto e o custo:

- [0001 — Paginação por cursor](docs/decisoes/0001-paginacao-por-cursor.md)
- [0002 — Gravação idempotente por versão](docs/decisoes/0002-gravacao-idempotente-por-versao.md)
- [0003 — A rodada só avança completa](docs/decisoes/0003-rodada-so-avanca-completa.md)
- [0004 — Três destinos para uma falha](docs/decisoes/0004-tres-destinos-para-uma-falha.md)
- [0005 — Uma rodada por vez](docs/decisoes/0005-uma-rodada-por-vez.md)
- [0006 — Conciliação diária](docs/decisoes/0006-conciliacao-diaria.md)
- [0007 — Gravar com SQL, consultar com JPA](docs/decisoes/0007-gravar-com-sql-consultar-com-jpa.md)

## Testes

```bash
./mvnw verify
```

São 74 testes. Os do `sync-service` usam PostgreSQL e RabbitMQ de verdade, com Testcontainers, e provocam as
falhas em vez de simulá-las: tabela fora do ar, mensagens repetidas, dois consumidores terminando juntos. A
suíte foi conferida com 27 defeitos colocados de propósito no código, e cada um derruba ao menos um teste.

O CI também sobe tudo com duas cópias do serviço, espera os 50 mil livros e roda uma conciliação.

## Limites conhecidos

- Uma mudança que o ERP não avisa pode levar até um dia para aparecer.
- A fila de falhas depende de alguém agir: o serviço mede, mas não envia o alerta.
- A busca por título percorre a tabela inteira. Com milhões de livros, pediria um índice de texto.

## Licença

[MIT](LICENSE) · Rogério José dos Santos Silva · [LinkedIn](https://www.linkedin.com/in/rogeriojss)
