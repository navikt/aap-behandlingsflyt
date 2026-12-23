package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehov
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.utenlandsopphold.UtenlandsOppholdData
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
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
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryOppgittUtenlandsopplysningerRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVilkårsresultatRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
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
class VurderForutgåendeMedlemskapStegKravTest {
    // Tjenestens kravsjekk (nårEndringIKrav) åpner behovet for ny stønadsperiode, og den ligger bak en toggle per sak
    // som bare LokalUnleash har på.
    private val steg = VurderForutgåendeMedlemskapSteg(
        inMemoryRepositoryProvider,
        testGatewayProvider(LokalUnleash::class)
    )

    private val førsteKravDato = 1 januar 2025
    private val andreKravDato = 1 januar 2026

    @Test
    fun `ny stønadsperiode krever egen manuell vurdering selv om vurderingen fra forrige krav gjelder videre`() {
        val (sak, forrige, behandling, andreKrav) = revurderingMedToKrav(harBoddINorgeSiste5År = false)
        manuellVurderingFraForrigeKrav(sak, forrige, behandling)

        steg.utfør(revurderingskontekst(sak, behandling))

        assertThat(forutgåendeBehov(behandling)?.erÅpent()).isTrue
        assertThat(forutgåendeBehov(behandling)?.perioderSomIkkeErTilstrekkeligVurdert())
            .containsExactly(Periode(andreKrav, sak.rettighetsperiode.tom))
    }

    @Test
    fun `ny manuell vurdering som starter i den nye stønadsperioden dekker den`() {
        val (sak, forrige, behandling, andreKrav) = revurderingMedToKrav(harBoddINorgeSiste5År = false)
        manuellVurderingFraForrigeKrav(sak, forrige, behandling)
        val kontekst = revurderingskontekst(sak, behandling)
        steg.utfør(kontekst)

        InMemoryForutgåendeMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(
                manuellVurdering(forrige, sak.rettighetsperiode.fom, harForutgåendeMedlemskap = true),
                manuellVurdering(behandling, andreKrav, harForutgåendeMedlemskap = false),
            )
        )
        steg.utfør(kontekst)

        assertThat(forutgåendeBehov(behandling)?.perioderSomIkkeErTilstrekkeligVurdert()).isEmpty()
    }

    @Test
    fun `uten forrige behandling finnes ingen ny stønadsperiode og vurderingen fra første krav dekker alt`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = førsteKravDato)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling, harBoddINorgeSiste5År = false)
        InMemoryForutgåendeMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(manuellVurdering(behandling, sak.rettighetsperiode.fom, harForutgåendeMedlemskap = true))
        )

        steg.utfør(
            flytKontekstMedPerioder {
                this.behandling = behandling
                this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
                this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.MOTTATT_SØKNAD)
                this.rettighetsperiode = sak.rettighetsperiode
            }
        )

        assertThat(forutgåendeBehov(behandling)?.perioderSomIkkeErTilstrekkeligVurdert().orEmpty()).isEmpty()
    }

    private data class Oppsett(val sak: Sak, val forrige: Behandling, val behandling: Behandling, val andreKrav: LocalDate)

    /** Forrige behandling har første krav. Revurderingen har det samme kravet og et nytt, senere krav. */
    private fun revurderingMedToKrav(harBoddINorgeSiste5År: Boolean): Oppsett {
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
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling, harBoddINorgeSiste5År)

        InMemoryKravRepository.kopier(forrige.id, behandling.id)
        InMemoryStønadsperiodeRepository.kopier(forrige.id, behandling.id)
        leggTilKrav(behandling, andreKravDato)

        return Oppsett(sak, forrige, behandling, andreKravDato)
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

    /** Saksbehandler vurderte forutgående medlemskap som oppfylt i forrige behandling. Vurderingen følger med. */
    private fun manuellVurderingFraForrigeKrav(sak: Sak, forrige: Behandling, behandling: Behandling) {
        val vurdering = manuellVurdering(forrige, sak.rettighetsperiode.fom, harForutgåendeMedlemskap = true)
        InMemoryForutgåendeMedlemskapRepository.lagreVurderinger(forrige.id, listOf(vurdering))
        InMemoryForutgåendeMedlemskapRepository.lagreVurderinger(behandling.id, listOf(vurdering))
    }

    private fun manuellVurdering(behandling: Behandling, fom: LocalDate, harForutgåendeMedlemskap: Boolean) =
        ManuellVurderingForForutgåendeMedlemskap(
            begrunnelse = "Begrunnelse",
            harForutgåendeMedlemskap = harForutgåendeMedlemskap,
            varMedlemMedNedsattArbeidsevne = null,
            medlemMedUnntakAvMaksFemAar = null,
            vurdertAv = Bruker("Saksbehandler"),
            vurdertTidspunkt = LocalDateTime.of(2025, 1, 2, 12, 0),
            vurdertIBehandling = behandling.id,
            fom = fom,
        )

    private fun revurderingskontekst(sak: Sak, behandling: Behandling): FlytKontekstMedPerioder =
        flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.REVURDERING
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.MOTTATT_SØKNAD)
            this.rettighetsperiode = sak.rettighetsperiode
        }

    private fun forutgåendeBehov(behandling: Behandling): Avklaringsbehov? =
        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP)

    // Uten en potensielt oppfylt rettighetstype gir tidligere vurderinger uunngåelig avslag før medlemskapssteget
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

    private fun oppgiUtenlandsopplysninger(behandling: Behandling, harBoddINorgeSiste5År: Boolean) {
        InMemoryOppgittUtenlandsopplysningerRepository.lagreOppgittUtenlandsOppplysninger(
            behandling.id,
            JournalpostId("1"),
            UtenlandsOppholdData(
                harBoddINorgeSiste5År = harBoddINorgeSiste5År,
                harArbeidetINorgeSiste5År = true,
                arbeidetUtenforNorgeFørSykdom = false,
                iTilleggArbeidUtenforNorge = false,
                utenlandsOpphold = null
            )
        )
    }
}
