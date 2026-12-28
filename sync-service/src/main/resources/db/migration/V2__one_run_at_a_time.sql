CREATE UNIQUE INDEX one_run_at_a_time ON sync_run (status) WHERE status = 'RUNNING';

ALTER TABLE sync_run_block ADD COLUMN applied_at TIMESTAMPTZ NOT NULL DEFAULT now();
