package no.nav.aap.behandlingsflyt.repository.behandling.simulering

import no.nav.aap.behandlingsflyt.behandling.simulering.Simulering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringRepository
import no.nav.aap.behandlingsflyt.behandling.simulering.Simuleringsperiode
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertPostering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertUtbetaling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.json.DefaultJsonMapper
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.Factory
import no.nav.aap.utbetal.simuleringv2.InfoDto
import no.nav.aap.utbetal.simuleringv2.PosteringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringsperiodeDto
import no.nav.aap.utbetal.simuleringv2.SimuleringsresponseDto
import no.nav.aap.utbetal.simuleringv2.SimulertUtbetalingDto
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class SimuleringRepositoryImpl(private val connection: DBConnection) : SimuleringRepository {

    val log: Logger = LoggerFactory.getLogger(javaClass)

    companion object : Factory<SimuleringRepositoryImpl> {
        override fun konstruer(connection: DBConnection) = SimuleringRepositoryImpl(connection)
    }

    override fun lagre(behandlingId: BehandlingId, simulering: Simulering) {
        val tidligereSimulering = hentHvisEksisterer(behandlingId)
        if (simulering == tidligereSimulering) {
            log.info("Simulering var lik forrige simulering for behandlingId $behandlingId. Lagrer derfra ikke ny simulering.")
            return
        }

        deaktiver(behandlingId)


        connection.execute(
            """
            INSERT INTO SIMULERINGSRESULTAT (BEHANDLING_ID, SIMULERINGSRESPONS)
            VALUES (?, ?::JSONB)
            """.trimIndent()
        ) {
            setParams {
                setLong(1, behandlingId.id)
                setString(2, DefaultJsonMapper.toJson(simulering))
            }
        }
    }

    override fun hentHvisEksisterer(behandlingId: BehandlingId): Simulering? {
        val sql = """
            SELECT SIMULERINGSRESPONS
            FROM SIMULERINGSRESULTAT
            WHERE BEHANDLING_ID = ? AND AKTIV = TRUE
            
        """.trimIndent()

        return connection.queryFirstOrNull(sql) {
            setParams {
                setLong(1, behandlingId.id)
            }
            setRowMapper { row ->
                DefaultJsonMapper.fromJson(row.getString("SIMULERINGSRESPONS"))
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
