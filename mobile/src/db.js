import * as SQLite from 'expo-sqlite';

let opening;

function database() {
  if (!opening) {
    opening = SQLite.openDatabaseAsync('carga.db').then(async (db) => {
      await db.execAsync(`
        CREATE TABLE IF NOT EXISTS assigned_trip (
          trip_id INTEGER PRIMARY KEY NOT NULL,
          version INTEGER NOT NULL,
          status TEXT NOT NULL,
          driver_id INTEGER NOT NULL,
          scheduled_date TEXT,
          origin TEXT,
          destination TEXT,
          client_industry TEXT,
          cargo_type TEXT,
          cargo_volume REAL,
          license_plate TEXT,
          cached_at TEXT NOT NULL
        );
        CREATE TABLE IF NOT EXISTS position_outbox (
          id TEXT PRIMARY KEY NOT NULL,
          license_plate TEXT NOT NULL,
          measured_at TEXT NOT NULL,
          latitude REAL NOT NULL,
          longitude REAL NOT NULL
        );
      `);
      const columns = await db.getAllAsync('PRAGMA table_info(assigned_trip)');
      const present = new Set(columns.map((column) => column.name));
      const extra = [
        ['planned_route', 'TEXT'],
        ['driver_name', 'TEXT'],
        ['origin_address', 'TEXT'],
        ['destination_address', 'TEXT'],
        ['load_capacity_kg', 'REAL'],
      ];
      for (const [name, type] of extra) {
        if (!present.has(name)) {
          await db.execAsync(`ALTER TABLE assigned_trip ADD COLUMN ${name} ${type}`);
        }
      }
      return db;
    });
  }
  return opening;
}

export async function loadAssignedTrips() {
  const db = await database();
  const rows = await db.getAllAsync('SELECT * FROM assigned_trip ORDER BY scheduled_date, trip_id');
  return rows.map(tripFromRow);
}

export async function saveAssignedTrips(trips) {
  const db = await database();
  const cachedAt = new Date().toISOString();
  await db.withTransactionAsync(async () => {
    await db.runAsync('DELETE FROM assigned_trip');
    for (const trip of trips) {
      await db.runAsync(
        `INSERT INTO assigned_trip (
           trip_id, version, status, driver_id, scheduled_date, origin, destination,
           client_industry, cargo_type, cargo_volume, license_plate, planned_route,
           driver_name, origin_address, destination_address, load_capacity_kg, cached_at
         ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        trip.tripId,
        trip.version,
        trip.status,
        trip.driverId,
        trip.scheduledDate ?? null,
        trip.origin ?? null,
        trip.destination ?? null,
        trip.clientIndustry ?? null,
        trip.cargoType ?? null,
        trip.cargoVolume ?? null,
        trip.vehicle?.licensePlate ?? null,
        trip.plannedRoute ?? null,
        trip.driverName ?? null,
        trip.originAddress ?? null,
        trip.destinationAddress ?? null,
        trip.vehicle?.loadCapacityKg ?? null,
        cachedAt,
      );
    }
  });
}

export async function enqueuePosition(position) {
  const db = await database();
  await db.runAsync(
    `INSERT OR IGNORE INTO position_outbox (id, license_plate, measured_at, latitude, longitude)
     VALUES (?, ?, ?, ?, ?)`,
    position.id,
    position.licensePlate,
    position.measuredAt,
    position.latitude,
    position.longitude,
  );
}

export async function listPendingPositions(limit = 120) {
  const db = await database();
  const rows = await db.getAllAsync(
    'SELECT id, license_plate, measured_at, latitude, longitude FROM position_outbox ORDER BY measured_at LIMIT ?',
    limit,
  );
  return rows.map((row) => ({
    id: row.id,
    licensePlate: row.license_plate,
    measuredAt: row.measured_at,
    latitude: row.latitude,
    longitude: row.longitude,
  }));
}

export async function removePositions(ids) {
  if (!ids.length) {
    return;
  }
  const db = await database();
  const marks = ids.map(() => '?').join(', ');
  await db.runAsync(`DELETE FROM position_outbox WHERE id IN (${marks})`, ...ids);
}

function tripFromRow(row) {
  return {
    tripId: row.trip_id,
    version: row.version,
    status: row.status,
    driverId: row.driver_id,
    scheduledDate: row.scheduled_date,
    origin: row.origin,
    destination: row.destination,
    clientIndustry: row.client_industry,
    cargoType: row.cargo_type,
    cargoVolume: row.cargo_volume,
    driverName: row.driver_name,
    originAddress: row.origin_address,
    destinationAddress: row.destination_address,
    vehicle: { licensePlate: row.license_plate, loadCapacityKg: row.load_capacity_kg },
    plannedRoute: row.planned_route,
  };
}
