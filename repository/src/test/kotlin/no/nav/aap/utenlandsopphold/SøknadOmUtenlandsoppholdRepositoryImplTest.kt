package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.sak
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.repository.behandling.BehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Tag("db")
class SøknadOmUtenlandsoppholdRepositoryImplTest {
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
    fun `henter null når ingenting er lagret`() {
        dataSource.transaction { connection ->
            val behandling = finnEllerOpprettBehandling(connection, sak(connection))
            assertThat(SøknadOmUtenlandsoppholdRepositoryImpl(connection).hentHvisEksisterer(behandling.id)).isNull()
        }
    }

    @Test
    fun `lagrer og henter opphold og begrunnelser med hvem som har vurdert, når, og i hvilken behandling`() {
        dataSource.transaction { connection ->
            val behandling = finnEllerOpprettBehandling(connection, sak(connection))
            val repository = SøknadOmUtenlandsoppholdRepositoryImpl(connection)
            val grunnlag = grunnlag(behandling.id)

            repository.lagre(behandling.id, grunnlag)

            assertThat(repository.hentHvisEksisterer(behandling.id)).isEqualTo(grunnlag)
        }
    }

    @Test
    fun `ny lagring deaktiverer forrige grunnlag, og lagring av likt grunnlag lager ingen ny rad`() {
        dataSource.transaction { connection ->
            val behandling = finnEllerOpprettBehandling(connection, sak(connection))
            val repository = SøknadOmUtenlandsoppholdRepositoryImpl(connection)
            val første = grunnlag(behandling.id)
            val andre = første.copy(underkjente = emptyList())

            repository.lagre(behandling.id, første)
            repository.lagre(behandling.id, andre)
            repository.lagre(behandling.id, andre)

            assertThat(repository.hentHvisEksisterer(behandling.id)).isEqualTo(andre)
            assertThat(antallGrunnlag(connection, behandling.id)).isEqualTo(2 to 1)
        }
    }

    @Test
    fun `lagring av samme vurdering i annen rekkefølge og med nytt tidspunkt lager ingen ny rad`() {
        dataSource.transaction { connection ->
            val behandling = finnEllerOpprettBehandling(connection, sak(connection))
            val repository = SøknadOmUtenlandsoppholdRepositoryImpl(connection)
            val grunnlag = grunnlag(behandling.id, LocalDateTime.of(2026, 11, 30, 12, 0, 0, 123_456_789))
            val sammeVurdering = grunnlag(behandling.id, LocalDateTime.of(2026, 11, 30, 13, 0))
                .let { it.copy(godkjente = it.godkjente.reversed()) }

            repository.lagre(behandling.id, grunnlag)
            repository.lagre(behandling.id, grunnlag)
            repository.lagre(behandling.id, sammeVurdering)

            assertThat(antallGrunnlag(connection, behandling.id)).isEqualTo(1 to 1)
        }
    }

    @Test
    fun `lagre null deaktiverer grunnlaget`() {
        dataSource.transaction { connection ->
            val behandling = finnEllerOpprettBehandling(connection, sak(connection))
            val repository = SøknadOmUtenlandsoppholdRepositoryImpl(connection)
            repository.lagre(behandling.id, grunnlag(behandling.id))

            repository.lagre(behandling.id, null)

            assertThat(repository.hentHvisEksisterer(behandling.id)).isNull()
            assertThat(antallGrunnlag(connection, behandling.id)).isEqualTo(1 to 0)
        }
    }

    @Test
    fun `kopier deler vurderingene, og slett fjerner bare det som ikke brukes av andre behandlinger`() {
        dataSource.transaction { connection ->
            val sak = sak(connection)
            val behandling1 = finnEllerOpprettBehandling(connection, sak)
            val repository = SøknadOmUtenlandsoppholdRepositoryImpl(connection)
            val grunnlag = grunnlag(behandling1.id)
            repository.lagre(behandling1.id, grunnlag)
            BehandlingRepositoryImpl(connection).oppdaterBehandlingStatus(behandling1.id, Status.AVSLUTTET)

            val behandling2 = finnEllerOpprettBehandling(connection, sak)

            assertThat(repository.hentHvisEksisterer(behandling2.id)).isEqualTo(grunnlag)

            repository.slett(behandling2.id)
            assertThat(repository.hentHvisEksisterer(behandling2.id)).isNull()
            assertThat(repository.hentHvisEksisterer(behandling1.id)).isEqualTo(grunnlag)

            repository.slett(behandling1.id)
            repository.slett(behandling1.id)
            assertThat(repository.hentHvisEksisterer(behandling1.id)).isNull()
        }
    }

    @Test
    fun `kopier fra behandling uten grunnlag gjør ingenting`() {
        dataSource.transaction { connection ->
            SøknadOmUtenlandsoppholdRepositoryImpl(connection)
                .kopier(BehandlingId(Long.MAX_VALUE - 1), BehandlingId(Long.MAX_VALUE))
        }
    }

    private fun antallGrunnlag(connection: DBConnection, behandlingId: BehandlingId): Pair<Int, Int> =
        connection.queryFirst(
            """
            SELECT COUNT(*) AS ALLE, COUNT(*) FILTER (WHERE AKTIV) AS AKTIVE
            FROM SOKNAD_OM_UTENLANDSOPPHOLD_GRUNNLAG WHERE BEHANDLING_ID = ?
            """.trimIndent()
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
            setRowMapper { it.getInt("ALLE") to it.getInt("AKTIVE") }
        }

    private fun grunnlag(
        behandlingId: BehandlingId,
        tidspunkt: LocalDateTime = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS),
    ): SøknadOmUtenlandsoppholdGrunnlag {
        fun opphold(land: String, fom: LocalDate, tom: LocalDate) =
            Opphold(land, Periode(fom, tom), Bruker("Z123456"), tidspunkt, behandlingId)
        return SøknadOmUtenlandsoppholdGrunnlag(
            godkjente = listOf(
                opphold("USA", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10)),
                opphold("THA", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 10)),
            ),
            underkjente = listOf(opphold("AUS", LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 10))),
            begrunnelser = listOf(
                SøknadOmUtenlandsoppholdBegrunnelse(
                    SøknadOmUtenlandsoppholdUtfall.DELVIS_GODKJENT,
                    "Vurdert",
                    Bruker("Z123456"),
                    tidspunkt,
                    behandlingId,
                )
            ),
        )
    }
}
