package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarOppholdskravLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarVedtakslengdeLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.ForeslåVedtakLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.ForeslåVedtakVedtakslengdeLøsning
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.AvklarOppholdkravLøsningForPeriodeDto
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager.Companion.plussEtÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.vedtakslengde.VedtakslengdeService
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Fødselsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurderingDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendringstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.prosessering.OpprettJobbUtvidVedtakslengdeJobbUtfører
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.FakePersoner
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.fixedClock
import no.nav.aap.behandlingsflyt.test.modell.TestPerson
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.motor.FlytJobbRepositoryImpl
import no.nav.aap.motor.JobbInput
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDateTime

object BeholdSluttdatoUnleash : FakeUnleashBaseWithDefaultDisabled(
    listOf(BehandlingsflytFeature.IngenValidering, BehandlingsflytFeature.VedtakslengdeBeslutninger)
)

class BeholdSluttdatoFlytTest : AbstraktFlytOrkestratorTest(BeholdSluttdatoUnleash::class) {

    private val clock = fixedClock(1 desember 2025)

    @Test
    fun `jobb oppretter ikke ny behandling etter at saksbehandler har beholdt sluttdatoen`() {
        val sak = innvilgetSakMedToKorteBistandsperioderEtterSluttdato()
        val sluttdato = sak.rettighetsperiode.fom.plussEtÅrMedHverdager(ÅrMedHverdager.FØRSTE_ÅR)

        kjørUtvidVedtakslengdeJobb()
        val manuellBehandling = sisteYtelsesbehandling(sak)
        assertThat(manuellBehandling.vurderingsbehov().map { it.type })
            .containsExactly(no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.VEDTAKSLENGDE_MANUELT)

        // Saksbehandler kan ikke bekrefte steget uten å ta stilling til vedtakslengden
        assertThrows<UgyldigForespørselException> {
            manuellBehandling.løsAvklaringsBehov(AvklarVedtakslengdeLøsning(løsningerForPerioder = emptyList()))
        }

        manuellBehandling
            .løsAvklaringsBehov(
                AvklarVedtakslengdeLøsning(
                    løsningerForPerioder = listOf(
                        VedtakslengdeVurderingDto(
                            fom = sluttdato,
                            tom = sluttdato,
                            årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
                            sluttdato = sluttdato,
                            begrunnelse = "Beholder sluttdatoen"
                        )
                    )
                )
            )
            .løsAvklaringsBehov(ForeslåVedtakVedtakslengdeLøsning())
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .fattVedtak()
            .løsVedtaksbrev(TypeBrev.VEDTAK_ENDRING)
            .medKontekst {
                val vedtakslengdeRepository: VedtakslengdeRepository = repositoryProvider.provide()
                val sisteEndring = vedtakslengdeRepository.hentHvisEksisterer(this.behandling.id)!!.historikk().last()

                assertThat(sisteEndring.type).isEqualTo(Vedtakslengdeendringstype.BEHOLDT)
                assertThat(sisteEndring.vurdering.sluttdato).isEqualTo(sluttdato)
            }
        assertThat(sisteYtelsesbehandling(sak).status().erÅpen()).isFalse()

        kjørUtvidVedtakslengdeJobb()

        assertThat(sisteYtelsesbehandling(sak).id).isEqualTo(manuellBehandling.id)
    }

    private fun sisteYtelsesbehandling(sak: Sak) = dataSource.transaction { connection ->
        BehandlingService(postgresRepositoryRegistry.provider(connection), gatewayProvider)
            .finnSisteGjeldendeEllerÅpneYtelsesbehandling(sak.id)!!
    }

    /** Sak med flere hull etter ett år, slik at utvidelse av vedtakslengden krever manuell behandling. */
    private fun innvilgetSakMedToKorteBistandsperioderEtterSluttdato(): Sak {
        val søknadstidspunkt = LocalDateTime.now(clock).minusYears(1)
        val (sak, førstegangsbehandling) = sendInnFørsteSøknad(
            person = FakePersoner.leggTil(
                TestPerson(fødselsdato = Fødselsdato(1 desember 1995), sykepenger = emptyList())
            ),
            mottattTidspunkt = søknadstidspunkt
        )
        val startDato = sak.rettighetsperiode.fom
        val datoOppholdskravIkkeOppfyltFra = sak.rettighetsperiode.fom.plusYears(1).plusMonths(2)
        val nesteDatoOppholdskravIkkeOppfyltFra = datoOppholdskravIkkeOppfyltFra.plusMonths(4)

        førstegangsbehandling
            .løsSykdom(startDato)
            .løsBistand(startDato)
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsBeregningstidspunkt(startDato)
            .løsAvklaringsBehov(
                AvklarOppholdskravLøsning(
                    løsningerForPerioder = listOf(
                        AvklarOppholdkravLøsningForPeriodeDto(
                            oppfylt = true,
                            land = null,
                            fom = startDato,
                            tom = datoOppholdskravIkkeOppfyltFra.minusDays(1),
                            begrunnelse = "Oppholder seg i Norge"
                        ),
                        AvklarOppholdkravLøsningForPeriodeDto(
                            oppfylt = false,
                            land = "Sverige",
                            fom = datoOppholdskravIkkeOppfyltFra,
                            tom = datoOppholdskravIkkeOppfyltFra.plusMonths(1).minusDays(1),
                            begrunnelse = "Fiske"
                        ),
                        AvklarOppholdkravLøsningForPeriodeDto(
                            oppfylt = true,
                            land = null,
                            fom = datoOppholdskravIkkeOppfyltFra.plusMonths(1),
                            tom = nesteDatoOppholdskravIkkeOppfyltFra.minusDays(1),
                            begrunnelse = "Oppholder seg i Norge"
                        ),
                        AvklarOppholdkravLøsningForPeriodeDto(
                            oppfylt = false,
                            land = "Sverige",
                            fom = nesteDatoOppholdskravIkkeOppfyltFra,
                            begrunnelse = "Fiske"
                        )
                    )
                )
            )
            .løsAndreStatligeYtelser()
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .fattVedtak()
            .løsVedtaksbrev(TypeBrev.VEDTAK_INNVILGELSE)

        return sak
    }

    private fun kjørUtvidVedtakslengdeJobb() {
        dataSource.transaction { connection ->
            val repositoryProvider = postgresRepositoryRegistry.provider(connection)

            val opprettJobbUtvidVedtakslengdeJobbUtfører = OpprettJobbUtvidVedtakslengdeJobbUtfører(
                behandlingService = BehandlingService(repositoryProvider, gatewayProvider),
                vedtakslengdeService = VedtakslengdeService(repositoryProvider, gatewayProvider),
                flytJobbRepository = FlytJobbRepositoryImpl(connection),
                clock = clock,
            )

            opprettJobbUtvidVedtakslengdeJobbUtfører.utfør(JobbInput(OpprettJobbUtvidVedtakslengdeJobbUtfører))
        }

        motor.kjørJobber()
    }
}
