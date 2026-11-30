package no.nav.aap.behandlingsflyt.repository.behandling.simulering

import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.opprettSak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.utbetal.simuleringv2.InfoDto
import no.nav.aap.utbetal.simuleringv2.PosteringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringStatus
import no.nav.aap.utbetal.simuleringv2.SimuleringsperiodeDto
import no.nav.aap.utbetal.simuleringv2.SimuleringsresponseDto
import no.nav.aap.utbetal.simuleringv2.SimulertUtbetalingDto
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


            assertThat(førsteResultat.status).isNull()
            assertThat(førsteResultat.feilmelding).isNull()
            assertThat(førsteResultat.perioder).hasSize(1)
            assertThat(førsteResultat.perioder.first().utbetalinger).hasSize(1)
            assertThat(førsteResultat.perioder.first().utbetalinger.first().nyttBeløp).isEqualTo(1000)
            assertThat(førsteResultat.perioder.first().utbetalinger.first().posteringer).hasSize(1)

            repository.lagre(behandlingId, endretRespons)
            val endretResultat = requireNotNull(repository.hentHvisEksisterer(behandlingId))

            assertThat(endretResultat.status).isNull()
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

            assertThat(infoResultat.status).isEqualTo(SimuleringStatus.OK_UTEN_ENDRING.name)
            assertThat(infoResultat.feilmelding).isEqualTo("Bla bla")
            assertThat(infoResultat.perioder).isEmpty()
        }
    }

    private fun opprettBehandling(): BehandlingId =
        dataSource.transaction { connection ->
            val sak = opprettSak(connection, 1 januar 2020)
            finnEllerOpprettBehandling(connection, sak).id
        }

    private fun simulering(beløp: Int = 1000): SimuleringsresponseDto {
        val fom = LocalDate.of(2026, 1, 1)
        val tom = LocalDate.of(2026, 1, 31)
        return SimuleringDto(
            perioder = listOf(
                SimuleringsperiodeDto(
                    fom = fom,
                    tom = tom,
                    utbetalinger = listOf(
                        SimulertUtbetalingDto(
                            fagsystem = "AAP",
                            sakId = "test-sak",
                            utbetalesTil = "test-mottaker",
                            stønadstype = "AAP",
                            tidligereUtbetalt = 0,
                            nyttBeløp = beløp,
                            posteringer = listOf(PosteringDto(fom, tom, beløp, "utbetaling", "kode"))
                        )
                    )
                )
            )
        )
    }

    private fun info(): InfoDto {
        return InfoDto(
            status = SimuleringStatus.OK_UTEN_ENDRING,
            fagsystem = "AAP",
            message = "Bla bla"
        )
    }

}
