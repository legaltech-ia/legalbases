-- Hibernate escribe en el esquema `legal_bases` (default_schema en application.yaml) y
-- `ddl-auto: update` crea las tablas pero NO el esquema. En produccion lo crea quien
-- aprovisiona la base; aqui lo crea esto.
CREATE SCHEMA IF NOT EXISTS legal_bases;
