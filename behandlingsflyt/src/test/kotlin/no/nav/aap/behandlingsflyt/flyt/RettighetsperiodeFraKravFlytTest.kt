package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.VurderKravLøsning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFraÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantKravLøsningDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Vurderingsbehov
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class RettighetsperiodeFraKravFlytTest : AbstraktFlytOrkestratorTest(Avslag11_27FlytTestUnleash::class) {

    @Test
    fun `vurderingsbehov for rettighetsperiode åpner ikke behov når manuell kravvurdering er på`() {
        val søknadsdato = LocalDate.now().minusMonths(3)
        val sak = happyCaseFørstegangsbehandling(søknadsdato, sendMeldekort = false)

        val revurdering = sak.opprettManuellRevurdering(Vurderingsbehov.VURDER_RETTIGHETSPERIODE)

        revurdering.medKontekst {
            assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                .doesNotContain(Definisjon.VURDER_RETTIGHETSPERIODE)
        }
        assertThat(unleashGateway().objectInstance!!.isEnabled(BehandlingsflytFeature.KravSteg)).isTrue()
    }

    @Test
    fun `overstyring av mulig rett fra i krav styrer perioden og ny vurdering uten overstyring bruker søknadsdato`() {
        val søknadsdatoA = LocalDate.now().minusMonths(3)
        val sak = happyCaseFørstegangsbehandling(søknadsdatoA, sendMeldekort = false)
        val søknadsdatoB = søknadsdatoA.minusMonths(1)
        val journalpostB = journalpostId()
        val behandling = sak.sendInnSøknad(
            søknad = TestSøknader.STANDARD_SØKNAD,
            mottattTidspunkt = søknadsdatoB.atStartOfDay(),
            journalpostId = journalpostB,
        )
        val overstyrtDato = søknadsdatoB.minusMonths(1)

        // B er før vedtatt krav A og tar over automatisk. Saksbehandler åpner kravvurderingen for å overstyre.
        val medKravbehov = behandling.leggTilVurderingsbehov(Vurderingsbehov.VURDER_KRAV)
        medKravbehov.medKontekst {
            assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).contains(Definisjon.VURDER_KRAV)
        }
        val kravB = hentKravB(behandling.id, journalpostB)
        val løsningMedOverstyring = VurderKravLøsning(
            setOf(
                RelevantKravLøsningDto(
                    referanse = kravB.referanse.verdi,
                    journalpostId = journalpostB,
                    begrunnelse = "Søkte ikke tidligere fordi brukeren ikke var i stand til det",
                    søknadsdato = Søknadsdato(
                        dato = søknadsdatoB,
                        årsak = SøknadsdatoÅrsak.SøknadMottatt,
                        begrunnelse = "Søknaden ble mottatt",
                    ),
                    overstyrMuligRettFra = OverstyrMuligRettFra(
                        dato = overstyrtDato,
                        årsak = OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere,
                        begrunnelse = "Brukeren var ikke i stand til å søke tidligere",
                    ),
                )
            )
        )

        val etterOverstyring = medKravbehov.løsAvklaringsBehov(løsningMedOverstyring)
        assertThat(hentSak(sak.saksnummer).rettighetsperiode)
            .isEqualTo(Periode(overstyrtDato, Tid.MAKS))

        val medNyttBehov = etterOverstyring.leggTilVurderingsbehov(Vurderingsbehov.VURDER_KRAV)
        medNyttBehov.medKontekst {
            assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).contains(Definisjon.VURDER_KRAV)
        }
        val løsningUtenOverstyring = VurderKravLøsning(
            setOf(
                RelevantKravLøsningDto(
                    referanse = kravB.referanse.verdi,
                    journalpostId = journalpostB,
                    begrunnelse = "Søknadsdatoen er riktig mulig rett fra",
                    søknadsdato = Søknadsdato(
                        dato = søknadsdatoB,
                        årsak = SøknadsdatoÅrsak.SøknadMottatt,
                        begrunnelse = "Søknaden ble mottatt",
                    ),
                    overstyrMuligRettFra = null,
                )
            )
        )
        medNyttBehov.løsAvklaringsBehov(løsningUtenOverstyring)

        assertThat(hentSak(sak.saksnummer).rettighetsperiode)
            .isEqualTo(Periode(søknadsdatoB, Tid.MAKS))
    }

    private fun hentKravB(
        behandlingId: no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId,
        journalpostId: JournalpostId,
    ) = dataSource.transaction(readOnly = true) { connection ->
        postgresRepositoryRegistry.provider(connection)
            .provide<KravRepository>()
            .hentHvisEksisterer(behandlingId)
            ?.gjeldendeSøknadKrav()
            ?.single { it.journalpostId == journalpostId }
            ?: error("Fant ikke relevant krav for søknad $journalpostId")
    }
}
