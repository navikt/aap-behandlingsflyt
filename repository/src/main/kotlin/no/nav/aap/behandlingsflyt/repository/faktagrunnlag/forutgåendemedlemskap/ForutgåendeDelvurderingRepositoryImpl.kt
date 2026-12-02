package no.nav.aap.behandlingsflyt.repository.faktagrunnlag.forutgåendemedlemskap

import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingRepository
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.lookup.repository.Factory

class ForutgåendeDelvurderingRepositoryImpl(private val connection: DBConnection) : ForutgåendeDelvurderingRepository {
    companion object : Factory<ForutgåendeDelvurderingRepositoryImpl> {
        override fun konstruer(connection: DBConnection) = ForutgåendeDelvurderingRepositoryImpl(connection)
    }

    override fun hentAlle(behandlingId: BehandlingId): List<ForutgåendeDelvurderingerGrunnlag> {
        val vurderingerId = connection.queryFirstOrNull(
            """
            SELECT vurderinger_id FROM FORUTGAAENDE_DELVURDERING_GRUNNLAG
            WHERE behandling_id = ? AND aktiv
            """.trimIndent()
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
            setRowMapper { it.getLong("vurderinger_id") }
        }
        return vurderingerId?.let(::mapVurderinger).orEmpty()
    }

    private fun mapVurderinger(vurderingerId: Long): List<ForutgåendeDelvurderingerGrunnlag> =
        connection.queryList(
            """
            SELECT versjon, vurdering, relevant_dato, vurdert_i_behandling FROM FORUTGAAENDE_DELVURDERING
            WHERE vurderinger_id = ?
            ORDER BY relevant_dato
            """.trimIndent()
        ) {
            setParams { setLong(1, vurderingerId) }
            setRowMapper { row ->
                val vurdering =
                    ForutgåendeDelvurderingJson.deserialiser(row.getInt("versjon"), row.getString("vurdering"))
                ForutgåendeDelvurderingerGrunnlag(
                    kanBehandlesAutomatisk = vurdering.kanBehandlesAutomatisk,
                    tilhørighetVurdering = vurdering.tilhørighetVurdering,
                    relevantDato = row.getLocalDate("relevant_dato"),
                    vurdertIBehandling = BehandlingId(row.getLong("vurdert_i_behandling")),
                )
            }
        }

    override fun lagre(behandlingId: BehandlingId, resultat: List<ForutgåendeDelvurderingerGrunnlag>) {
        require(resultat.isNotEmpty()) { "Må lagre minst én delvurdering" }
        require(resultat.map { it.relevantDato }.distinct().size == resultat.size) {
            "Kun én delvurdering per relevant dato"
        }

        val eksisterende = hentAlle(behandlingId)
        if (eksisterende == resultat) return

        if (eksisterende.isNotEmpty()) {
            deaktiverGrunnlag(behandlingId)
        }

        val vurderingerId = connection.executeReturnKey("INSERT INTO FORUTGAAENDE_DELVURDERINGER DEFAULT VALUES")

        connection.execute(
            "INSERT INTO FORUTGAAENDE_DELVURDERING_GRUNNLAG (behandling_id, vurderinger_id) VALUES (?, ?)"
        ) {
            setParams {
                setLong(1, behandlingId.toLong())
                setLong(2, vurderingerId)
            }
            setResultValidator { require(it == 1) }
        }

        connection.executeBatch(
            """
            INSERT INTO FORUTGAAENDE_DELVURDERING
                (vurderinger_id, vurdert_i_behandling, versjon, vurdering, relevant_dato)
            VALUES (?, ?, ?, ?::jsonb, ?)
            """.trimIndent(),
            resultat
        ) {
            setParams { delvurdering ->
                setLong(1, vurderingerId)
                setLong(2, delvurdering.vurdertIBehandling.toLong())
                setInt(3, ForutgåendeDelvurderingJson.versjon)
                setString(4, ForutgåendeDelvurderingJson.serialiser(delvurdering.vurdering()))
                setLocalDate(5, delvurdering.relevantDato)
            }
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        require(fraBehandling != tilBehandling)
        connection.execute(
            """
            INSERT INTO FORUTGAAENDE_DELVURDERING_GRUNNLAG (behandling_id, vurderinger_id)
            SELECT ?, vurderinger_id FROM FORUTGAAENDE_DELVURDERING_GRUNNLAG
            WHERE behandling_id = ? AND aktiv
            """.trimIndent()
        ) {
            setParams {
                setLong(1, tilBehandling.toLong())
                setLong(2, fraBehandling.toLong())
            }
        }
    }

    /** Sletting skjer kun for førstegangsbehandling, så settene er ikke delt med andre behandlinger. */
    override fun slett(behandlingId: BehandlingId) {
        val vurderingerIds = connection.queryList(
            "SELECT vurderinger_id FROM FORUTGAAENDE_DELVURDERING_GRUNNLAG WHERE behandling_id = ?"
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
            setRowMapper { it.getLong("vurderinger_id") }
        }
        connection.execute("DELETE FROM FORUTGAAENDE_DELVURDERING_GRUNNLAG WHERE behandling_id = ?") {
            setParams { setLong(1, behandlingId.toLong()) }
        }
        connection.execute("DELETE FROM FORUTGAAENDE_DELVURDERING WHERE vurderinger_id = ANY(?::bigint[])") {
            setParams { setLongArray(1, vurderingerIds) }
        }
        connection.execute("DELETE FROM FORUTGAAENDE_DELVURDERINGER WHERE id = ANY(?::bigint[])") {
            setParams { setLongArray(1, vurderingerIds) }
        }
    }

    private fun deaktiverGrunnlag(behandlingId: BehandlingId) {
        connection.execute(
            "UPDATE FORUTGAAENDE_DELVURDERING_GRUNNLAG SET aktiv = FALSE WHERE behandling_id = ? AND aktiv"
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
        }
    }
}
