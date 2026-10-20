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

INSERT INTO empresa (nombre, rut, nro_registro)
SELECT 'Transportes del Litoral S.A.', '214567890012', '12345'
WHERE NOT EXISTS (SELECT 1 FROM empresa WHERE rut = '214567890012');

---

INSERT INTO empresa (nombre, rut, nro_registro)
SELECT 'Transportes del Este S.A.', '219876540013', '67890'
WHERE NOT EXISTS (SELECT 1 FROM empresa WHERE rut = '219876540013');

---

INSERT INTO vehiculo (empresa_id, matricula, configuracion)
SELECT e.id, 'FIS-SEED-A', 'Seed fiscalizacion'
FROM empresa e
WHERE e.rut = '214567890012'
  AND NOT EXISTS (SELECT 1 FROM vehiculo WHERE matricula = 'FIS-SEED-A');

---

INSERT INTO vehiculo (empresa_id, matricula, configuracion)
SELECT e.id, 'FIS-SEED-B', 'Seed fiscalizacion'
FROM empresa e
WHERE e.rut = '219876540013'
  AND NOT EXISTS (SELECT 1 FROM vehiculo WHERE matricula = 'FIS-SEED-B');

---

INSERT INTO perfil_ciudadano (uid, nombre, email, rol, empresa_id)
SELECT 'dev-funcionario', 'Funcionario de prueba', 'dev-funcionario@prueba.local', 'FUNCIONARIO', NULL
WHERE NOT EXISTS (SELECT 1 FROM perfil_ciudadano WHERE uid = 'dev-funcionario');

---

INSERT INTO perfil_ciudadano (uid, nombre, email, rol, empresa_id)
SELECT 'dev-ciudadano-a', 'Ciudadano empresa A', 'dev-ciudadano-a@prueba.local', 'CIUDADANO', e.id
FROM empresa e
WHERE e.rut = '214567890012'
  AND NOT EXISTS (SELECT 1 FROM perfil_ciudadano WHERE uid = 'dev-ciudadano-a');

---

INSERT INTO perfil_ciudadano (uid, nombre, email, rol, empresa_id)
SELECT 'dev-ciudadano-b', 'Ciudadano empresa B', 'dev-ciudadano-b@prueba.local', 'CIUDADANO', e.id
FROM empresa e
WHERE e.rut = '219876540013'
  AND NOT EXISTS (SELECT 1 FROM perfil_ciudadano WHERE uid = 'dev-ciudadano-b');

---

INSERT INTO perfil_ciudadano (uid, nombre, email, rol, empresa_id)
SELECT 'dev-chofer', 'Chofer empresa A', 'dev-chofer@prueba.local', 'CHOFER', e.id
FROM empresa e
WHERE e.rut = '214567890012'
  AND NOT EXISTS (SELECT 1 FROM perfil_ciudadano WHERE uid = 'dev-chofer');

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'EXCESO_CARGA', 'DETECTADA', 0, e.id, v.id, NULL
FROM empresa e
JOIN vehiculo v ON v.empresa_id = e.id AND v.matricula = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'DETECTADA' AND c.violation_type = 'EXCESO_CARGA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'VEHICULO_SIN_HABILITACION', 'NOTIFICADA', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date
FROM empresa e
JOIN vehiculo v ON v.empresa_id = e.id AND v.matricula = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'NOTIFICADA' AND c.violation_type = 'VEHICULO_SIN_HABILITACION'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'VIAJE_SIN_GUIA', 'NOTIFICADA', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 30
FROM empresa e
JOIN vehiculo v ON v.empresa_id = e.id AND v.matricula = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'NOTIFICADA' AND c.violation_type = 'VIAJE_SIN_GUIA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'DESVIO_DE_RUTA', 'EN_DESCARGO', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 1
FROM empresa e
JOIN vehiculo v ON v.empresa_id = e.id AND v.matricula = 'FIS-SEED-A'
WHERE e.rut = '214567890012'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'EN_DESCARGO' AND c.violation_type = 'DESVIO_DE_RUTA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'EXCESO_CARGA', 'CONFIRMADA', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20
FROM empresa e
JOIN vehiculo v ON v.empresa_id = e.id AND v.matricula = 'FIS-SEED-B'
WHERE e.rut = '219876540013'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'CONFIRMADA' AND c.violation_type = 'EXCESO_CARGA'
  );

---

INSERT INTO inspection_case (violation_type, status, version, company_id, vehicle_id, notification_date)
SELECT 'VEHICULO_SIN_HABILITACION', 'DESESTIMADA', 0, e.id, v.id, (CURRENT_TIMESTAMP AT TIME ZONE 'America/Montevideo')::date - 20
FROM empresa e
JOIN vehiculo v ON v.empresa_id = e.id AND v.matricula = 'FIS-SEED-B'
WHERE e.rut = '219876540013'
  AND NOT EXISTS (
      SELECT 1 FROM inspection_case c
      WHERE c.company_id = e.id AND c.status = 'DESESTIMADA' AND c.violation_type = 'VEHICULO_SIN_HABILITACION'
  );

---

INSERT INTO defense (case_id, body)
SELECT c.id, 'La empresa presenta su descargo dentro del plazo de prueba.'
FROM inspection_case c
JOIN empresa e ON e.id = c.company_id
JOIN vehiculo v ON v.id = c.vehicle_id
WHERE e.rut = '214567890012'
  AND v.matricula = 'FIS-SEED-A'
  AND c.status = 'EN_DESCARGO'
  AND c.violation_type = 'DESVIO_DE_RUTA'
  AND NOT EXISTS (SELECT 1 FROM defense d WHERE d.case_id = c.id);
