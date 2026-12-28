ALTER TABLE book ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE reconciliation (
    id                BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    status            VARCHAR(20) NOT NULL CHECK (status IN ('RUNNING', 'COMPLETED', 'BLOCKED', 'FAILED')),
    started_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_progress_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at       TIMESTAMPTZ,
    books_read        INTEGER     NOT NULL DEFAULT 0,
    books_corrected   INTEGER     NOT NULL DEFAULT 0,
    books_rejected    INTEGER     NOT NULL DEFAULT 0,
    books_missing     INTEGER     NOT NULL DEFAULT 0,
    books_deactivated INTEGER     NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX one_reconciliation_at_a_time ON reconciliation (status) WHERE status = 'RUNNING';

CREATE TABLE reconciliation_seen_book (
    reconciliation_id BIGINT      NOT NULL REFERENCES reconciliation (id),
    sku               VARCHAR(20) NOT NULL,
    PRIMARY KEY (reconciliation_id, sku)
);
