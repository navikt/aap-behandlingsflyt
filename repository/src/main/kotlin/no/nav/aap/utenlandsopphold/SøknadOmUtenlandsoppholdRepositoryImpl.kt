package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.lookup.repository.Factory
import org.slf4j.LoggerFactory

class SøknadOmUtenlandsoppholdRepositoryImpl(
    private val connection: DBConnection
) : SøknadOmUtenlandsoppholdRepository {
    private val log = LoggerFactory.getLogger(javaClass)

    companion object : Factory<SøknadOmUtenlandsoppholdRepositoryImpl> {
        override fun konstruer(connection: DBConnection): SøknadOmUtenlandsoppholdRepositoryImpl {
            return SøknadOmUtenlandsoppholdRepositoryImpl(connection)
        }
    }

    override fun hentHvisEksisterer(behandlingId: BehandlingId): SøknadOmUtenlandsoppholdGrunnlag? {
        val vurderingerId = hentAktivVurderingerId(behandlingId) ?: return null

        val opphold = connection.queryList(
            """
            SELECT LAND, PERIODE, GODKJENT, VURDERT_AV, VURDERT_TIDSPUNKT, VURDERT_I_BEHANDLING
            FROM SOKNAD_OM_UTENLANDSOPPHOLD_VURDERING
            WHERE VURDERINGER_ID = ?
            ORDER BY LOWER(PERIODE), ID
            """.trimIndent()
        ) {
            setParams { setLong(1, vurderingerId) }
            setRowMapper { row ->
                row.getBoolean("GODKJENT") to Opphold(
                    land = row.getString("LAND"),
                    periode = row.getPeriode("PERIODE"),
                    vurdertAv = row.getBruker("VURDERT_AV"),
                    vurdertTidspunkt = row.getLocalDateTime("VURDERT_TIDSPUNKT"),
                    vurdertIBehandling = BehandlingId(row.getLong("VURDERT_I_BEHANDLING")),
                )
            }
        }

        val begrunnelser = connection.queryList(
            """
            SELECT UTFALL, BEGRUNNELSE, VURDERT_AV, VURDERT_TIDSPUNKT, VURDERT_I_BEHANDLING
            FROM SOKNAD_OM_UTENLANDSOPPHOLD_BEGRUNNELSE
            WHERE VURDERINGER_ID = ?
            ORDER BY ID
            """.trimIndent()
        ) {
            setParams { setLong(1, vurderingerId) }
            setRowMapper { row ->
                SøknadOmUtenlandsoppholdBegrunnelse(
                    utfall = row.getEnum("UTFALL"),
                    begrunnelse = row.getString("BEGRUNNELSE"),
                    vurdertAv = row.getBruker("VURDERT_AV"),
                    vurdertTidspunkt = row.getLocalDateTime("VURDERT_TIDSPUNKT"),
                    vurdertIBehandling = BehandlingId(row.getLong("VURDERT_I_BEHANDLING")),
                )
            }
        }

        val (godkjente, underkjente) = opphold.partition { (godkjent, _) -> godkjent }
        return SøknadOmUtenlandsoppholdGrunnlag(
            godkjente = godkjente.map { it.second },
            underkjente = underkjente.map { it.second },
            begrunnelser = begrunnelser,
        )
    }

    private fun hentAktivVurderingerId(behandlingId: BehandlingId): Long? = connection.queryFirstOrNull(
        "SELECT VURDERINGER_ID FROM SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG WHERE AKTIV AND BEHANDLING_ID = ?"
    ) {
        setParams { setLong(1, behandlingId.toLong()) }
        setRowMapper { row -> row.getLong("VURDERINGER_ID") }
    }

    override fun lagre(behandlingId: BehandlingId, grunnlag: SøknadOmUtenlandsoppholdGrunnlag?) {
        val eksisterende = hentHvisEksisterer(behandlingId)
        if ((eksisterende == null && grunnlag == null) || grunnlag?.erSammeVurderingSom(eksisterende) == true) {
            return
        }
        deaktiverEksisterende(behandlingId)
        if (grunnlag == null) {
            return
        }

        val vurderingerId = connection.executeReturnKey(
            "INSERT INTO SOKNAD_OM_UTENLANDSOPPHOLD_VURDERINGER DEFAULT VALUES"
        )

        connection.executeBatch(
            """
            INSERT INTO SOKNAD_OM_UTENLANDSOPPHOLD_VURDERING
            (VURDERINGER_ID, LAND, PERIODE, GODKJENT, VURDERT_AV, VURDERT_TIDSPUNKT, VURDERT_I_BEHANDLING)
            VALUES (?, ?, ?::daterange, ?, ?, ?, ?)
            """.trimIndent(),
            grunnlag.godkjente.map { true to it } + grunnlag.underkjente.map { false to it }
        ) {
            setParams { (godkjent, opphold) ->
                setLong(1, vurderingerId)
                setString(2, opphold.land)
                setPeriode(3, opphold.periode)
                setBoolean(4, godkjent)
                setBruker(5, opphold.vurdertAv)
                setLocalDateTime(6, opphold.vurdertTidspunkt)
                setLong(7, opphold.vurdertIBehandling.toLong())
            }
        }

        connection.executeBatch(
            """
            INSERT INTO SOKNAD_OM_UTENLANDSOPPHOLD_BEGRUNNELSE
            (VURDERINGER_ID, UTFALL, BEGRUNNELSE, VURDERT_AV, VURDERT_TIDSPUNKT, VURDERT_I_BEHANDLING)
            VALUES (?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            grunnlag.begrunnelser
        ) {
            setParams {
                setLong(1, vurderingerId)
                setEnumName(2, it.utfall)
                setString(3, it.begrunnelse)
                setBruker(4, it.vurdertAv)
                setLocalDateTime(5, it.vurdertTidspunkt)
                setLong(6, it.vurdertIBehandling.toLong())
            }
        }

        connection.execute(
            "INSERT INTO SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG (BEHANDLING_ID, VURDERINGER_ID) VALUES (?, ?)"
        ) {
            setParams {
                setLong(1, behandlingId.toLong())
                setLong(2, vurderingerId)
            }
        }
    }

    private fun deaktiverEksisterende(behandlingId: BehandlingId) {
        connection.execute(
            "UPDATE SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG SET AKTIV = FALSE WHERE AKTIV AND BEHANDLING_ID = ?"
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        require(fraBehandling != tilBehandling)
        connection.execute(
            """
            INSERT INTO SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG (BEHANDLING_ID, VURDERINGER_ID)
            SELECT ?, VURDERINGER_ID FROM SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG WHERE AKTIV AND BEHANDLING_ID = ?
            """.trimIndent()
        ) {
            setParams {
                setLong(1, tilBehandling.toLong())
                setLong(2, fraBehandling.toLong())
            }
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        // Vurderinger kan være delt med andre behandlinger via kopier, og slettes bare når ingen andre bruker dem.
        val vurderingerIds = connection.queryList(
            """
            SELECT DISTINCT g.VURDERINGER_ID
            FROM SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG g
            WHERE g.BEHANDLING_ID = ?
              AND NOT EXISTS (
                SELECT 1 FROM SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG annen
                WHERE annen.VURDERINGER_ID = g.VURDERINGER_ID AND annen.BEHANDLING_ID <> g.BEHANDLING_ID
              )
            """.trimIndent()
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
            setRowMapper { row -> row.getLong("VURDERINGER_ID") }
        }

        val slettedeRader = connection.executeReturnUpdated(
            """
            DELETE FROM SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG WHERE BEHANDLING_ID = ?;
            DELETE FROM SOKNAD_OM_UTENLANDSOPPHOLD_VURDERING WHERE VURDERINGER_ID = ANY(?::bigint[]);
            DELETE FROM SOKNAD_OM_UTENLANDSOPPHOLD_BEGRUNNELSE WHERE VURDERINGER_ID = ANY(?::bigint[]);
            DELETE FROM SOKNAD_OM_UTENLANDSOPPHOLD_VURDERINGER WHERE ID = ANY(?::bigint[]);
            """.trimIndent()
        ) {
            setParams {
                setLong(1, behandlingId.toLong())
                setLongArray(2, vurderingerIds)
                setLongArray(3, vurderingerIds)
                setLongArray(4, vurderingerIds)
            }
        }
        log.info("Slettet $slettedeRader rader fra soknad_om_utenlandsopphold_grunnlag")
    }
}
