"""Genera weighings.json para el nodo de balanzas y la copia de datos-prueba.

Las matrículas y los 24 id de exceso son los mismos que TestDataSeedBean:
STP 1001 + i, exceso cuando i % 7 == 0, id f15e0001-0000-4000-8000- con el
número de pesaje en 12 dígitos. No usa el Random de Java: la fórmula alcanza.

Los cuatro pesajes originales se conservan tal cual. No se agregan pesajes de
STP 4521 ni de STP 9999: los tests del nodo cuentan los de hoy y los de ayer.
"""

import json
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DESTINATIONS = [
    ROOT / "weighing-node" / "src" / "main" / "resources" / "weighings.json",
    ROOT / "datos-prueba" / "weighings.json",
]

NEW_VEHICLES = 56
PLATE_START = 1001
EXCESS_GROSS = 22000
NORMAL_GROSS = 30000
UNDER_EXCESS_GROSS = 12000
EXCESS_DAYS = (15, 45, 90)
EXCESS_TIMES = ("08:30", "13:15", "17:45")
TODAY_PLATES = (
    "STP 1002", "STP 1003", "STP 1004", "STP 1005",
    "STP 1006", "STP 1007", "STP 1009", "STP 1010",
)

TOLLS = (
    ("PEAJE-SANTA-LUCIA", "Peaje Santa Lucía"),
    ("PEAJE-MERCEDES", "Peaje Mercedes"),
    ("PEAJE-PANDO", "Peaje Pando"),
    ("PEAJE-CENTENARIO", "Peaje Centenario"),
    ("PEAJE-CUFRE", "Peaje Cufre"),
    ("PEAJE-QUEBRACHO", "Peaje Quebracho"),
    ("PEAJE-SOLIS", "Peaje Solís"),
    ("PEAJE-GARZON", "Peaje Garzón"),
)

ORIGINALS = [
    {
        "id": "9d2f4b6e-1a3c-4e5f-8b7d-2c4e6a8b0d13",
        "licensePlate": "STP 4521",
        "tollStationId": "PEAJE-SANTA-LUCIA",
        "tollStationName": "Peaje Santa Lucía",
        "daysAgo": 0,
        "time": "08:42",
        "grossWeightKg": 31200,
    },
    {
        "id": "4b1e8c2a-6d3f-4a7e-9c5b-1e2d3f4a5b6c",
        "licensePlate": "STP 4521",
        "tollStationId": "PEAJE-MERCEDES",
        "tollStationName": "Peaje Mercedes",
        "daysAgo": 0,
        "time": "11:15",
        "grossWeightKg": 44800,
    },
    {
        "id": "7c3a9e1f-2b4d-4c6e-8a0f-3d5b7c9e1a2b",
        "licensePlate": "STP 4521",
        "tollStationId": "PEAJE-PANDO",
        "tollStationName": "Peaje Pando",
        "daysAgo": 1,
        "time": "23:30",
        "grossWeightKg": 29800,
    },
    {
        "id": "2e6f8a0c-4d2b-4e9a-b1c3-5f7d9e0a2c4e",
        "licensePlate": "STP 9999",
        "tollStationId": "PEAJE-SANTA-LUCIA",
        "tollStationName": "Peaje Santa Lucía",
        "daysAgo": 0,
        "time": "09:30",
        "grossWeightKg": 46500,
    },
]

NAMESPACE = uuid.UUID("f15e0000-0000-4000-8000-000000000000")


def plate(index: int) -> str:
    return f"STP {PLATE_START + index:04d}"


def excess_indexes() -> list[int]:
    return [i for i in range(NEW_VEHICLES) if i % 7 == 0]


def excess_id(number: int) -> str:
    return f"f15e0001-0000-4000-8000-{number:012d}"


def weighing(identifier: str, license_plate: str, days_ago: int, time: str, gross: int, toll_index: int) -> dict:
    toll_id, toll_name = TOLLS[toll_index % len(TOLLS)]
    return {
        "id": identifier,
        "licensePlate": license_plate,
        "tollStationId": toll_id,
        "tollStationName": toll_name,
        "daysAgo": days_ago,
        "time": time,
        "grossWeightKg": gross,
    }


def build() -> list[dict]:
    rows = list(ORIGINALS)
    excess = excess_indexes()
    for number in range(1, 25):
        index = excess[(number - 1) % len(excess)]
        slot = (number - 1) // len(excess)
        rows.append(weighing(
            excess_id(number),
            plate(index),
            EXCESS_DAYS[slot],
            EXCESS_TIMES[slot],
            EXCESS_GROSS,
            number,
        ))
    for offset, license_plate in enumerate(TODAY_PLATES):
        rows.append(weighing(
            str(uuid.uuid5(NAMESPACE, f"today-{license_plate}")),
            license_plate,
            0,
            "07:00",
            NORMAL_GROSS,
            offset,
        ))
    for i in range(160):
        index = i % NEW_VEHICLES
        gross = UNDER_EXCESS_GROSS if index % 7 == 0 else NORMAL_GROSS
        minute = (i * 7) % 60
        hour = 6 + (i % 10)
        rows.append(weighing(
            str(uuid.uuid5(NAMESPACE, f"normal-{i}")),
            plate(index),
            2 + (i % 178),
            f"{hour:02d}:{minute:02d}",
            gross,
            i,
        ))
    return rows


def main() -> None:
    rows = build()
    ids = [row["id"] for row in rows]
    if len(ids) != len(set(ids)):
        raise SystemExit("hay id de pesaje repetidos")
    if not 150 <= len(rows) <= 250:
        raise SystemExit(f"se esperaban entre 150 y 250 pesajes, hay {len(rows)}")
    payload = json.dumps(rows, ensure_ascii=False, indent=2) + "\n"
    for destination in DESTINATIONS:
        destination.write_text(payload, encoding="utf-8")
        print(f"{len(rows)} pesajes en {destination}")


if __name__ == "__main__":
    main()
