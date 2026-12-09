package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.ForeslåVedtakLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.VurderAvslag11_27Løsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.VurderKravLøsning
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.behandling.samordning.Ytelse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.avslag11_27.flate.Avslag11_27VurderingDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.avslag11_27.flate.Avslag11_27VurderingerDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantKravLøsningDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.TilleggsopplysningKravLøsningDto
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Vurderingsbehov
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.FeatureToggle
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate

class FlereKravAvslag11_27FlytTest : AbstraktFlytOrkestratorTest(FlereKravAvslag11_27FlytTestUnleash::class) {

    @Test
    fun `søknad etter avslått krav blir automatisk relevant og perioden starter fortsatt på første krav`() {
        val datoA = LocalDate.now().minusMonths(2)
        val datoB = datoA.plusMonths(1)
        val journalpostA = journalpostId()
        val (sak, behandlingA) = sendInnFørsteSøknad(
            mottattTidspunkt = datoA.atStartOfDay(),
            journalpostId = journalpostA,
        )

        vedtaMedAvslagPåKrav(behandlingA, datoA)

        val journalpostB = journalpostId()
        val revurdering = sak.sendInnSøknad(
            søknad = TestSøknader.STANDARD_SØKNAD,
            mottattTidspunkt = datoB.atStartOfDay(),
            journalpostId = journalpostB,
        )

        revurdering.medKontekst {
            assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                .doesNotContain(Definisjon.VURDER_KRAV)
        }
        val krav = kravvurderinger(revurdering.id)
        assertThat(krav.filterIsInstance<RelevantSøknadKrav>().map { it.journalpostId })
            .contains(journalpostA, journalpostB)
        assertThat(hentSak(revurdering).rettighetsperiode.fom).isEqualTo(datoA)
    }

    @Test
    fun `søknad før avslått krav må vurderes manuelt`() {
        val datoA = LocalDate.now()
        val datoB = datoA.minusMonths(1)
        val journalpostA = journalpostId()
        val (sak, behandlingA) = sendInnFørsteSøknad(
            mottattTidspunkt = datoA.atStartOfDay(),
            journalpostId = journalpostA,
        )

        vedtaMedAvslagPåKrav(behandlingA, datoA)

        val journalpostB = journalpostId()
        val revurdering = sak.sendInnSøknad(
            søknad = TestSøknader.STANDARD_SØKNAD,
            mottattTidspunkt = datoB.atStartOfDay(),
            journalpostId = journalpostB,
        )

        revurdering.medKontekst {
            assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                .contains(Definisjon.VURDER_KRAV)
        }
        assertThat(kravvurderinger(revurdering.id).none { it.forJournalpostId(journalpostB) }).isTrue()
    }

    @Test
    fun `flere relevante krav krever avslag på det eldre før behandlingen går videre`() {
        val (behandling, journalpostA, journalpostB, datoA, datoB) = behandlingMedToRelevanteKrav()
        val medBRelevante = løsFramTilAvslag(vurderBRelevant(behandling, journalpostA, journalpostB, datoB), datoA)
        val krav = kravvurderinger(medBRelevante.id).filterIsInstance<RelevantSøknadKrav>()
        val kravA = krav.single { it.journalpostId == journalpostA }
        val kravB = krav.single { it.journalpostId == journalpostB }

        medBRelevante.leggTilVurderingsbehov(Vurderingsbehov.VURDER_AVSLAG_11_27)
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .contains(Definisjon.VURDER_AVSLAG_11_27)
                    .doesNotContain(Definisjon.VURDER_KRAV)
            }
            .assertThrows(UgyldigForespørselException::class) { aktuellBehandling ->
                aktuellBehandling.løsAvklaringsBehov(avslagLøsning(kravA, false, kravB, false))
            }
            .løsAvklaringsBehov(avslagLøsning(kravA, true, kravB, false))
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .doesNotContain(Definisjon.VURDER_AVSLAG_11_27)
                assertThat(this.behandling.status()).isEqualTo(Status.UTREDES)
            }
    }

    @Test
    fun `krav som endres til tilleggsopplysning avbryter behov for avslag etter paragraf 11-27`() {
        val (behandling, journalpostA, journalpostB, datoA, datoB) = behandlingMedToRelevanteKrav()
        val medBRelevante = løsFramTilAvslag(vurderBRelevant(behandling, journalpostA, journalpostB, datoB), datoA)
        medBRelevante.leggTilVurderingsbehov(Vurderingsbehov.VURDER_AVSLAG_11_27)
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .contains(Definisjon.VURDER_AVSLAG_11_27)
            }
            .leggTilVurderingsbehov(Vurderingsbehov.VURDER_KRAV)
            .løsAvklaringsBehov(
                VurderKravLøsning(
                    setOf(
                        TilleggsopplysningKravLøsningDto(
                            journalpostId = journalpostB,
                            begrunnelse = "Søknaden er tilleggsopplysning",
                        )
                    )
                )
            )
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .doesNotContain(Definisjon.VURDER_AVSLAG_11_27)
            }
    }

    private fun behandlingMedToRelevanteKrav(): FemTuple {
        val datoA = LocalDate.now().minusMonths(2)
        val datoB = datoA.plusMonths(1)
        val journalpostA = journalpostId()
        val (sak, førsteBehandling) = sendInnFørsteSøknad(
            mottattTidspunkt = datoA.atStartOfDay(),
            journalpostId = journalpostA,
        )
        val journalpostB = journalpostId()
        val behandling = sak.sendInnSøknad(
            søknad = TestSøknader.STANDARD_SØKNAD,
            mottattTidspunkt = datoB.atStartOfDay(),
            journalpostId = journalpostB,
        )
        assertThat(behandling.id).isEqualTo(førsteBehandling.id)

        val krav = kravvurderinger(behandling.id).filterIsInstance<RelevantSøknadKrav>()
        assertThat(krav.map { it.journalpostId }).contains(journalpostA)
        return FemTuple(behandling, journalpostA, journalpostB, datoA, datoB)
    }

    private fun vurderBRelevant(
        behandling: no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling,
        journalpostA: JournalpostId,
        journalpostB: JournalpostId,
        datoB: LocalDate,
    ): no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling {
        val medBehov = behandling.leggTilVurderingsbehov(Vurderingsbehov.VURDER_KRAV)
        medBehov.medKontekst {
            assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).contains(Definisjon.VURDER_KRAV)
        }
        return medBehov.løsAvklaringsBehov(
            VurderKravLøsning(
                setOf(
                    RelevantKravLøsningDto(
                        journalpostId = journalpostB,
                        begrunnelse = "Søknaden er et relevant krav",
                        søknadsdato = Søknadsdato(
                            dato = datoB,
                            årsak = SøknadsdatoÅrsak.SøknadMottatt,
                            begrunnelse = "Søknaden ble mottatt",
                        ),
                        overstyrMuligRettFra = null,
                    )
                )
            )
        ).also { løstBehandling ->
            val krav = kravvurderinger(løstBehandling.id)
            assertThat(krav.filterIsInstance<RelevantSøknadKrav>().map { vurdering -> vurdering.journalpostId })
                .contains(journalpostA, journalpostB)
            assertThat(krav.single { vurdering -> vurdering.forJournalpostId(journalpostA) }.vurdertAv)
                .isEqualTo(SYSTEMBRUKER)
            assertThat(krav.single { vurdering -> vurdering.forJournalpostId(journalpostB) }.vurdertAv)
                .isNotEqualTo(SYSTEMBRUKER)
            løstBehandling.medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .doesNotContain(Definisjon.VURDER_KRAV)
            }
        }
    }

    private fun vedtaMedAvslagPåKrav(behandling: no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling, fom: LocalDate) {
        behandling
            .løsSykdom(fom)
            .løsBistand(fom)
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsBeregningstidspunkt()
            .løsOppholdskrav(fom)
            .leggTilVurderingsbehov(Vurderingsbehov.VURDER_AVSLAG_11_27)
            .løsAvslag11_27(
                skalAvslås1127 = true,
                brukersYtelse = Ytelse.SYKEPENGER,
                brukersYtelseTom = fom.plusMonths(6),
                harSykepengegrunnlagOver2G = true,
                harArbeidsgiverSykepengerUtbetaling = false,
            )
            .løsAndreStatligeYtelser()
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .fattVedtak()
            .løsVedtaksbrev(typeBrev = TypeBrev.VEDTAK_AVSLAG)
    }

    private fun løsFramTilAvslag(
        behandling: no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling,
        fom: LocalDate,
    ) = behandling
        .løsSykdom(fom)
        .løsBistand(fom)
        .løsRefusjonskrav()
        .løsSykdomsvurderingBrev()
        .bekreftVurderinger()
        .kvalitetssikre()
        .løsBeregningstidspunkt()
        .løsOppholdskrav(fom)

    private fun kravvurderinger(behandlingId: no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId): Set<KravVurdering> =
        dataSource.transaction(readOnly = true) { connection ->
            postgresRepositoryRegistry.provider(connection)
                .provide<KravRepository>()
                .hentHvisEksisterer(behandlingId)
                ?.gjeldendeVurderinger()
                .orEmpty()
        }

    private fun avslagLøsning(
        kravA: RelevantSøknadKrav,
        avslåA: Boolean,
        kravB: RelevantSøknadKrav,
        avslåB: Boolean,
    ) = VurderAvslag11_27Løsning(
        Avslag11_27VurderingerDto(
            vurderinger = listOf(
                kravA.avslagVurdering(avslåA),
                kravB.avslagVurdering(avslåB),
            )
        )
    )

    private fun RelevantSøknadKrav.avslagVurdering(avslå: Boolean) = Avslag11_27VurderingDto(
        referanse = referanse.verdi.toString(),
        begrunnelse = "Vurdering av avslag § 11-27",
        harAnnenFullYtelse = avslå,
        brukersYtelse = Ytelse.SYKEPENGER,
        brukersYtelseTom = LocalDate.now().plusMonths(6),
        harSykepengegrunnlagOver2G = true,
        harArbeidsgiverSykepengerUtbetaling = false,
        skalAvslås1127 = avslå,
    )

    private data class FemTuple(
        val behandling: no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling,
        val journalpostA: JournalpostId,
        val journalpostB: JournalpostId,
        val datoA: LocalDate,
        val datoB: LocalDate,
    )
}

object FlereKravAvslag11_27FlytTestUnleash : FakeUnleashBaseWithDefaultDisabled(
    enabledFlags = listOf(
        BehandlingsflytFeature.IngenValidering,
        BehandlingsflytFeature.KravSteg,
    )
) {
    override fun isEnabled(featureToggle: FeatureToggle) =
        featureToggle == BehandlingsflytFeature.KravManuellVurdering || super.isEnabled(featureToggle)
}
