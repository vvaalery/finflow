set -euo pipefail

SRC=finflow-postgres
DST=finflow-forecast-postgres

src() { docker exec -i "$SRC" psql -U postgres -d finance_db -v ON_ERROR_STOP=1 "$@"; }
dst() { docker exec -i "$DST" psql -U postgres -d forecast_db -v ON_ERROR_STOP=1 "$@"; }

F_COLS="id, company_id, forecast_period_start, forecast_period_end, total_projected_inflow, total_projected_outflow, net_cash_flow, strategy_used, scenario, parameters, created_at"
I_COLS="id, forecast_id, forecast_date, projected_inflow, projected_outflow, actual_inflow, actual_outflow, created_at"

copy_table() {
  local table="$1" cols="$2"
  {
    echo "CREATE TEMP TABLE tmp_$table (LIKE $table INCLUDING DEFAULTS);"
    echo "COPY tmp_$table ($cols) FROM STDIN;"
    src -c "\\copy (SELECT $cols FROM $table) TO STDOUT"
    echo '\.'
    echo "INSERT INTO $table ($cols) SELECT $cols FROM tmp_$table ON CONFLICT (id) DO NOTHING;"
  } | dst
}

echo "Источник: прогнозов $(src -Atc 'SELECT count(*) FROM cash_flow_forecasts'), элементов $(src -Atc 'SELECT count(*) FROM forecast_items')"

copy_table cash_flow_forecasts "$F_COLS"
copy_table forecast_items "$I_COLS"

SF=$(src -Atc 'SELECT count(*) FROM cash_flow_forecasts'); DF=$(dst -Atc 'SELECT count(*) FROM cash_flow_forecasts')
SI=$(src -Atc 'SELECT count(*) FROM forecast_items');      DI=$(dst -Atc 'SELECT count(*) FROM forecast_items')
echo "Приёмник: прогнозов $DF, элементов $DI"

if [ "$SF" != "$DF" ] || [ "$SI" != "$DI" ]; then
  echo "ОШИБКА: количество записей не совпадает" >&2
  exit 1
fi
echo "Миграция выполнена: $DF прогнозов, $DI элементов. Старые таблицы сохранены."