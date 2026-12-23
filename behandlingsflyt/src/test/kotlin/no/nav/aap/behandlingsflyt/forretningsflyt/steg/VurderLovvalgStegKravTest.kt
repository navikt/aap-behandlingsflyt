package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehov
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.EØSLandEllerLandMedAvtale
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.LovvalgDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForLovvalgMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.MedlemskapDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.utenlandsopphold.UtenlandsOppholdData
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.LokalUnleash
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryLovvalgMedlemskapRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryOppgittUtenlandsopplysningerRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVilkårsresultatRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * En manuell vurdering fra et tidligere krav gjelder til Tid.MAKS og dekker derfor også en ny stønadsperiode.
 * Den nye stønadsperioden skal likevel kreve en egen vurdering når den ikke kan vurderes automatisk.
 */
@Fakes
class VurderLovvalgStegKravTest {
    // Tjenestens kravsjekk (nårEndringIKrav) åpner behovet for ny stønadsperiode, og den ligger bak en toggle per sak
    // som bare LokalUnleash har på.
    private val steg = VurderLovvalgSteg(
        inMemoryRepositoryProvider,
        createGatewayProvider { register<LokalUnleash>() },
    )

    private val førsteKravDato = 1 januar 2025
    private val andreKravDato = 1 januar 2026

    @Test
    fun `ny stønadsperiode krever egen manuell vurdering selv om vurderingen fra forrige krav gjelder videre`() {
        val (sak, forrige, behandling) = revurderingMedToKrav()
        manuellVurderingFraForrigeKrav(sak, forrige, behandling)

        steg.utfør(revurderingskontekst(sak, behandling))

        assertThat(lovvalgBehov(behandling)?.erÅpent()).isTrue
        assertThat(lovvalgBehov(behandling)?.perioderSomIkkeErTilstrekkeligVurdert())
            .containsExactly(Periode(andreKravDato, sak.rettighetsperiode.tom))
    }

    @Test
    fun `ny manuell vurdering som starter i den nye stønadsperioden dekker den`() {
        val (sak, forrige, behandling) = revurderingMedToKrav()
        manuellVurderingFraForrigeKrav(sak, forrige, behandling)
        val kontekst = revurderingskontekst(sak, behandling)
        steg.utfør(kontekst)

        InMemoryLovvalgMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(
                manuellVurdering(forrige, sak.rettighetsperiode.fom, medlem = true),
                manuellVurdering(behandling, andreKravDato, medlem = false),
            )
        )
        steg.utfør(kontekst)

        assertThat(lovvalgBehov(behandling)?.perioderSomIkkeErTilstrekkeligVurdert()).isEmpty()
    }

    @Test
    fun `uten forrige behandling finnes ingen ny stønadsperiode og vurderingen fra første krav dekker alt`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = førsteKravDato)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling)
        InMemoryLovvalgMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(manuellVurdering(behandling, sak.rettighetsperiode.fom, medlem = true))
        )

        steg.utfør(
            flytKontekstMedPerioder {
                this.behandling = behandling
                this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
                this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.MOTTATT_SØKNAD)
                this.rettighetsperiode = sak.rettighetsperiode
            }
        )

        assertThat(lovvalgBehov(behandling)?.perioderSomIkkeErTilstrekkeligVurdert().orEmpty()).isEmpty()
    }

    private data class Oppsett(val sak: Sak, val forrige: Behandling, val behandling: Behandling)

    /** Forrige behandling har første krav. Revurderingen har det samme kravet og et nytt, senere krav. */
    private fun revurderingMedToKrav(): Oppsett {
        val (sak, forrige) = opprettInMemorySakOgBehandling(søknadsdato = førsteKravDato)
        val behandling = InMemoryBehandlingRepository.opprettBehandling(
            sakId = sak.id,
            typeBehandling = TypeBehandling.Revurdering,
            forrigeBehandlingId = forrige.id,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                årsak = ÅrsakTilOpprettelse.SØKNAD,
            ),
        )
        gjørPotensieltOppfyltRettighetstype(forrige, sak)
        gjørLovvalgOppfylt(forrige, sak)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling)

        InMemoryKravRepository.kopier(forrige.id, behandling.id)
        InMemoryStønadsperiodeRepository.kopier(forrige.id, behandling.id)
        leggTilKrav(behandling, andreKravDato)

        return Oppsett(sak, forrige, behandling)
    }

    private fun leggTilKrav(behandling: Behandling, startDato: LocalDate) {
        val referanse = Kravreferanse.ny()
        val krav = RelevantSøknadKrav(
            referanse = referanse,
            journalpostId = JournalpostId(startDato.toString()),
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Nytt krav",
            vurdertIBehandling = behandling.id,
            opprettet = Instant.now(),
            søknadsdato = Søknadsdato(startDato, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
            overstyrMuligRettFra = null,
            muligRettFra = startDato,
        )
        val stønadsperiode = StønadsperiodeVurdering(
            referanse = referanse,
            opprettet = Instant.now(),
            vurdertIBehandling = behandling.id,
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Ny stønadsperiode",
            harHattOrdinærSiste52Uker = false,
            harGjenværendeKvote = false,
            relevantKravType = RelevantKravType.NY_STØNADSPERIODE,
            startDato = startDato,
        )
        InMemoryKravRepository.lagre(behandling.id, InMemoryKravRepository.hent(behandling.id).vurderinger + krav)
        InMemoryStønadsperiodeRepository.lagre(
            behandling.id,
            InMemoryStønadsperiodeRepository.hentHvisEksisterer(behandling.id)!!.vurderinger + stønadsperiode
        )
    }

    /** Saksbehandler vurderte lovvalg og medlemskap som oppfylt i forrige behandling. Vurderingen følger med. */
    private fun manuellVurderingFraForrigeKrav(sak: Sak, forrige: Behandling, behandling: Behandling) {
        val vurdering = manuellVurdering(forrige, sak.rettighetsperiode.fom, medlem = true)
        InMemoryLovvalgMedlemskapRepository.lagreVurderinger(forrige.id, listOf(vurdering))
        InMemoryLovvalgMedlemskapRepository.lagreVurderinger(behandling.id, listOf(vurdering))
    }

    private fun manuellVurdering(behandling: Behandling, fom: LocalDate, medlem: Boolean) =
        ManuellVurderingForLovvalgMedlemskap(
            lovvalg = LovvalgDto("Begrunnelse", EØSLandEllerLandMedAvtale.NOR),
            medlemskap = MedlemskapDto("Begrunnelse", medlem),
            vurdertAv = Bruker("Saksbehandler"),
            vurdertDato = LocalDateTime.of(2025, 1, 2, 12, 0),
            fom = fom,
            vurdertIBehandling = behandling.id,
        )

    private fun revurderingskontekst(sak: Sak, behandling: Behandling): FlytKontekstMedPerioder =
        flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.REVURDERING
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.MOTTATT_SØKNAD)
            this.rettighetsperiode = sak.rettighetsperiode
        }

    private fun lovvalgBehov(behandling: Behandling): Avklaringsbehov? =
        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP)

    // Uten en potensielt oppfylt rettighetstype gir tidligere vurderinger uunngåelig avslag før lovvalgssteget
    private fun gjørPotensieltOppfyltRettighetstype(behandling: Behandling, sak: Sak) {
        val vilkårsresultat = InMemoryVilkårsresultatRepository.hent(behandling.id)
        vilkårsresultat.leggTilHvisIkkeEksisterer(Vilkårtype.ALDERSVILKÅRET).leggTilVurderinger(
            tidslinjeOf(
                sak.rettighetsperiode to Vilkårsvurdering(
                    utfall = Utfall.OPPFYLT,
                    manuellVurdering = false,
                    begrunnelse = null,
                    faktagrunnlag = null,
                )
            )
        )
        vilkårsresultat.leggTilHvisIkkeEksisterer(Vilkårtype.OVERGANGUFØREVILKÅRET).leggTilVurderinger(
            tidslinjeOf(
                sak.rettighetsperiode to Vilkårsvurdering(
                    utfall = Utfall.OPPFYLT,
                    manuellVurdering = true,
                    begrunnelse = null,
                    faktagrunnlag = null,
                )
            )
        )
        InMemoryVilkårsresultatRepository.lagre(behandling.id, vilkårsresultat)
    }

    // Steget leser forrige behandlings lovvalgsvilkår for å vite om forrige hadde avslag
    private fun gjørLovvalgOppfylt(behandling: Behandling, sak: Sak) {
        val vilkårsresultat = InMemoryVilkårsresultatRepository.hent(behandling.id)
        vilkårsresultat.leggTilHvisIkkeEksisterer(Vilkårtype.LOVVALG).leggTilVurderinger(
            tidslinjeOf(
                sak.rettighetsperiode to Vilkårsvurdering(
                    utfall = Utfall.OPPFYLT,
                    manuellVurdering = true,
                    begrunnelse = null,
                    faktagrunnlag = null,
                )
            )
        )
        InMemoryVilkårsresultatRepository.lagre(behandling.id, vilkårsresultat)
    }

    // Bor ikke i Norge, så lovvalg og medlemskap kan ikke vurderes automatisk
    private fun oppgiUtenlandsopplysninger(behandling: Behandling) {
        InMemoryOppgittUtenlandsopplysningerRepository.lagreOppgittUtenlandsOppplysninger(
            behandling.id,
            JournalpostId("1"),
            UtenlandsOppholdData(
                harBoddINorgeSiste5År = false,
                harArbeidetINorgeSiste5År = true,
                arbeidetUtenforNorgeFørSykdom = false,
                iTilleggArbeidUtenforNorge = false,
                utenlandsOpphold = null
            )
        )
    }
}
