-- Additiv migrering: nullable kolonne.
ALTER TABLE INNTEKT_I_NORGE_FORUTGAAENDE
    ADD COLUMN relevant_dato DATE;

-- Eldre rader ble hentet i forhold til rettighetsperiodens start. Aggregatet kan deles mellom behandlinger
-- (kopier), men alle behandlinger peker på samme sak, så fom er entydig.
UPDATE INNTEKT_I_NORGE_FORUTGAAENDE inntekt
SET relevant_dato = fra_sak.fom
FROM (SELECT g.inntekter_i_norge_id AS aggregat_id, MIN(LOWER(s.rettighetsperiode)) AS fom
      FROM FORUTGAAENDE_MEDLEMSKAP_ARBEID_OG_INNTEKT_I_NORGE_GRUNNLAG g
               JOIN BEHANDLING b ON b.id = g.behandling_id
               JOIN SAK s ON s.id = b.sak_id
      GROUP BY g.inntekter_i_norge_id) fra_sak
WHERE inntekt.inntekter_i_norge_id = fra_sak.aggregat_id
  AND inntekt.relevant_dato IS NULL;
