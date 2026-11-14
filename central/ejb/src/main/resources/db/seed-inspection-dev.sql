-- Seed de desarrollo de CUC-03. Lo aplica SeedFiscalizacionStartup al desplegar.
-- Es idempotente: se puede correr de nuevo sin duplicar empresas, usuarios ni casos.
-- Los tests de integración no lo usan: crean sus propios casos.
-- Plazo inicial supuesto: 10 días corridos. Hibernate crea las tablas.
-- La fecha de negocio es el día en Uruguay. El día UTC del contenedor, después
-- de las 21:00, ya es el día siguiente.

INSERT INTO inspection_parameter (id, defense_deadline_days)
VALUES (1, 10)
ON CONFLICT (id) DO NOTHING;

---

INSERT INTO company (name, rut, registration_number)
SELECT 'Transportes del Litoral S.A.', '214567890012', '12345'
WHERE NOT EXISTS (SELECT 1 FROM company WHERE rut = '214567890012');

---

INSERT INTO company (name, rut, registration_number)
SELECT 'Transportes del Este S.A.', '219876540013', '67890'
WHERE NOT EXISTS (SELECT 1 FROM company WHERE rut = '219876540013');

---

INSERT INTO vehicle (company_id, license_plate, configuration, brand, model, tare_weight_kg, load_capacity_kg)
SELECT e.id, 'FIS-SEED-A', 'Seed fiscalizacion', 'Volvo', 'FH', 16000, 28000
FROM company e
WHERE e.rut = '214567890012'
  AND NOT EXISTS (SELECT 1 FROM vehicle WHERE license_plate = 'FIS-SEED-A');

---

INSERT INTO vehicle (company_id, license_plate, configuration, brand, model, tare_weight_kg, load_capacity_kg)
SELECT e.id, 'FIS-SEED-B', 'Seed fiscalizacion', 'Iveco', 'Tector', 9000, 14000
FROM company e
WHERE e.rut = '219876540013'
  AND NOT EXISTS (SELECT 1 FROM vehicle WHERE license_plate = 'FIS-SEED-B');

---

UPDATE vehicle
SET brand = 'Scania', model = 'R 450', tare_weight_kg = 15000, load_capacity_kg = 25000
WHERE license_plate = 'STP 4521'
  AND (brand IS NULL OR btrim(brand) = '' OR tare_weight_kg IS NULL OR tare_weight_kg = 0);

---

UPDATE vehicle
SET brand = 'Mercedes-Benz', model = 'Atego', tare_weight_kg = 8000, load_capacity_kg = 12000
WHERE license_plate = 'STP 9999'
  AND (brand IS NULL OR btrim(brand) = '' OR tare_weight_kg IS NULL OR tare_weight_kg = 0);

---

UPDATE vehicle
SET brand = 'Volvo', model = 'FH', tare_weight_kg = 16000, load_capacity_kg = 28000
WHERE license_plate = 'FIS-SEED-A'
  AND (brand IS NULL OR btrim(brand) = '' OR tare_weight_kg IS NULL OR tare_weight_kg = 0);

---

UPDATE vehicle
SET brand = 'Iveco', model = 'Tector', tare_weight_kg = 9000, load_capacity_kg = 14000
WHERE license_plate = 'FIS-SEED-B'
  AND (brand IS NULL OR btrim(brand) = '' OR tare_weight_kg IS NULL OR tare_weight_kg = 0);

---

INSERT INTO citizen_profile (uid, name, email, role, company_id)
SELECT 'dev-funcionario', 'Funcionario de prueba', 'dev-funcionario@prueba.local', 'OFFICIAL', NULL
WHERE NOT EXISTS (SELECT 1 FROM citizen_profile WHERE uid = 'dev-funcionario');

---

INSERT INTO citizen_profile (uid, name, email, role, company_id)
SELECT 'dev-ciudadano-a', 'Ciudadano empresa A', 'dev-ciudadano-a@prueba.local', 'CITIZEN', e.id
FROM company e
WHERE e.rut = '214567890012'
  AND NOT EXISTS (SELECT 1 FROM citizen_profile WHERE uid = 'dev-ciudadano-a');

---

INSERT INTO citizen_profile (uid, name, email, role, company_id)
SELECT 'dev-ciudadano-b', 'Ciudadano empresa B', 'dev-ciudadano-b@prueba.local', 'CITIZEN', e.id
FROM company e
WHERE e.rut = '219876540013'
  AND NOT EXISTS (SELECT 1 FROM citizen_profile WHERE uid = 'dev-ciudadano-b');

---

INSERT INTO citizen_profile (uid, name, email, role, company_id)
SELECT 'dev-chofer', 'Chofer empresa A', 'dev-chofer@prueba.local', 'DRIVER', e.id
FROM company e
WHERE e.rut = '214567890012'
  AND NOT EXISTS (SELECT 1 FROM citizen_profile WHERE uid = 'dev-chofer');

---

-- Guías finalizadas de los casos que no son viaje sin guía ni desvío. El desvío ya tiene la suya.
-- Viaje sin guía no lleva guía. Sin estas, el reporte los cuenta todos como "sin guía asociada".
INSERT INTO waybill (company_id, industry_id, cargo_type_id, volume, trip_date, origin, destination,
                     origin_locality_id, destination_locality_id, status, front_office_version, in_conflict,
                     vehicle_id, created_by, created_at)
SELECT e.id, i.id, t.id, 15000, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 1,
       'Seed fiscalizacion', 'Seed fiscalizacion',
       (SELECT min(l.id) FROM locality l), (SELECT max(l.id) FROM locality l),
       'FINISHED', 0, false, v.id, 'seed-fiscalizacion-exceso-a', CURRENT_TIMESTAMP
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
CROSS JOIN (SELECT min(id) AS id FROM industry) i
CROSS JOIN (SELECT min(id) AS id FROM cargo_type) t
WHERE e.rut = '214567890012'
  AND i.id IS NOT NULL AND t.id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-exceso-a');

---

-- detected_at es el mismo día que notification_date, a una hora fija de Uruguay.
-- El caso detectado y todavía no notificado usa el día anterior a las 08:30.
INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date, waybill_id, detected_at)
SELECT 'EXCESO_CARGA', 'DETECTADA', 0, e.id, v.id, NULL,
       (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-exceso-a'),
       (((CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 1) + time '08:30') AT TIME ZONE 'America/Montevideo'
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'DETECTADA' AND c.violation_type = 'EXCESO_CARGA'
  );

---

INSERT INTO waybill (company_id, industry_id, cargo_type_id, volume, trip_date, origin, destination,
                     origin_locality_id, destination_locality_id, status, front_office_version, in_conflict,
                     vehicle_id, created_by, created_at)
SELECT e.id, i.id, t.id, 15000, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date,
       'Seed fiscalizacion', 'Seed fiscalizacion',
       (SELECT min(l.id) FROM locality l), (SELECT max(l.id) FROM locality l),
       'FINISHED', 0, false, v.id, 'seed-fiscalizacion-habilitacion-a', CURRENT_TIMESTAMP
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
CROSS JOIN (SELECT min(id) AS id FROM industry) i
CROSS JOIN (SELECT min(id) AS id FROM cargo_type) t
WHERE e.rut = '214567890012'
  AND i.id IS NOT NULL AND t.id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-habilitacion-a');

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date, waybill_id, detected_at, detection_key, evidence)
SELECT 'VEHICULO_SIN_HABILITACION', 'NOTIFICADA', 0, e.id, v.id,
       (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date,
       (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-habilitacion-a'),
       (((CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date) + time '10:15') AT TIME ZONE 'America/Montevideo',
       'seed-fiscalizacion-habilitacion-vigente',
       'Vehículo FIS-SEED-A con actividad hoy: PNC vencido.'
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.detection_key = 'seed-fiscalizacion-habilitacion-vigente'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date, detected_at)
SELECT 'VIAJE_SIN_GUIA', 'NOTIFICADA', 0, e.id, v.id,
       (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 30,
       (((CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 30) + time '10:15') AT TIME ZONE 'America/Montevideo'
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'NOTIFICADA' AND c.violation_type = 'VIAJE_SIN_GUIA'
  );

---

-- Guía del caso de desvío de ruta. Solo se crea si el catálogo de rubros y tipos de carga ya
-- está cargado; si no, el caso queda sin guía y la próxima corrida la vincula.
INSERT INTO waybill (company_id, industry_id, cargo_type_id, volume, trip_date, origin, destination,
                     origin_locality_id, destination_locality_id, status, front_office_version, in_conflict,
                     vehicle_id, created_by, created_at)
SELECT e.id, i.id, t.id, 15000, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 1,
       'Seed fiscalizacion', 'Seed fiscalizacion',
       (SELECT min(l.id) FROM locality l), (SELECT max(l.id) FROM locality l),
       'ASSIGNED', 0, false, v.id, 'seed-fiscalizacion', CURRENT_TIMESTAMP
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
CROSS JOIN (SELECT min(id) AS id FROM industry) i
CROSS JOIN (SELECT min(id) AS id FROM cargo_type) t
WHERE e.rut = '214567890012'
  AND i.id IS NOT NULL AND t.id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM waybill w WHERE w.created_by = 'seed-fiscalizacion');

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date, waybill_id, detected_at)
SELECT 'DESVIO_DE_RUTA', 'EN_DESCARGO', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 1,
       (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion'),
       (((CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 1) + time '11:40') AT TIME ZONE 'America/Montevideo'
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'EN_DESCARGO' AND c.violation_type = 'DESVIO_DE_RUTA'
  );

---

-- Si el caso se creó antes de que existiera la guía del seed, se vincula ahora
UPDATE inspection_case c
SET waybill_id = (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion')
FROM company e, vehicle v
WHERE e.id = c.company_id AND v.id = c.vehicle_id
  AND e.rut = '214567890012' AND v.license_plate = 'FIS-SEED-A'
  AND c.status = 'EN_DESCARGO' AND c.violation_type = 'DESVIO_DE_RUTA'
  AND c.waybill_id IS NULL;

---

-- Una sola guía para los dos casos de la empresa B: el mismo viaje, dos infracciones.
INSERT INTO waybill (company_id, industry_id, cargo_type_id, volume, trip_date, origin, destination,
                     origin_locality_id, destination_locality_id, status, front_office_version, in_conflict,
                     vehicle_id, created_by, created_at)
SELECT e.id, i.id, t.id, 15000, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20,
       'Seed fiscalizacion', 'Seed fiscalizacion',
       (SELECT min(l.id) FROM locality l), (SELECT max(l.id) FROM locality l),
       'FINISHED', 0, false, v.id, 'seed-fiscalizacion-b', CURRENT_TIMESTAMP
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-B'
CROSS JOIN (SELECT min(id) AS id FROM industry) i
CROSS JOIN (SELECT min(id) AS id FROM cargo_type) t
WHERE e.rut = '219876540013'
  AND i.id IS NOT NULL AND t.id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-b');

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date, waybill_id, detected_at)
SELECT 'EXCESO_CARGA', 'CONFIRMADA', 0, e.id, v.id,
       (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20,
       (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-b'),
       (((CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20) + time '08:30') AT TIME ZONE 'America/Montevideo'
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-B'
WHERE e.rut = '219876540013'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'CONFIRMADA' AND c.violation_type = 'EXCESO_CARGA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date, waybill_id, detected_at)
SELECT 'VEHICULO_SIN_HABILITACION', 'DESESTIMADA', 0, e.id, v.id,
       (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20,
       (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-b'),
       (((CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20) + time '10:15') AT TIME ZONE 'America/Montevideo'
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-B'
WHERE e.rut = '219876540013'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'DESESTIMADA' AND c.violation_type = 'VEHICULO_SIN_HABILITACION'
  );

---

-- Si el caso ya existía, la guía nueva no entra en el INSERT. Se vincula ahora.
UPDATE inspection_case c
SET waybill_id = (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-exceso-a')
FROM company e, vehicle v
WHERE e.id = c.company_id AND v.id = c.vehicle_id
  AND e.rut = '214567890012' AND v.license_plate = 'FIS-SEED-A'
  AND c.status = 'DETECTADA' AND c.violation_type = 'EXCESO_CARGA'
  AND c.waybill_id IS NULL;

---

UPDATE inspection_case c
SET waybill_id = (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-habilitacion-a')
FROM company e, vehicle v
WHERE e.id = c.company_id AND v.id = c.vehicle_id
  AND e.rut = '214567890012' AND v.license_plate = 'FIS-SEED-A'
  AND c.status = 'NOTIFICADA' AND c.violation_type = 'VEHICULO_SIN_HABILITACION'
  AND c.waybill_id IS NULL;

---

UPDATE inspection_case c
SET waybill_id = (SELECT min(w.id) FROM waybill w WHERE w.created_by = 'seed-fiscalizacion-b')
FROM company e, vehicle v
WHERE e.id = c.company_id AND v.id = c.vehicle_id
  AND e.rut = '219876540013' AND v.license_plate = 'FIS-SEED-B'
  AND ((c.status = 'CONFIRMADA' AND c.violation_type = 'EXCESO_CARGA')
    OR (c.status = 'DESESTIMADA' AND c.violation_type = 'VEHICULO_SIN_HABILITACION'))
  AND c.waybill_id IS NULL;

---

INSERT INTO defense (case_id, body)
SELECT c.id, 'La empresa presenta su descargo dentro del plazo de prueba.'
FROM inspection_case c
JOIN company e ON e.id = c.company_id
JOIN vehicle v ON v.id = c.vehicle_id
WHERE e.rut = '214567890012'
  AND v.license_plate = 'FIS-SEED-A'
  AND c.status = 'EN_DESCARGO'
  AND c.violation_type = 'DESVIO_DE_RUTA'
  AND NOT EXISTS (SELECT 1 FROM defense d WHERE d.case_id = c.id);

---

-- Los casos de este seed se insertan directo, sin pasar por el notificador.
-- Sin estas filas, Avisos queda vacío aunque el caso ya esté notificado.
ALTER TABLE company_notification DROP CONSTRAINT IF EXISTS company_notification_notification_type_check;

---

ALTER TABLE company_notification ADD CONSTRAINT company_notification_notification_type_check
    CHECK (notification_type IN ('CASO_GENERADO', 'DESCARGO_PRESENTADO', 'CASO_RESUELTO'));

---

UPDATE inspection_case c
SET evidence = CASE c.violation_type
        WHEN 'EXCESO_CARGA' THEN 'Vehículo ' || v.license_plate || ' pesó por encima de la capacidad declarada.'
        WHEN 'VEHICULO_SIN_HABILITACION' THEN 'Vehículo ' || v.license_plate || ' circuló con el PNC o la ITV vencidos.'
        WHEN 'VIAJE_SIN_GUIA' THEN 'Vehículo ' || v.license_plate || ' registró actividad sin un viaje asignado y en curso.'
        WHEN 'DESVIO_DE_RUTA' THEN 'Vehículo ' || v.license_plate || ' se apartó de la ruta prevista.'
        ELSE c.evidence
    END
FROM vehicle v
WHERE v.id = c.vehicle_id
  AND v.license_plate IN ('FIS-SEED-A', 'FIS-SEED-B')
  AND c.evidence IS NULL;

---

INSERT INTO company_notification (company_id, case_id, notification_type, message, created_at)
SELECT c.company_id, c.id, 'CASO_GENERADO',
       'Se generó un caso por ' || CASE c.violation_type
           WHEN 'EXCESO_CARGA' THEN 'exceso de carga'
           WHEN 'VEHICULO_SIN_HABILITACION' THEN 'vehículo sin habilitación'
           WHEN 'VIAJE_SIN_GUIA' THEN 'viaje sin guía'
           WHEN 'DESVIO_DE_RUTA' THEN 'desvío de ruta'
           ELSE 'infracción'
       END || '.',
       COALESCE(c.detected_at, CURRENT_TIMESTAMP)
FROM inspection_case c
WHERE c.status <> 'DETECTADA'
  AND NOT EXISTS (
      SELECT 1 FROM company_notification n
      WHERE n.case_id = c.id AND n.notification_type = 'CASO_GENERADO'
  );

---

INSERT INTO company_notification (company_id, case_id, notification_type, message, created_at)
SELECT c.company_id, c.id, 'DESCARGO_PRESENTADO',
       'Se presentó el descargo del caso.',
       COALESCE(c.detected_at, CURRENT_TIMESTAMP)
FROM inspection_case c
WHERE c.status = 'EN_DESCARGO'
  AND NOT EXISTS (
      SELECT 1 FROM company_notification n
      WHERE n.case_id = c.id AND n.notification_type = 'DESCARGO_PRESENTADO'
  );

---

INSERT INTO company_notification (company_id, case_id, notification_type, message, created_at)
SELECT c.company_id, c.id, 'CASO_RESUELTO',
       'La infracción fue ' || CASE c.status
           WHEN 'CONFIRMADA' THEN 'confirmada'
           ELSE 'desestimada'
       END || '.',
       COALESCE(c.detected_at, CURRENT_TIMESTAMP)
FROM inspection_case c
WHERE c.status IN ('CONFIRMADA', 'DESESTIMADA')
  AND NOT EXISTS (
      SELECT 1 FROM company_notification n
      WHERE n.case_id = c.id AND n.notification_type = 'CASO_RESUELTO'
  );
