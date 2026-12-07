package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Vurderingsbehov
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.underveis.UnderveisRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.FeatureToggle
import no.nav.aap.komponenter.dbconnect.transaction
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Utforsker flere krav: førstegangsbehandlingen er avslått på § 11-27, og ny søknad skal da bli nytt krav.
 *
 * Den første testen verifiserer bare kravene. Den andre driver den nye behandlingen helt til vedtak, og er
 * eksplorerende: den skal vise om stegene etter [no.nav.aap.behandlingsflyt.forretningsflyt.steg.KravSteg] klarer
 * å innvilge det nye kravet. Feil her er funn til docs/flere-krav-i-produksjon.md, ikke nødvendigvis feil i testen.
 */
class NyttKravEtterAvslag11_27FlytTest : AbstraktFlytOrkestratorTest(NyttKravEtterAvslag11_27FlytTestUnleash::class) {

    private val førsteSøknadMottatt = LocalDate.now().minusMonths(3)
    private val nySøknadMottatt = førsteSøknadMottatt.plusMonths(1)

    @Test
    fun `ny søknad etter avslag på 11-27 gir to relevante krav og to segmenter i kravtidslinjen`() {
        val (sak, _) = avslåttFørstegangsbehandling()

        val nyBehandling = sak.sendInnSøknad(
            søknad = TestSøknader.STANDARD_SØKNAD,
            mottattTidspunkt = nySøknadMottatt.atStartOfDay(),
        )

        val kravgrunnlag = hentKravgrunnlag(nyBehandling.id)
        assertThat(kravgrunnlag.gjeldendeSøknadKrav()).hasSize(2)
        assertThat(kravgrunnlag.gjeldendeSøknadKrav().map { it.muligRettFra })
            .describedAs("Første krav er fra første søknad, det andre fra søknaden etter avslaget")
            .containsExactlyInAnyOrder(førsteSøknadMottatt, nySøknadMottatt)
        assertThat(kravgrunnlag.gjeldendeVurderinger().filterIsInstance<Tilleggsopplysning>()).isEmpty()
        assertThat(kravgrunnlag.kravtidslinje().segmenter()).hasSize(2)
    }

    @Test
    fun `det nye kravet etter avslag på 11-27 kan innvilges, og avslaget gjelder bare det første kravet`() {
        val (sak, førstegang) = avslåttFørstegangsbehandling()
        val førstegangsId = førstegang.id

        val nyBehandling = sak.sendInnSøknad(
            søknad = TestSøknader.STANDARD_SØKNAD,
            mottattTidspunkt = nySøknadMottatt.atStartOfDay(),
        )
        // FUNN 1: behandlingen stopper på lovvalg og medlemskap. Uten nytt krav (toggle av) åpnes bare
        // SKRIV_VEDTAKSBREV. Se løsLovvalgHeleRettighetsperioden. Når dette er løst per krav, skal denne feile, og
        // omveien under skal fjernes.
        assertThat(hentAvklaringsbehovSomMåLøses(nyBehandling).map { it.definisjon })
            .describedAs("FUNN 1: lovvalg og medlemskap åpnes av det nye kravet")
            .containsExactly(Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP)
        assertThat(hentKravgrunnlag(nyBehandling.id).gjeldendeSøknadKrav()).hasSize(2)

        // Løserne krever vurderinger som dekker hele Sak.rettighetsperiode, som starter ved første krav.
        // Hvert avklaringsbehov løses bare hvis det er åpent, siden vi ikke vet hvilke steg som gjenåpnes.
        val vedtatt = nyBehandling
            .løsHvisÅpent(Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP) { løsLovvalgHeleRettighetsperioden() }
            .løsHvisÅpent(Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP) { løsForutgåendeMedlemskap(nySøknadMottatt) }
            .løsHvisÅpent(Definisjon.AVKLAR_SYKDOM) { løsSykdom(nySøknadMottatt) }
            .løsHvisÅpent(Definisjon.AVKLAR_BISTANDSBEHOV) { løsBistand(nySøknadMottatt) }
            .løsHvisÅpent(Definisjon.REFUSJON_KRAV) { løsRefusjonskrav() }
            .løsHvisÅpent(Definisjon.SKRIV_SYKDOMSVURDERING_BREV) { løsSykdomsvurderingBrev() }
            .løsHvisÅpent(Definisjon.BEKREFT_VURDERINGER_OPPFØLGING) { bekreftVurderinger() }
            .løsHvisÅpent(Definisjon.KVALITETSSIKRING) { kvalitetssikre() }
            .løsHvisÅpent(Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT) { løsBeregningstidspunkt(nySøknadMottatt) }
            .løsHvisÅpent(Definisjon.AVKLAR_OPPHOLDSKRAV) { løsOppholdskrav(nySøknadMottatt) }
            .løsHvisÅpent(Definisjon.SAMORDNING_ANDRE_STATLIGE_YTELSER) { løsAndreStatligeYtelser() }
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .describedAs("Når forutgående behov er løst, skal bare foreslå vedtak gjenstå")
                    .containsOnly(Definisjon.FORESLÅ_VEDTAK)
            }
            .løsForeslåVedtak()
            .fattVedtak()
            .løsVedtaksbrev(TypeBrev.VEDTAK_INNVILGELSE)

        vedtatt.medKontekst {
            assertThat(this.behandling.status()).isEqualTo(Status.AVSLUTTET)
        }
        // FUNN 2: uten nytt krav åpner den nye behandlingen ingen av disse (kontroll med toggle av). De åpnes av det
        // nye kravet fordi periodene i kravtidslinjen ikke er vurdert. Alle løses med det nye kravets startdato, uten å
        // røre vurderingene i perioden til det første kravet. Rekkefølgen og settet er bevisst fastlåst her, så nye
        // eller manglende behov blir synlige.
        assertThat(løsteBehov)
            .describedAs("FUNN 2: behov som åpnes av det nye kravet")
            .containsExactly(
                Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP,
                Definisjon.AVKLAR_SYKDOM,
                Definisjon.AVKLAR_BISTANDSBEHOV,
                Definisjon.REFUSJON_KRAV,
                Definisjon.SKRIV_SYKDOMSVURDERING_BREV,
                Definisjon.BEKREFT_VURDERINGER_OPPFØLGING,
                Definisjon.KVALITETSSIKRING,
                Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT,
                Definisjon.AVKLAR_OPPHOLDSKRAV,
                Definisjon.SAMORDNING_ANDRE_STATLIGE_YTELSER,
            )

        val vilkårsresultat = hentVilkårsresultat(vedtatt.id)

        val avslagPå1127 = vilkårsresultat.optionalVilkår(Vilkårtype.SAMORDNING)
            ?.vilkårsperioder().orEmpty()
            .filter { it.avslagsårsak == Avslagsårsak.ANNEN_FULL_YTELSE_AVSLAG }
        assertThat(avslagPå1127)
            .describedAs("Avslaget på § 11-27 fra første behandling gjelder fortsatt det første kravet")
            .isNotEmpty()
            .allSatisfy { assertThat(it.periode.tom).isBefore(nySøknadMottatt) }

        // Vurderingene i perioden til det første kravet skal ikke være endret av at det nye kravet ble løst.
        val forrigeVilkårsresultat = hentVilkårsresultat(førstegangsId)
        val endredeVilkårIFørsteKrav = Vilkårtype.entries.mapNotNull { vilkårtype ->
            val før = forrigeVilkårsresultat.tidslinjeFor(vilkårtype).segment(førsteSøknadMottatt)?.verdi
            val etter = vilkårsresultat.tidslinjeFor(vilkårtype).segment(førsteSøknadMottatt)?.verdi
            if (før?.utfall != etter?.utfall || før?.avslagsårsak != etter?.avslagsårsak) {
                "$vilkårtype: ${før?.utfall}/${før?.avslagsårsak} -> ${etter?.utfall}/${etter?.avslagsårsak}"
            } else null
        }
        assertThat(endredeVilkårIFørsteKrav)
            .describedAs("FUNN 3: vilkår som er endret i perioden til det første kravet")
            .isEmpty()

        // Innvilgelse av det nye kravet: det er rettighetstype fra det nye kravet og utover, og ingen i perioden til det
        // avslåtte kravet. Andre vilkår (alder etter 2074, kvote som tar slutt, sykepengeerstatning) er ikke oppfylt
        // for enhver innvilgelse, og sjekkes derfor ikke.
        val rettighetstyper = dataSource.transaction(readOnly = true) { UnderveisRepositoryImpl(it).hent(vedtatt.id) }
            .somTidslinje()
            .mapNotNull { it.rettighetsType }
            .komprimer()
        assertThat(rettighetstyper.segment(nySøknadMottatt))
            .describedAs("Det nye kravet skal gi rettighetstype fra ${nySøknadMottatt}. Rettighetstyper: $rettighetstyper")
            .isNotNull()
        assertThat(rettighetstyper.segment(førsteSøknadMottatt))
            .describedAs("Det avslåtte kravet skal ikke gi rettighetstype. Rettighetstyper: $rettighetstyper")
            .isNull()
    }

    /** Førstegangsbehandling som er avslått på § 11-27 og avsluttet. */
    private fun avslåttFørstegangsbehandling(): Pair<Sak, Behandling> {
        val fom = førsteSøknadMottatt
        val (sak, førstegangsbehandling) = sendInnFørsteSøknad(mottattTidspunkt = fom.atStartOfDay())

        val avsluttet = førstegangsbehandling
            .løsSykdom(fom)
            .løsBistand(fom)
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsBeregningstidspunkt(fom)
            .løsOppholdskrav(fom)
            .leggTilVurderingsbehov(Vurderingsbehov.VURDER_AVSLAG_11_27)
            .løsAvslag11_27(skalAvslås1127 = true)
            .løsAndreStatligeYtelser()
            .løsForeslåVedtak()
            .fattVedtak()
            .løsVedtaksbrev(typeBrev = TypeBrev.VEDTAK_AVSLAG)
        avsluttet.medKontekst {
            assertThat(this.behandling.status()).isEqualTo(Status.AVSLUTTET)
        }
        return Pair(sak, avsluttet)
    }

    /**
     * FUNN 1 (lovvalg og medlemskap, utenfor omfanget) og TULL i testen.
     *
     * Med flere krav åpner `AVKLAR_LOVVALG_MEDLEMSKAP` i den nye behandlingen. Årsaken er trolig TODO-en «Denne må
     * gjøres per krav» i `LovvalgMedlemskapVurderingService`: inntekter hentes bare for `rettighetsPeriode.fom`.
     * `AvklarPeriodisertLovvalgMedlemskapLøser` krever at forrige behandlings manuelle vurderinger pluss de nye
     * dekker hele `Sak.rettighetsperiode`. Førstegangsbehandlingen ble vurdert automatisk, så det finnes ingen
     * vurdering å bygge på. Vi kan ikke løse bare det nye kravets periode.
     *
     * TULL: vi sender derfor en vurdering fra rettighetsperiodens start (medlem = true, som den automatiske
     * vurderingen ga for det første kravet). Dette gjør om den automatiske vurderingen av første krav til en
     * manuell med samme utfall. Det er ikke ønsket oppførsel, og må løses i lovvalg-steget.
     */
    private fun Behandling.løsLovvalgHeleRettighetsperioden(): Behandling = løsLovvalg(førsteSøknadMottatt)

    private val løsteBehov = mutableListOf<Definisjon>()

    private fun Behandling.løsHvisÅpent(definisjon: Definisjon, løs: Behandling.() -> Behandling): Behandling {
        val erÅpent = hentAvklaringsbehovSomMåLøses(this).any { it.definisjon == definisjon }
        if (erÅpent) løsteBehov += definisjon
        return if (erÅpent) løs() else this
    }

    private fun hentKravgrunnlag(behandlingId: BehandlingId): KravGrunnlag =
        dataSource.transaction(readOnly = true) { connection ->
            postgresRepositoryRegistry.provider(connection)
                .provide<KravRepository>()
                .hent(behandlingId)
        }
}

object NyttKravEtterAvslag11_27FlytTestUnleash : FakeUnleashBaseWithDefaultDisabled(
    enabledFlags = listOf(
        BehandlingsflytFeature.IngenValidering,
        BehandlingsflytFeature.Avslag11_27,
        BehandlingsflytFeature.KravSteg,
    )
) {
    override fun erPåskruddForSak(featureToggle: FeatureToggle, variantName: String, saksnummer: Saksnummer) =
        featureToggle == BehandlingsflytFeature.NyttKravEtterAvslag11_27
}
