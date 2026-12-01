package no.nav.aap.behandlingsflyt.repository.faktagrunnlag

import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingRepository
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.Indikasjon
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.Kilde
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.TilhørighetVurdering
import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.opprettSak
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.forutgåendemedlemskap.ForutgåendeDelvurderingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDate

@Tag("db")
class ForutgåendeDelvurderingRepositoryImplTest {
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

    private val startDato = 1 januar 2026

    private val tilhørighet = listOf(
        TilhørighetVurdering(
            kilde = listOf(Kilde.PDL),
            indikasjon = Indikasjon.I_NORGE,
            opplysning = "Folkeregistrert i Norge",
            resultat = true,
            vurdertPeriode = "Fem år før relevant dato",
        )
    )

    @Test
    fun `er registrert i repositoryregisteret`() {
        dataSource.transaction { connection ->
            val repository = postgresRepositoryRegistry.provider(connection)
                .provide<ForutgåendeDelvurderingRepository>()
            assertThat(repository).isInstanceOf(ForutgåendeDelvurderingRepositoryImpl::class.java)
        }
    }

    @Test
    fun `lagrer og skriver ikke ny historikk ved uendret resultat`() {
        dataSource.transaction { connection ->
            val behandling = opprettBehandling(connection)
            val repository = ForutgåendeDelvurderingRepositoryImpl(connection)
            assertThat(repository.hentHvisEksisterer(behandling)).isNull()

            repository.lagre(behandling, listOf(delvurdering(behandling, true, startDato)))
            repository.lagre(behandling, listOf(delvurdering(behandling, true, startDato)))

            val grunnlag = requireNotNull(repository.hentHvisEksisterer(behandling))
            assertThat(grunnlag).isEqualTo(delvurdering(behandling, true, startDato))
            assertThat(historikk(connection, behandling)).containsExactly(true)
        }
    }

    @Test
    fun `endret vurdering deaktiverer gammelt grunnlag og beholder historikk`() {
        dataSource.transaction { connection ->
            val behandling = opprettBehandling(connection)
            val repository = ForutgåendeDelvurderingRepositoryImpl(connection)

            repository.lagre(behandling, listOf(delvurdering(behandling, true, startDato)))
            repository.lagre(behandling, listOf(delvurdering(behandling, false, startDato)))

            assertThat(repository.hentHvisEksisterer(behandling)?.kanBehandlesAutomatisk).isFalse()
            assertThat(historikk(connection, behandling)).containsExactly(false, true)
        }
    }

    @Test
    fun `lagrer flere delvurderinger og henter nyeste som gjeldende`() {
        dataSource.transaction { connection ->
            val behandling = opprettBehandling(connection)
            val annen = opprettBehandling(connection)
            val repository = ForutgåendeDelvurderingRepositoryImpl(connection)
            val eldre = delvurdering(behandling, true, startDato)
            val nyere = delvurdering(annen, false, startDato.plusMonths(6))

            repository.lagre(behandling, listOf(nyere, eldre))
            repository.lagre(behandling, listOf(eldre, nyere))

            assertThat(repository.hentAlle(behandling)).containsExactly(eldre, nyere)
            assertThat(repository.hentHvisEksisterer(behandling)).isEqualTo(nyere)
            assertThat(historikk(connection, behandling)).containsExactly(true)
        }
    }

    @Test
    fun `avviser tom liste og duplikate datoer`() {
        dataSource.transaction { connection ->
            val behandling = opprettBehandling(connection)
            val repository = ForutgåendeDelvurderingRepositoryImpl(connection)

            assertThatThrownBy { repository.lagre(behandling, emptyList()) }
                .isInstanceOf(IllegalArgumentException::class.java)
            assertThatThrownBy {
                repository.lagre(
                    behandling,
                    listOf(delvurdering(behandling, true, startDato), delvurdering(behandling, false, startDato))
                )
            }.isInstanceOf(IllegalArgumentException::class.java)
            assertThat(historikk(connection, behandling)).isEmpty()
        }
    }

    @Test
    fun `kopiering deler vurderingssett og endring etter kopiering rører ikke kilden`() {
        dataSource.transaction { connection ->
            val fra = opprettBehandling(connection)
            val til = opprettBehandling(connection)
            val repository = ForutgåendeDelvurderingRepositoryImpl(connection)
            repository.lagre(fra, listOf(delvurdering(fra, true, startDato)))
            val opprinneligSett = vurderingerId(connection, fra)

            repository.kopier(fra, til)
            repository.lagre(til, listOf(delvurdering(fra, true, startDato)))
            assertThat(vurderingerId(connection, til)).isEqualTo(opprinneligSett)
            assertThat(historikk(connection, til)).containsExactly(true)

            repository.lagre(til, listOf(delvurdering(til, false, startDato)))
            assertThat(repository.hentHvisEksisterer(fra)?.kanBehandlesAutomatisk).isTrue()
            assertThat(repository.hentHvisEksisterer(til)?.kanBehandlesAutomatisk).isFalse()
            assertThat(vurderingerId(connection, til)).isNotEqualTo(opprinneligSett)
            assertThat(innhold(connection, opprinneligSett)).containsExactly(fra)
        }
    }

    @Test
    fun `kopiering uten kildegrunnlag oppretter ikke grunnlag`() {
        dataSource.transaction { connection ->
            val repository = ForutgåendeDelvurderingRepositoryImpl(connection)
            val fra = opprettBehandling(connection)
            val til = opprettBehandling(connection)
            repository.kopier(fra, til)
            assertThat(repository.hentHvisEksisterer(til)).isNull()
            assertThat(historikk(connection, til)).isEmpty()
        }
    }

    @Test
    fun `sletting fjerner aktive og inaktive grunnlag og er idempotent`() {
        dataSource.transaction { connection ->
            val behandling = opprettBehandling(connection)
            val annen = opprettBehandling(connection)
            val repository = ForutgåendeDelvurderingRepositoryImpl(connection)
            repository.slett(behandling)

            repository.lagre(behandling, listOf(delvurdering(behandling, true, startDato)))
            repository.lagre(behandling, listOf(delvurdering(behandling, false, startDato)))
            repository.lagre(annen, listOf(delvurdering(annen, true, startDato)))
            val settSomSlettes = alleSettFor(connection, behandling)
            assertThat(settSomSlettes).hasSize(2)

            repository.slett(behandling)
            repository.slett(behandling)

            assertThat(repository.hentHvisEksisterer(behandling)).isNull()
            assertThat(historikk(connection, behandling)).isEmpty()
            settSomSlettes.forEach { assertThat(innhold(connection, it)).isEmpty() }
            assertThat(repository.hentHvisEksisterer(annen)?.kanBehandlesAutomatisk).isTrue()
        }
    }

    private fun delvurdering(behandlingId: BehandlingId, kanBehandlesAutomatisk: Boolean, relevantDato: LocalDate) =
        ForutgåendeDelvurderingerGrunnlag(
            kanBehandlesAutomatisk = kanBehandlesAutomatisk,
            tilhørighetVurdering = tilhørighet,
            relevantDato = relevantDato,
            vurdertIBehandling = behandlingId,
        )

    private fun opprettBehandling(connection: DBConnection): BehandlingId =
        finnEllerOpprettBehandling(connection, opprettSak(connection, startDato)).id

    private fun vurderingerId(connection: DBConnection, behandlingId: BehandlingId): Long =
        connection.queryFirst(
            "SELECT vurderinger_id FROM FORUTGAAENDE_DELVURDERING_GRUNNLAG WHERE behandling_id = ? AND aktiv"
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
            setRowMapper { it.getLong("vurderinger_id") }
        }

    private fun alleSettFor(connection: DBConnection, behandlingId: BehandlingId): List<Long> =
        connection.queryList(
            "SELECT vurderinger_id FROM FORUTGAAENDE_DELVURDERING_GRUNNLAG WHERE behandling_id = ? ORDER BY id"
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
            setRowMapper { it.getLong("vurderinger_id") }
        }

    private fun innhold(connection: DBConnection, vurderingerId: Long): List<BehandlingId> =
        connection.queryList(
            "SELECT vurdert_i_behandling FROM FORUTGAAENDE_DELVURDERING WHERE vurderinger_id = ?"
        ) {
            setParams { setLong(1, vurderingerId) }
            setRowMapper { BehandlingId(it.getLong("vurdert_i_behandling")) }
        }

    private fun historikk(connection: DBConnection, behandlingId: BehandlingId): List<Boolean> =
        connection.queryList(
            "SELECT aktiv FROM FORUTGAAENDE_DELVURDERING_GRUNNLAG WHERE behandling_id = ? ORDER BY id"
        ) {
            setParams { setLong(1, behandlingId.toLong()) }
            setRowMapper { it.getBoolean("aktiv") }
        }
}
