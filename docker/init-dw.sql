-- Se ejecuta en la BD inicial (tidesk_db) y crea la base analítica tidesk_dw
SELECT 'CREATE DATABASE tidesk_dw'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'tidesk_dw')\gexec

\connect tidesk_dw

CREATE SCHEMA IF NOT EXISTS dw;

CREATE TABLE IF NOT EXISTS dw.dim_tiempo (
    id_tiempo SERIAL PRIMARY KEY,
    fecha DATE NOT NULL UNIQUE,
    anio SMALLINT NOT NULL,
    mes SMALLINT NOT NULL,
    dia SMALLINT NOT NULL,
    nombre_mes VARCHAR(20) NOT NULL
);

CREATE TABLE IF NOT EXISTS dw.dim_prioridad (
    id_prioridad SERIAL PRIMARY KEY,
    codigo VARCHAR(20) NOT NULL UNIQUE,
    horas_resolucion INT NOT NULL
);

CREATE TABLE IF NOT EXISTS dw.dim_activo (
    id_activo SERIAL PRIMARY KEY,
    etiqueta_inventario VARCHAR(100) NOT NULL UNIQUE,
    tipo VARCHAR(40),
    ubicacion VARCHAR(120)
);

CREATE TABLE IF NOT EXISTS dw.fact_tickets (
    id_fact SERIAL PRIMARY KEY,
    ticket_id BIGINT NOT NULL UNIQUE,
    id_tiempo_creacion INT REFERENCES dw.dim_tiempo(id_tiempo),
    id_prioridad INT REFERENCES dw.dim_prioridad(id_prioridad),
    id_activo INT REFERENCES dw.dim_activo(id_activo),
    estado VARCHAR(30) NOT NULL,
    sla_vencido BOOLEAN NOT NULL DEFAULT FALSE,
    tiempo_resolucion_horas NUMERIC(10, 2)
);