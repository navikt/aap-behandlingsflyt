-- Additiv migrering: nullable kolonne. Eldre rader har ingen relevant dato og leses som sakens
-- rettighetsperiode.fom frem til de er backfylt.
ALTER TABLE INNTEKT_I_NORGE_FORUTGAAENDE
    ADD COLUMN relevant_dato DATE;
