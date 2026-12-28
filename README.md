# erp-catalog-sync

Sincronização incremental de catálogo (produto, preço e estoque) entre um ERP e uma loja: só o que mudou,
sem duplicar e sem perder registro quando algo cai no meio.

> **Em construção.** Pronto: o simulador do ERP. Próxima etapa: o serviço de sincronização
> (RabbitMQ + PostgreSQL). O domínio é fictício: uma livraria com dados gerados.

## Rodar

Precisa só do Docker:

```bash
docker compose up --build
curl "http://localhost:8081/api/books?size=2"
```

Sem Docker, com Java 21: `./mvnw -pl erp-simulator spring-boot:run`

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

## Testes

```bash
./mvnw verify
```
