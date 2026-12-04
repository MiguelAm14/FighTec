-- be-002 (DB-13): base para las pruebas contra PostgreSQL real (TEST_DATABASE_URL).
-- PostgreSQL solo ejecuta este script al crear el volumen por primera vez.
-- Si el volumen ya existía, crea la base a mano (ver backend/README.md §4).
CREATE DATABASE fightec_test;
