-- Sprint 4 (TID-47): los indicadores del dashboard (RF-15) filtran los tickets por rango
-- de fecha de creación. Sin este índice, cada consulta recorre la tabla completa.
CREATE INDEX ix_ticket_creado_en ON ticket (creado_en);
