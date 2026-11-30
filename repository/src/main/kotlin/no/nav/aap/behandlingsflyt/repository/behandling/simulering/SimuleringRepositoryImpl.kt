package no.nav.aap.behandlingsflyt.repository.behandling.simulering

import no.nav.aap.behandlingsflyt.behandling.simulering.Simulering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringRepository
import no.nav.aap.behandlingsflyt.behandling.simulering.Simuleringsperiode
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertPostering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertUtbetaling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.Factory
import no.nav.aap.utbetal.simuleringv2.InfoDto
import no.nav.aap.utbetal.simuleringv2.PosteringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringsperiodeDto
import no.nav.aap.utbetal.simuleringv2.SimuleringsresponseDto
import no.nav.aap.utbetal.simuleringv2.SimulertUtbetalingDto

class SimuleringRepositoryImpl(private val connection: DBConnection) : SimuleringRepository {

    companion object : Factory<SimuleringRepositoryImpl> {
        override fun konstruer(connection: DBConnection) = SimuleringRepositoryImpl(connection)
    }

    override fun lagre(behandlingId: BehandlingId, respons: SimuleringsresponseDto) {
        deaktiver(behandlingId)

        val simuleringId = lagreSimulering(respons)

        connection.execute(
            """
            INSERT INTO SIMULERINGSRESULTAT (BEHANDLING_ID, SIMULERING_ID)
            VALUES (?, ?)
            """.trimIndent()
        ) {
            setParams {
                setLong(1, behandlingId.id)
                setLong(2, simuleringId)
            }
        }
    }

    private fun lagreSimulering(simuleringsresponseDto: SimuleringsresponseDto): Long {
        val (simuleringStatus, feilmelding) = when (simuleringsresponseDto) {
            is InfoDto -> Pair(simuleringsresponseDto.status, simuleringsresponseDto.message)
            is SimuleringDto -> Pair(null, null)
        }

        val sql = "INSERT INTO SIMULERING (SIMULERING_STATUS, FEILMELDING) VALUES (?, ?)"

        val simuleringId =  connection.executeReturnKey(sql) {
            setParams {
                setEnumName(1, simuleringStatus)
                setString(2, feilmelding)
            }
        }
        if (simuleringsresponseDto is SimuleringDto) {
            lagreSimuleringsperioder(simuleringId, simuleringsresponseDto.perioder)
        }

        return simuleringId
    }

    private fun lagreSimuleringsperioder(simuleringId: Long, simuleringsperioder: List<SimuleringsperiodeDto>) {
        val sql = "INSERT INTO SIMULERINGSPERIODE (SIMULERING_ID, PERIODE) VALUES(?, ?::daterange)"

        simuleringsperioder.forEach { simuleringsperiode ->
            val simuleringsperiodeId = connection.executeReturnKey(sql) {
                setParams {
                    setLong(1, simuleringId)
                    setPeriode(2, Periode(simuleringsperiode.fom, simuleringsperiode.tom))
                }

            }

            lagreSimulerteUtbetalinger(simuleringsperiodeId, simuleringsperiode.utbetalinger)
        }
    }

    private fun lagreSimulerteUtbetalinger(simuleringsperioderId: Long, simulerteUtbetalinger: List<SimulertUtbetalingDto>) {
        val sql = """
            INSERT INTO SIMULERT_UTBETALING (SIMULERINGSPERIODE_ID, FAGSYSTEM, SAKSNUMMER, UTBETALES_TIL, STONADSTYPE, TIDLIGERE_UTBETALT, NYTT_BELOP)
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        simulerteUtbetalinger.forEach { simulertUtbetaling ->
            val simulertUtbetalingId = connection.executeReturnKey(sql) {
                setParams {
                    setLong(1, simuleringsperioderId)
                    setString(2, simulertUtbetaling.fagsystem)
                    setString(3, simulertUtbetaling.sakId)
                    setString(4, simulertUtbetaling.utbetalesTil)
                    setString(5, simulertUtbetaling.stønadstype)
                    setInt(6, simulertUtbetaling.tidligereUtbetalt)
                    setInt(7, simulertUtbetaling.nyttBeløp)
                }
            }
            lagrePosteringer(simulertUtbetalingId, simulertUtbetaling.posteringer)
        }

    }

    private fun lagrePosteringer(simulertUtbetalingId: Long, posteringer: List<PosteringDto>) {
        val sql = """
            INSERT INTO SIMULERT_POSTERING (SIMULERT_UTBETALING_ID, PERIODE, BELOP, TYPE, KLASSEKODE)
            VALUES (?, ?::daterange, ?, ?, ?)
        """.trimIndent()

        connection.executeBatch(sql , posteringer) {
            setParams {
                setLong(1,simulertUtbetalingId)
                setPeriode(2, Periode(it.fom, it.tom))
                setInt(3, it.beløp)
                setString(4, it.type)
                setString(5, it.klassekode)
            }
        }
    }

    override fun hentHvisEksisterer(behandlingId: BehandlingId): Simulering? {
        val sql = """
            SELECT SIMULERING_ID
            FROM SIMULERINGSRESULTAT
            WHERE BEHANDLING_ID = ? AND AKTIV = TRUE
            
        """.trimIndent()

        val simuleringId = connection.queryFirstOrNull(sql) {
            setParams {
                setLong(1, behandlingId.id)
            }
            setRowMapper { row ->
                row.getLong("SIMULERING_ID")
            }
        }

        if (simuleringId == null) {
            return null
        }
        return hentSimulering(simuleringId)
    }

    private fun hentSimulering(simuleringId: Long): Simulering {
        val sql = "SELECT SIMULERING_STATUS, FEILMELDING, OPPRETTET_TID FROM SIMULERING WHERE ID = ?"

        return connection.queryFirst(sql) {
            setParams {
                setLong(1, simuleringId)
            }
            setRowMapper { row ->
                Simulering(
                    status = row.getStringOrNull("SIMULERING_STATUS"),
                    feilmelding = row.getStringOrNull("FEILMELDING"),
                    perioder = hentSimuleringsperioder(simuleringId),
                    opprettetTid = row.getLocalDateTime("OPPRETTET_TID"),
                )
            }
        }
    }

    private fun hentSimuleringsperioder(simuleringId: Long): List<Simuleringsperiode> {
        val sql = "SELECT ID, PERIODE FROM SIMULERINGSPERIODE WHERE SIMULERING_ID = ?"

        return connection.queryList(sql) {
            setParams {
                setLong(1, simuleringId)
            }
            setRowMapper { row ->
                Simuleringsperiode(
                    periode = row.getPeriode("PERIODE"),
                    utbetalinger = hentSimulerteUtbetalinger(row.getLong("ID"))
                )
            }
        }
    }

    private fun hentSimulerteUtbetalinger(simuleringsperiodeId: Long): List<SimulertUtbetaling> {
        val sql = """
            SELECT
                ID,
                FAGSYSTEM,
                SAKSNUMMER,
                UTBETALES_TIL,
                STONADSTYPE,
                TIDLIGERE_UTBETALT,
                NYTT_BELOP
            FROM SIMULERT_UTBETALING
            WHERE SIMULERINGSPERIODE_ID = ?
        """.trimIndent()

        return connection.queryList(sql) {
            setParams {
                setLong(1, simuleringsperiodeId)
            }
            setRowMapper { row ->
                SimulertUtbetaling(
                    fagsystem = row.getString("FAGSYSTEM"),
                    saksnummer = row.getString("SAKSNUMMER"),
                    utbetalesTil = row.getString("UTBETALES_TIL"),
                    stønadstype = row.getString("STONADSTYPE"),
                    tidligereUtbetalt = row.getInt("TIDLIGERE_UTBETALT"),
                    nyttBeløp = row.getInt("NYTT_BELOP"),
                    posteringer = hentSimulertePosteringer(row.getLong("ID"))
                )
            }
        }
    }

    private fun hentSimulertePosteringer(simulertUtbetalingId: Long): List<SimulertPostering> {
        val sql = "SELECT PERIODE, BELOP, TYPE, KLASSEKODE FROM SIMULERT_POSTERING WHERE SIMULERT_UTBETALING_ID = ?"

        return connection.queryList(sql) {
            setParams {
                setLong(1, simulertUtbetalingId)
            }
            setRowMapper { row ->
                SimulertPostering(
                    periode = row.getPeriode("PERIODE"),
                    beløp = row.getInt("BELOP"),
                    type = row.getString("TYPE"),
                    klassekode = row.getString("KLASSEKODE"),
                )
            }
        }
    }

    override fun deaktiver(behandlingId: BehandlingId) {
        connection.execute(
            """
            UPDATE SIMULERINGSRESULTAT
            SET AKTIV = FALSE
            WHERE BEHANDLING_ID = ? AND AKTIV = TRUE
            """.trimIndent()
        ) {
            setParams {
                setLong(1, behandlingId.id)
            }
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) = Unit

    override fun slett(behandlingId: BehandlingId) {
        connection.execute("DELETE FROM SIMULERINGSRESULTAT WHERE BEHANDLING_ID = ?") {
            setParams {
                setLong(1, behandlingId.id)
            }
        }
    }
}
