-- =====================================================================
-- Tabla para el modulo JWT (Clase 10). Ejecutar en MySQL (esquema 'ine').
--   C:\xampp\mysql\bin\mysql.exe -u root ine < src/main/resources/sql/jwt_schema.sql
--
-- La aplicacion NO la crea sola porque spring.jpa.hibernate.ddl-auto=none
-- (los schemas heredados del INE no se tocan). El refresh token se guarda
-- como SHA-256 (token_hash) y es de un solo uso (usado=0/1).
-- =====================================================================

CREATE TABLE IF NOT EXISTS jwt_refresh_token (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  username   VARCHAR(15)  NOT NULL,          -- login de la tabla 'admin'
  token_hash VARCHAR(64)  NOT NULL UNIQUE,   -- SHA-256 hex del token (nunca en claro)
  vence      DATETIME     NOT NULL,          -- fecha de expiracion
  usado      INT          NOT NULL DEFAULT 0,-- 0 = disponible, 1 = canjeado/revocado
  creado_en  DATETIME     NOT NULL
);

-- ----------------------------------------------------------------------------
-- Cuentas de prueba (formato legado base64(sha256) que reconoce
-- CompatiblePasswordEncoder). Claves reales en claro:
--   admin        / ClaveAdmin9!    (nivel 3 -> ADMIN)
--   supervisor   / ClaveSuper9!    (nivel 2 -> SUPERVISOR)
--   encuestador  / ClaveCampo9!    (nivel 1 -> OPERADOR)
-- Solo para desarrollo local. En produccion usa tus cuentas reales de 'admin'.
-- ----------------------------------------------------------------------------
-- INSERT INTO admin (nombre, apellido, correo, nivel, usuario, pass, sw, active, admin)
--   VALUES ('Admin','Panel','admin@ine.py',3,'admin','8vZXKnKiQUmDgc+RQup9Nxore34+0vLBNnBPZOD4MLE=',1,1,1);
-- INSERT INTO admin (nombre, apellido, correo, nivel, usuario, pass, sw, active, admin)
--   VALUES ('Super','Visor','super@ine.py',2,'supervisor','SHIujwQZ7z+YDHCM+Y0yNri9uyXC1qcjghbEHM0n460=',1,1,0);
-- INSERT INTO admin (nombre, apellido, correo, nivel, usuario, pass, sw, active, admin)
--   VALUES ('Campo','Operador','campo@ine.py',1,'encuestador','myQgc8fXcSOVIXJCXwoUF/p5T1MiMXo3UKHkzyev3os=',1,1,0);
