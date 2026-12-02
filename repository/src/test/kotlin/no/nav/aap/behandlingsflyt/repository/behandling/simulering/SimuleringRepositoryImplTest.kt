package no.nav.aap.behandlingsflyt.repository.behandling.simulering

import no.nav.aap.behandlingsflyt.behandling.simulering.Simulering
import no.nav.aap.behandlingsflyt.behandling.simulering.Simuleringsperiode
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertPostering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertUtbetaling
import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.opprettSak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.utbetal.simuleringv2.SimuleringStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDate

@Tag("db")
class SimuleringRepositoryImplTest {
    companion object {
        private lateinit var dataSource: TestDataSource

        @BeforeAll
        @JvmStatic
        fun setup() {
            dataSource = TestDataSource()
        }

        @AfterAll
        @JvmStatic
        fun tearDown() = dataSource.close()
    }

    @Test
    fun `lagre endre og hente simulering`() {
        val behandlingId = opprettBehandling()
        val førsteRespons = simulering()
        val endretRespons = simulering(beløp = 1250)

        dataSource.transaction { connection ->
            val repository = SimuleringRepositoryImpl(connection)

            repository.lagre(behandlingId, førsteRespons)
            val førsteResultat = requireNotNull(repository.hentHvisEksisterer(behandlingId))


            assertThat(førsteResultat.feilStatus).isNull()
            assertThat(førsteResultat.feilmelding).isNull()
            assertThat(førsteResultat.perioder).hasSize(1)
            assertThat(førsteResultat.perioder.first().utbetalinger).hasSize(1)
            assertThat(førsteResultat.perioder.first().utbetalinger.first().nyttBeløp).isEqualTo(1000)
            assertThat(førsteResultat.perioder.first().utbetalinger.first().posteringer).hasSize(1)

            repository.lagre(behandlingId, endretRespons)
            val endretResultat = requireNotNull(repository.hentHvisEksisterer(behandlingId))

            assertThat(endretResultat.feilStatus).isNull()
            assertThat(endretResultat.feilmelding).isNull()
            assertThat(endretResultat.perioder).hasSize(1)
            assertThat(endretResultat.perioder.first().utbetalinger).hasSize(1)
            assertThat(endretResultat.perioder.first().utbetalinger.first().nyttBeløp).isEqualTo(1250)
            assertThat(endretResultat.perioder.first().utbetalinger.first().posteringer).hasSize(1)

        }
    }

    @Test
    fun `lagre endre og hente info-melding`() {
        val behandlingId = opprettBehandling()
        val infoRespons = info()

        dataSource.transaction { connection ->
            val repository = SimuleringRepositoryImpl(connection)

            repository.lagre(behandlingId, infoRespons)
            val infoResultat = requireNotNull(repository.hentHvisEksisterer(behandlingId))

            assertThat(infoResultat.feilStatus).isEqualTo(SimuleringStatus.OK_UTEN_ENDRING)
            assertThat(infoResultat.feilmelding).isEqualTo("Bla bla")
            assertThat(infoResultat.perioder).isEmpty()
        }
    }

    private fun opprettBehandling(): BehandlingId =
        dataSource.transaction { connection ->
            val sak = opprettSak(connection, 1 januar 2020)
            finnEllerOpprettBehandling(connection, sak).id
        }

    private fun simulering(beløp: Int = 1000): Simulering {
        val fom = LocalDate.of(2026, 1, 1)
        val tom = LocalDate.of(2026, 1, 31)
        return Simulering(
            perioder = listOf(
                Simuleringsperiode(
                    periode = Periode(fom, tom),
                    utbetalinger = listOf(
                        SimulertUtbetaling(
                            fagsystem = "AAP",
                            saksnummer = "test-sak",
                            utbetalesTil = "test-mottaker",
                            stønadstype = "AAP",
                            tidligereUtbetalt = 0,
                            nyttBeløp = beløp,
                            posteringer = listOf(SimulertPostering(Periode(fom, tom), beløp, "utbetaling", "kode"))
                        )
                    )
                )
            )
        )
    }

    private fun info(): Simulering {
        return Simulering(
            feilStatus = SimuleringStatus.OK_UTEN_ENDRING,
            feilmelding = "Bla bla",
            perioder = emptyList(),
        )
    }

}
