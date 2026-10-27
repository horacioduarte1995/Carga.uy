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

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'EXCESO_CARGA', 'DETECTADA', 0, e.id, v.id, NULL
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'DETECTADA' AND c.violation_type = 'EXCESO_CARGA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'VEHICULO_SIN_HABILITACION', 'NOTIFICADA', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'NOTIFICADA' AND c.violation_type = 'VEHICULO_SIN_HABILITACION'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'VIAJE_SIN_GUIA', 'NOTIFICADA', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 30
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'NOTIFICADA' AND c.violation_type = 'VIAJE_SIN_GUIA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'DESVIO_DE_RUTA', 'EN_DESCARGO', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 1
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'EN_DESCARGO' AND c.violation_type = 'DESVIO_DE_RUTA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'EXCESO_CARGA', 'CONFIRMADA', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-B'
WHERE e.rut = '219876540013'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'CONFIRMADA' AND c.violation_type = 'EXCESO_CARGA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'VEHICULO_SIN_HABILITACION', 'DESESTIMADA', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20
FROM company e
JOIN vehicle v ON v.company_id = e.id AND v.license_plate = 'FIS-SEED-B'
WHERE e.rut = '219876540013'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'DESESTIMADA' AND c.violation_type = 'VEHICULO_SIN_HABILITACION'
  );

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
