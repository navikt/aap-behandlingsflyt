package no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.underveis

import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Kvote
import no.nav.aap.behandlingsflyt.behandling.vedtak.VedtakService
import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.ArbeidsGradering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.sak
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.repository.behandling.BehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.minimalGatewayProvider
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`0_PROSENT`
import no.nav.aap.komponenter.verdityper.TimerArbeid
import no.nav.aap.meldeplikt.MeldepliktStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

@Tag("db")
class UnderveisRepositoryImplUtvidVedtakslengdeTest {

    private lateinit var dataSource: TestDataSource
    private val gatewayProvider = minimalGatewayProvider()

    @BeforeEach
    fun setUp() {
        dataSource = TestDataSource()
    }

    @AfterEach
    fun tearDown() {
        dataSource.close()
    }

    private val startdato = 1 januar 2026
    private val sluttdato = 28 desember 2026

    @Test
    fun `returnerer sak når siste underveisdag er lik datoen`() {
        val sak = sakMedVedtattUnderveis(sluttdato, medVedtak = true)

        val resultat = dataSource.transaction { connection ->
            UnderveisRepositoryImpl(connection).hentSakerMedSisteUnderveisperiodeFørDato(sluttdato)
        }

        assertThat(resultat).containsExactly(sak.id)
    }

    @Test
    fun `returnerer sak når siste underveisdag er før datoen`() {
        val sak = sakMedVedtattUnderveis(sluttdato, medVedtak = true)

        val resultat = dataSource.transaction { connection ->
            UnderveisRepositoryImpl(connection).hentSakerMedSisteUnderveisperiodeFørDato(sluttdato.plusDays(1))
        }

        assertThat(resultat).containsExactly(sak.id)
    }

    @Test
    fun `returnerer ikke sak når siste underveisdag er etter datoen`() {
        sakMedVedtattUnderveis(sluttdato, medVedtak = true)

        val resultat = dataSource.transaction { connection ->
            UnderveisRepositoryImpl(connection).hentSakerMedSisteUnderveisperiodeFørDato(sluttdato.minusDays(1))
        }

        assertThat(resultat).isEmpty()
    }

    @Test
    fun `returnerer ikke sak uten vedtak`() {
        sakMedVedtattUnderveis(sluttdato, medVedtak = false)

        val resultat = dataSource.transaction { connection ->
            UnderveisRepositoryImpl(connection).hentSakerMedSisteUnderveisperiodeFørDato(sluttdato)
        }

        assertThat(resultat).isEmpty()
    }

    private fun sakMedVedtattUnderveis(sisteUnderveisdag: LocalDate, medVedtak: Boolean): Sak {
        val sak = dataSource.transaction { sak(it, startdato) }
        dataSource.transaction { connection ->
            val behandling = finnEllerOpprettBehandling(connection, sak)
            if (medVedtak) {
                VedtakService(postgresRepositoryRegistry.provider(connection), gatewayProvider)
                    .lagreVedtak(behandling.id, LocalDateTime.now(), startdato)
                BehandlingRepositoryImpl(connection).oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
            }
            UnderveisRepositoryImpl(connection).lagre(
                behandlingId = behandling.id,
                underveisperioder = listOf(oppfyltPeriode(Periode(startdato, sisteUnderveisdag))),
                input = object : Faktagrunnlag {},
            )
        }
        return sak
    }

    private fun oppfyltPeriode(periode: Periode) = Underveisperiode(
        periode = periode,
        meldePeriode = periode,
        utfall = Utfall.OPPFYLT,
        rettighetsType = RettighetsType.BISTANDSBEHOV,
        avslagsårsak = null,
        grenseverdi = Prosent.`100_PROSENT`,
        arbeidsgradering = ArbeidsGradering(
            totaltAntallTimer = TimerArbeid(BigDecimal.ZERO),
            andelArbeid = `0_PROSENT`,
            fastsattArbeidsevne = Prosent.`100_PROSENT`,
            gradering = `0_PROSENT`,
            opplysningerMottatt = null,
        ),
        trekk = Dagsatser(0),
        brukerAvKvoter = setOf(Kvote.ORDINÆR),
        institusjonsoppholdReduksjon = `0_PROSENT`,
        meldepliktStatus = MeldepliktStatus.MELDT_SEG,
        meldepliktGradering = `0_PROSENT`,
    )
}
