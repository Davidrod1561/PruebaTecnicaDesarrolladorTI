-- Semilla de datos: el enunciado no pide endpoint de creación de pólizas,
-- así que se cargan casos representativos para poder probar todos los endpoints.

-- Usuarios demo (password con BCrypt): admin/admin123 y consulta/consulta123
INSERT INTO usuario (id, username, password_hash, nombre, rol) VALUES
  (1, 'admin',    '$2a$10$j.DkMBi9ifI56QUwnn4G7OvVkzCmdV2W.p3iigiCsgd..SwHNN7z2', 'Administrador Demo', 'ADMIN'),
  (2, 'consulta', '$2a$10$TQePyU5c.Gm0SI88.Z/xs.0KWYi9512qXyPkPTmgYT6Xx6pXrVO7i', 'Usuario de Consulta', 'CONSULTA');

INSERT INTO poliza (id, numero_poliza, tipo, estado, tomador, fecha_inicio, fecha_fin, vigencia_meses, canon_mensual, prima) VALUES
  (1, 'POL-001', 'INDIVIDUAL', 'ACTIVA',    'Juan Pérez',                      '2026-03-01', '2027-03-01', 12, 1000000.00, 12000000.00),
  (2, 'POL-002', 'COLECTIVA',  'ACTIVA',    'Inmobiliaria Los Andes',          '2026-01-15', '2027-01-15', 12, 4500000.00, 54000000.00),
  (3, 'POL-003', 'INDIVIDUAL', 'CANCELADA', 'María Gómez',                     '2025-10-01', '2026-10-01', 12,  850000.00, 10200000.00),
  (4, 'POL-004', 'COLECTIVA',  'RENOVADA',  'Administradora Torres del Parque','2026-06-01', '2027-06-01', 12, 2400000.00, 28800000.00);

INSERT INTO riesgo (id, poliza_id, direccion_inmueble, arrendatario, estado) VALUES
  (1, 1, 'Calle 10 # 5-23, Bogotá',              'Juan Pérez',    'ACTIVO'),
  (2, 2, 'Carrera 15 # 80-45 Apto 301, Bogotá',  'Carlos Ruiz',   'ACTIVO'),
  (3, 2, 'Calle 134 # 9-51 Apto 502, Bogotá',    'Laura Torres',  'ACTIVO'),
  (4, 2, 'Avenida 68 # 22-10 Local 3, Bogotá',   'Pedro Salazar', 'ACTIVO'),
  (5, 3, 'Carrera 7 # 45-12, Bogotá',            'María Gómez',   'CANCELADO'),
  (6, 4, 'Calle 85 # 11-30 Apto 201, Bogotá',    'Ana Mejía',     'ACTIVO'),
  (7, 4, 'Carrera 50 # 100-20, Medellín',        'Jorge Lema',    'ACTIVO');

-- Se insertaron ids explícitos: reiniciar las secuencias identity para que
-- los próximos INSERT de la aplicación no colisionen con la semilla.
ALTER TABLE usuario ALTER COLUMN id RESTART WITH 100;
ALTER TABLE poliza ALTER COLUMN id RESTART WITH 100;
ALTER TABLE riesgo ALTER COLUMN id RESTART WITH 100;
