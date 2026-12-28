# 0007 — Gravar com SQL, consultar com JPA

**Situação:** aceita em 28/12/2026.

## Contexto
A gravação precisa de `ON CONFLICT` com condição e de lotes de 500. A consulta precisa de busca, ordenação e
paginação.

## Decisão
SQL direto (`JdbcTemplate`) na gravação e Spring Data JPA na consulta. Com JPA, a gravação leria cada livro antes
de alterar e traria a disputa entre consumidores para dentro do Java. Com SQL, a consulta exigiria montar à
mão a paginação que o Spring Data já entrega.

As entidades são só de leitura (`@Immutable`) e ficam no pacote `query`, separadas do código que grava. O
Hibernate não cria tabelas: ele só confere, ao subir, se as entidades batem com o que o Flyway criou.

A API de consulta usa número de página, ao contrário da API do ERP (decisão 0001). Aqui quem navega é uma pessoa,
que quer saber quantas páginas existem e pular para uma delas.

## Consequências
- O livro tem duas representações em Java: `Book`, para gravar, e `BookView`, para consultar.
- A busca por parte do título percorre a tabela inteira. Com 50 mil livros não faz diferença; com milhões,
  pediria um índice de texto.
