CREATE TABLE aktivitetsplikt_11_7_varselgjenbruk
(
    behandling_id       BIGINT NOT NULL REFERENCES behandling (id) ON DELETE CASCADE,
    vurdering_opprettet TIMESTAMP(3) NOT NULL,
    kildebehandling_id  BIGINT NOT NULL REFERENCES behandling (id) ON DELETE CASCADE,
    varselreferanse     UUID NOT NULL,
    begrunnelse         TEXT NOT NULL,
    bekreftet_av        VARCHAR(50) NOT NULL,
    opprettet_tid       TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (behandling_id, vurdering_opprettet)
);

CREATE INDEX aktivitetsplikt_11_7_varselgjenbruk_kilde_idx
    ON aktivitetsplikt_11_7_varselgjenbruk (kildebehandling_id);
