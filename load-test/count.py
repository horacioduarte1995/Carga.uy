"""Cuenta las posiciones de una corrida de la prueba de carga: las que el nodo aceptó con 202
(según el .jtl de JMeter) contra las que llegaron a la base (R8: sin pérdida).

  python3 load-test/count.py load-test/out/sad.jtl            compara
  python3 load-test/count.py --clean                          borra las posiciones de prueba

Compara por id y no por cantidad: un lote que dio 503 igual puede haber llegado a la cola, si el
broker hizo el commit y se perdió su respuesta (R1.4), y con solo contar se taparía una pérdida.
Necesita el .jtl con la columna ids (-Jsample_variables=ids) y el contenedor postgres andando.
"""
import csv
import subprocess
import sys

# Las matrículas que usa el plan de JMeter: nunca coinciden con datos reales
TEST_PLATES = "licenseplate LIKE 'LT-%'"


def psql(sql):
    # Usuario y base salen del entorno del contenedor: así no hay credenciales en este archivo
    result = subprocess.run(
        ["docker", "exec", "-i", "postgres", "sh", "-c", 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At -v ON_ERROR_STOP=1'],
        input=sql, capture_output=True, text=True, check=True)
    return result.stdout.split()


def main():
    if sys.argv[1:] == ["--clean"]:
        deleted = psql(f"WITH d AS (DELETE FROM position WHERE {TEST_PLATES} RETURNING 1) SELECT count(*) FROM d;")
        print(f"posiciones de prueba borradas: {deleted[0]}")
        return
    rows = list(csv.DictReader(open(sys.argv[1], newline="")))
    if rows and "ids" not in rows[0]:
        sys.exit("el .jtl no tiene la columna ids: correr JMeter con -Jsample_variables=ids")
    accepted = {i for r in rows if r["success"] == "true" for i in r["ids"].split()}
    rejected = {i for r in rows if r["success"] != "true" for i in r["ids"].split()}
    saved = set(psql(f"SELECT id FROM position WHERE {TEST_PLATES};"))
    lost = accepted - saved
    print(f"lotes enviados: {len(rows)}; con error: {sum(r['success'] != 'true' for r in rows)}")
    print(f"posiciones aceptadas con 202: {len(accepted)}")
    print(f"guardadas en la base:         {len(saved)}")
    print(f"aceptadas que NO están:       {len(lost)}" + (f"  ej.: {sorted(lost)[:3]}" if lost else ""))
    print(f"guardadas de lotes con error: {len(saved & rejected)} (llegaron aunque el nodo no lo confirmó)")
    other = saved - accepted - rejected
    if other:
        print(f"guardadas que no son de esta corrida: {len(other)} (correr --clean antes de cada escenario)")
    sys.exit(1 if lost else 0)


if __name__ == "__main__":
    main()
