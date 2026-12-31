-- Seguro que tomó la mano cuando el crupier mostraba un as, y su valor esperado por peso en ese momento.
alter table mano add column seguro numeric(14, 2) check (seguro > 0);
alter table mano add column ve_seguro double precision;
