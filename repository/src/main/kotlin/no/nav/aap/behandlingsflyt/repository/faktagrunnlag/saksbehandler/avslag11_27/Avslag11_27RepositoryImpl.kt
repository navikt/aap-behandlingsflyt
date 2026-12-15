package no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.avslag11_27

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.behandling.samordning.Ytelse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.repository.grunnlagsutvalg
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.lookup.repository.Factory
import org.slf4j.LoggerFactory
import java.time.Instant
import java.time.LocalDateTime

class Avslag11_27RepositoryImpl(private val connection: DBConnection) : Avslag11_27Repository {

    private val log = LoggerFactory.getLogger(javaClass)

    companion object : Factory<Avslag11_27Repository> {
        override fun konstruer(connection: DBConnection): Avslag11_27Repository {
            return Avslag11_27RepositoryImpl(connection)
        }
    }

    override fun lagre(behandlingId: BehandlingId, vurderinger: Set<Avslag11_27Vurdering>) {
        if (hentHvisEksisterer(behandlingId) != null) {
            deaktiverEksisterendeGrunnlag(behandlingId)
        }

        if (vurderinger.isEmpty()) return

        val vurderingerId = lagreAvslag11_27Vurderinger(vurderinger)
        connection.execute(
            """
                INSERT INTO avslag_11_27_grunnlag (behandling_id, avslag_11_27_vurderinger_id, opprettet_tid) VALUES (?, ?, ?)
            """.trimIndent()
        ) {
            setParams {
                setLong(1, behandlingId.id)
                setLong(2, vurderingerId)
                setInstant(3, Instant.now())
            }
        }

    }

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): Avslag11_27Grunnlag? {
        val vurderinger = connection.querySet(
            """
            SELECT
                v.referanse                                 AS v_referanse,
                v.begrunnelse                               AS v_begrunnelse,
                v.har_annen_full_ytelse                     AS v_har_annen_full_ytelse,
                v.brukers_ytelse                            AS v_brukers_ytelse,
                v.brukers_ytelse_tom                        AS v_brukers_ytelse_tom,
                v.har_sykepengegrunnlag_over_2g             AS v_har_sykepengegrunnlag_over_2g,
                v.har_arbeidsgiver_sykepenger_utbetaling    AS v_har_arbeidsgiver_sykepenger_utbetaling,
                v.skal_avslaas_1127                         AS v_skal_avslaas_1127,
                v.vurdert_i_behandling                      AS v_vurdert_i_behandling,
                v.vurdert_tidspunkt                         AS v_vurdert_tidspunkt,
                v.vurdert_av                                AS v_vurdert_av
            FROM ${grunnlagsutvalg("avslag_11_27_grunnlag", tidspunkt)} g
            LEFT JOIN avslag_11_27_vurdering v ON v.avslag_11_27_vurderinger_id = g.avslag_11_27_vurderinger_id
        """.trimIndent()
        ) {
            setParams {
                setLong(1, behandlingId.id)
                if (tidspunkt != null) setLocalDateTime(2, tidspunkt)
            }
            setRowMapper {
                Avslag11_27Vurdering(
                    referanse = Kravreferanse(it.getUUID("v_referanse")),
                    begrunnelse = it.getString("v_begrunnelse"),
                    harAnnenFullYtelse = it.getBoolean("v_har_annen_full_ytelse"),
                    brukersYtelse = it.getStringOrNull("v_brukers_ytelse")?.let { Ytelse.valueOf(it) },
                    brukersYtelseTom = it.getLocalDateOrNull("v_brukers_ytelse_tom"),
                    harSykepengegrunnlagOver2G = it.getBooleanOrNull("v_har_sykepengegrunnlag_over_2g"),
                    harArbeidsgiverSykepengerUtbetaling = it.getBooleanOrNull("v_har_arbeidsgiver_sykepenger_utbetaling"),
                    skalAvslås1127 = it.getBooleanOrNull("v_skal_avslaas_1127"),
                    vurdertIBehandling = BehandlingId(it.getLong("v_vurdert_i_behandling")),
                    opprettet = it.getInstant("v_vurdert_tidspunkt"),
                    vurdertAv = Bruker(it.getString("v_vurdert_av"))
                )
            }
        }

        if (vurderinger.isEmpty()) return null

        return Avslag11_27Grunnlag(
            vurderinger = vurderinger
        )
    }

    override fun tilbakestillGrunnlag(behandlingId: BehandlingId, forrigeBehandling: BehandlingId?) {
        val eksisternedeGrunnlagId = hentGrunnlagsId(behandlingId)

        if (eksisternedeGrunnlagId != null) {
            deaktiverEksisterendeGrunnlag(behandlingId)
        }

        if (forrigeBehandling != null) {
            kopier(forrigeBehandling, behandlingId)
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        require(fraBehandling != tilBehandling)
        hentHvisEksisterer(fraBehandling) ?: return

        connection.execute(
            """
                INSERT INTO avslag_11_27_grunnlag (behandling_id, avslag_11_27_vurderinger_id, opprettet_tid)
                SELECT ?, avslag_11_27_vurderinger_id, ?
                FROM avslag_11_27_grunnlag
                WHERE aktiv AND behandling_id = ?
                """.trimIndent()
        ) {
            setParams {
                setLong(1, tilBehandling.toLong())
                setInstant(2, Instant.now())
                setLong(3, fraBehandling.toLong())
            }
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        val vurderingIds = getAvslag11_27VurderingerIds(behandlingId)

        val deletedRows = connection.executeReturnUpdated(
            """
            DELETE FROM avslag_11_27_grunnlag WHERE behandling_id = ?;
            DELETE FROM avslag_11_27_vurdering WHERE avslag_11_27_vurderinger_id = ANY(?::bigint[]);
            DELETE FROM avslag_11_27_vurderinger WHERE id = ANY(?::bigint[]);
        """.trimIndent()
        ) {
            setParams {
                setLong(1, behandlingId.id)
                setLongArray(2, vurderingIds)
                setLongArray(3, vurderingIds)
            }
        }

        log.info("Slettet $deletedRows rader for avslag_11_27 på behandling ${behandlingId.id}")
    }

    private fun hentGrunnlagsId(behandlingsId: BehandlingId): Long? {
        val hentGrunnlagQuery = """
            SELECT ID FROM avslag_11_27_grunnlag WHERE behandling_id = ? AND AKTIV = TRUE
        """.trimIndent()

        return connection.queryFirstOrNull<Long>(hentGrunnlagQuery) {
            setParams {
                setLong(1, behandlingsId.toLong())
            }
            setRowMapper { it.getLong("ID") }
        }
    }

    private fun deaktiverEksisterendeGrunnlag(behandlingId: BehandlingId) {
        connection.execute("UPDATE avslag_11_27_grunnlag SET aktiv = FALSE WHERE aktiv AND BEHANDLING_ID = ?") {
            setParams {
                setLong(1, behandlingId.toLong())
            }
            setResultValidator { rowsUpdated ->
                require(rowsUpdated == 1)
            }
        }
    }

    private fun getAvslag11_27VurderingerIds(behandlingId: BehandlingId): List<Long> = connection.queryList(
        """
        SELECT avslag_11_27_vurderinger_id
        FROM avslag_11_27_grunnlag
        WHERE behandling_id = ? AND avslag_11_27_vurderinger_id is not null
        """.trimIndent()
    ) {
        setParams {
            setLong(1, behandlingId.id)
        }
        setRowMapper {
            it.getLong("avslag_11_27_vurderinger_id")
        }
    }

    private fun lagreAvslag11_27Vurderinger(vurderinger: Set<Avslag11_27Vurdering>): Long {

        val vuderingerId = connection.executeReturnKey(
            "INSERT INTO avslag_11_27_vurderinger (opprettet_tid) VALUES (?)"
        ) {
            setParams {
                setInstant(1, Instant.now())
            }
        }

        val query = """
                INSERT INTO avslag_11_27_vurdering 
                (referanse, begrunnelse, har_annen_full_ytelse, brukers_ytelse, brukers_ytelse_tom, har_sykepengegrunnlag_over_2g, har_arbeidsgiver_sykepenger_utbetaling, skal_avslaas_1127, vurdert_i_behandling, vurdert_tidspunkt, vurdert_av, avslag_11_27_vurderinger_id) 
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()

        connection.executeBatch(query, vurderinger) {
            setParams { vurdering ->
                setUUID(1, vurdering.referanse.verdi)
                setString(2, vurdering.begrunnelse)
                setBoolean(3, vurdering.harAnnenFullYtelse)
                setString(4, vurdering.brukersYtelse?.name)
                setLocalDate(5, vurdering.brukersYtelseTom)
                setBoolean(6, vurdering.harSykepengegrunnlagOver2G)
                setBoolean(7, vurdering.harArbeidsgiverSykepengerUtbetaling)
                setBoolean(8, vurdering.skalAvslås1127)
                setLong(9, vurdering.vurdertIBehandling.toLong())
                setInstant(10, vurdering.opprettet)
                setString(11, vurdering.vurdertAv.toString())
                setLong(12, vuderingerId)
            }
        }

        return vuderingerId
    }

}