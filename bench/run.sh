#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

export CATALOG_SIZE="${CATALOG_SIZE:-50000}"
ROUNDS="${ROUNDS:-5}"
SYNC=http://localhost:8090
ERP=http://localhost:8081

compose() { docker compose -p erp-catalog-bench -f compose.yaml -f bench/compose.bench.yaml "$@"; }
sql() { compose exec -T postgres psql -U catalog -qtAc "$1" | tr -d '\r'; }
trap 'compose down -v >/dev/null 2>&1' EXIT

sync_and_measure() {
  curl --fail --silent --output /dev/null -X POST "$SYNC/admin/sync-runs"
  local status duration
  while true; do
    IFS='|' read -r status duration < <(sql "
      SELECT status, round(extract(epoch FROM finished_at - started_at) * 1000)
      FROM sync_run ORDER BY id DESC LIMIT 1")
    case "$status" in
      COMPLETED) echo "$duration"; return ;;
      FAILED) echo "The run failed, see: docker compose logs sync-service" >&2; return 1 ;;
    esac
    sleep 0.2
  done
}

full_load() {
  sql "TRUNCATE book, sync_run, sync_run_block"
  sync_and_measure
}

incremental() {
  curl --fail --silent --output /dev/null -X POST "$ERP/admin/changes?amount=$1"
  sync_and_measure
}

reconcile() {
  curl --fail --silent --output /dev/null -X POST "$SYNC/admin/reconciliations"
  sql "SELECT round(extract(epoch FROM finished_at - started_at) * 1000)
       FROM reconciliation WHERE status = 'COMPLETED' ORDER BY id DESC LIMIT 1"
}

report() {
  local name="$1"
  shift
  for _ in $(seq "$ROUNDS"); do "$@"; done | sort -n | awk -v name="$name" '
    { value[NR] = $1 }
    END { printf "| %s | %d ms | %d a %d ms |\n", name, value[int((NR + 1) / 2)], value[1], value[NR] }'
}

compose --progress quiet up -d --build --wait --wait-timeout 180
full_load >/dev/null

echo "| Cenário ($CATALOG_SIZE livros, repetições: $ROUNDS) | Mediana | Faixa |"
echo "|---|---|---|"
report "Carga completa" full_load
report "Incremental, 50 livros mudaram" incremental 50
report "Incremental, 1.000 livros mudaram" incremental 1000
report "Conciliação" reconcile
echo
echo "Livros no banco: $(sql 'SELECT count(*) FROM book')"
echo "Pico de memória do sync-service: $(compose exec -T sync-service sh -c 'cat /sys/fs/cgroup/memory.peak' | awk '{ printf "%d MB", $1 / 1048576 }') de 384 MB"
