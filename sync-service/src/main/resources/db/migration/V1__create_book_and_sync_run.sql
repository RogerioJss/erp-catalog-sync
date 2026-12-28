CREATE TABLE book (
    sku               VARCHAR(20)    PRIMARY KEY,
    title             TEXT           NOT NULL,
    author            TEXT           NOT NULL,
    price             NUMERIC(10, 2) NOT NULL,
    stock             INTEGER        NOT NULL,
    source_updated_at TIMESTAMPTZ    NOT NULL,
    synced_at         TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE TABLE sync_run (
    id            BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    status        VARCHAR(20) NOT NULL CHECK (status IN ('RUNNING', 'COMPLETED', 'FAILED')),
    changed_since TIMESTAMPTZ,
    read_until    TIMESTAMPTZ,
    blocks_total  INTEGER,
    started_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at   TIMESTAMPTZ
);

CREATE TABLE sync_run_block (
    run_id       BIGINT  NOT NULL REFERENCES sync_run (id),
    block_number INTEGER NOT NULL,
    PRIMARY KEY (run_id, block_number)
);
