package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehov
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.utenlandsopphold.UtenlandsOppholdData
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryOppgittUtenlandsopplysningerRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVilkårsresultatRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeDelvurderingRepository
import no.nav.aap.komponenter.type.Periode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

@Fakes
class VurderForutgåendeMedlemskapStegTest {

    private val steg = VurderForutgåendeMedlemskapSteg(inMemoryRepositoryProvider, testGatewayProvider())

    @Test
    fun `Uten registerdata og manuell vurdering åpnes avklaringsbehov og vilkåret er ikke vurdert`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2025)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling, harBoddINorgeSiste5År = false)

        assertThat(steg.utfør(førstegangsKontekst(sak, behandling))).isEqualTo(Fullført)

        assertThat(forutgåendeBehov(behandling)?.erÅpent()).isTrue
        assertThat(medlemskapUtfall(behandling)).containsOnly(Utfall.IKKE_VURDERT)
    }

    @Test
    fun `Steget er idempotent når det kjøres flere ganger uten ny informasjon`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2025)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling, harBoddINorgeSiste5År = false)
        val kontekst = førstegangsKontekst(sak, behandling)

        steg.utfør(kontekst)
        val behovEtterFørste = forutgåendeBehov(behandling)
        val vilkårEtterFørste = medlemskapUtfall(behandling)

        steg.utfør(kontekst)
        steg.utfør(kontekst)

        assertThat(forutgåendeBehov(behandling)?.historikk).isEqualTo(behovEtterFørste?.historikk)
        assertThat(forutgåendeBehov(behandling)?.status()).isEqualTo(behovEtterFørste?.status())
        assertThat(medlemskapUtfall(behandling)).isEqualTo(vilkårEtterFørste)
    }

    @Test
    fun `Oppfylt manuell vurdering gir oppfylt vilkår også ved gjentatte kjøringer`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2025)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling, harBoddINorgeSiste5År = false)
        val kontekst = førstegangsKontekst(sak, behandling)
        steg.utfør(kontekst)

        InMemoryForutgåendeMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(manuellVurdering(behandling, sak, harForutgåendeMedlemskap = true))
        )
        steg.utfør(kontekst)
        steg.utfør(kontekst)

        assertThat(medlemskapUtfall(behandling)).containsOnly(Utfall.OPPFYLT)
    }

    @Test
    fun `Ikke oppfylt manuell vurdering gir ikke oppfylt vilkår`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2025)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling, harBoddINorgeSiste5År = false)
        val kontekst = førstegangsKontekst(sak, behandling)
        steg.utfør(kontekst)

        InMemoryForutgåendeMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(manuellVurdering(behandling, sak, harForutgåendeMedlemskap = false))
        )
        steg.utfør(kontekst)

        assertThat(medlemskapUtfall(behandling)).containsOnly(Utfall.IKKE_OPPFYLT)
    }

    @Test
    fun `Med delvurderinger fra toggle er vilkåret ikke vurdert og manuell vurdering overstyrer`() {
        val steg = VurderForutgåendeMedlemskapSteg(
            inMemoryRepositoryProvider,
            testGatewayProvider(DelvurderingerPåskruddUnleash::class)
        )
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2025)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling, harBoddINorgeSiste5År = false)
        stønadsperioder(behandling, 1 januar 2025 to RelevantKravType.NY_STØNADSPERIODE)
        val kontekst = førstegangsKontekst(sak, behandling)

        steg.utfør(kontekst)

        assertThat(forutgåendeBehov(behandling)?.erÅpent()).isTrue
        assertThat(medlemskapUtfall(behandling)).containsOnly(Utfall.IKKE_VURDERT)

        InMemoryForutgåendeMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(manuellVurdering(behandling, sak, harForutgåendeMedlemskap = true))
        )
        steg.utfør(kontekst)
        steg.utfør(kontekst)

        assertThat(medlemskapUtfall(behandling)).containsOnly(Utfall.OPPFYLT)
    }

    @Test
    fun `Med delvurderinger fra toggle gir lagrede delvurderinger oppfylt og avklaringsbehov for riktige perioder`() {
        val (sak, behandling, andreKrav) = revurderingMedAndreKrav(RelevantKravType.MIGRERT_STØNADSPERIODE)

        assertAndreKravKreverVurdering(sak, behandling, andreKrav)
    }

    @Test
    fun `Med delvurderinger fra toggle krever gjeninntreden etter opphør ny automatisk vurdering og avklaringsbehov`() {
        val (sak, behandling, andreKrav) = revurderingMedAndreKrav(RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR)

        assertAndreKravKreverVurdering(sak, behandling, andreKrav)
    }

    private data class RevurderingMedAndreKrav(val sak: Sak, val behandling: Behandling, val andreKrav: LocalDate)

    /** Første krav er automatisk oppfylt i forrige behandling og gjenbrukes. Revurderingen kjører steget. */
    private fun revurderingMedAndreKrav(andreKravType: RelevantKravType): RevurderingMedAndreKrav {
        val steg = VurderForutgåendeMedlemskapSteg(
            inMemoryRepositoryProvider,
            testGatewayProvider(DelvurderingerPåskruddUnleash::class)
        )
        val (sak, forrigeBehandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2025)
        val behandling = InMemoryBehandlingRepository.opprettBehandling(
            sakId = sak.id,
            typeBehandling = TypeBehandling.Revurdering,
            forrigeBehandlingId = forrigeBehandling.id,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                årsak = ÅrsakTilOpprettelse.SØKNAD,
            ),
        )
        gjørPotensieltOppfyltRettighetstype(forrigeBehandling, sak)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)
        oppgiUtenlandsopplysninger(behandling, harBoddINorgeSiste5År = false)
        val andreKrav = 1 januar 2026
        stønadsperioder(
            behandling,
            1 januar 2025 to RelevantKravType.NY_STØNADSPERIODE,
            andreKrav to andreKravType,
        )
        InMemoryForutgåendeDelvurderingRepository.lagre(
            forrigeBehandling.id,
            listOf(
                ForutgåendeDelvurderingerGrunnlag(
                    kanBehandlesAutomatisk = true,
                    tilhørighetVurdering = emptyList(),
                    relevantDato = 1 januar 2025,
                    vurdertIBehandling = forrigeBehandling.id,
                )
            )
        )

        steg.utfør(kontekst(sak, behandling, VurderingType.REVURDERING))

        return RevurderingMedAndreKrav(sak, behandling, andreKrav)
    }

    private fun assertAndreKravKreverVurdering(sak: Sak, behandling: Behandling, andreKrav: LocalDate) {
        assertThat(medlemskapPerioder(behandling)).containsExactly(
            Periode(sak.rettighetsperiode.fom, andreKrav.minusDays(1)) to Utfall.OPPFYLT,
            Periode(andreKrav, sak.rettighetsperiode.tom) to Utfall.IKKE_VURDERT,
        )
        assertThat(forutgåendeBehov(behandling)?.erÅpent()).isTrue
        assertThat(forutgåendeBehov(behandling)?.perioderVedtaketBehøverVurdering())
            .containsExactly(Periode(andreKrav, sak.rettighetsperiode.tom))
    }

    @Test
    fun `Vurderingstyper uten vilkårsvurdering lar vilkår og avklaringsbehov være urørt`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2025)
        gjørPotensieltOppfyltRettighetstype(behandling, sak)

        steg.utfør(kontekst(sak, behandling, VurderingType.MELDEKORT))

        assertThat(medlemskapUtfall(behandling)).isEmpty()
    }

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

    private fun stønadsperioder(behandling: Behandling, vararg perioder: Pair<LocalDate, RelevantKravType>) {
        val kravOgStønadsperioder = perioder.map { (startDato, type) ->
            val referanse = Kravreferanse.ny()
            RelevantSøknadKrav(
                referanse = referanse,
                journalpostId = JournalpostId(startDato.toString()),
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = "Test",
                vurdertIBehandling = behandling.id,
                opprettet = Instant.now(),
                søknadsdato = Søknadsdato(startDato, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
                overstyrMuligRettFra = null,
                muligRettFra = startDato,
            ) to StønadsperiodeVurdering(
                referanse = referanse,
                opprettet = Instant.now(),
                vurdertIBehandling = behandling.id,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = "Test",
                harHattOrdinærSiste52Uker = type == RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR,
                harGjenværendeKvote = type == RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR,
                relevantKravType = type,
                startDato = startDato,
            )
        }
        InMemoryKravRepository.lagre(behandling.id, kravOgStønadsperioder.map { it.first }.toSet())
        InMemoryStønadsperiodeRepository.lagre(behandling.id, kravOgStønadsperioder.map { it.second }.toSet())
    }

    object DelvurderingerPåskruddUnleash : FakeUnleashBaseWithDefaultDisabled(
        listOf(BehandlingsflytFeature.ForutgaaendeMedlemskapFraDelvurderinger)
    )

    private fun førstegangsKontekst(sak: Sak, behandling: Behandling) =
        kontekst(sak, behandling, VurderingType.FØRSTEGANGSBEHANDLING)

    private fun kontekst(sak: Sak, behandling: Behandling, vurderingType: VurderingType): FlytKontekstMedPerioder =
        flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = vurderingType
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.MOTTATT_SØKNAD)
            this.rettighetsperiode = sak.rettighetsperiode
        }

    private fun forutgåendeBehov(behandling: Behandling): Avklaringsbehov? =
        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP)

    private fun medlemskapUtfall(behandling: Behandling): List<Utfall> {
        val vilkårsresultat: Vilkårsresultat = InMemoryVilkårsresultatRepository.hent(behandling.id)
        return vilkårsresultat.optionalVilkår(Vilkårtype.MEDLEMSKAP)
            ?.vilkårsperioder()
            ?.map { it.utfall }
            .orEmpty()
    }

    private fun medlemskapPerioder(behandling: Behandling): List<Pair<Periode, Utfall>> =
        InMemoryVilkårsresultatRepository.hent(behandling.id).optionalVilkår(Vilkårtype.MEDLEMSKAP)
            ?.vilkårsperioder()
            ?.map { it.periode to it.utfall }
            .orEmpty()

    private fun manuellVurdering(behandling: Behandling, sak: Sak, harForutgåendeMedlemskap: Boolean) =
        ManuellVurderingForForutgåendeMedlemskap(
            begrunnelse = "Begrunnelse",
            harForutgåendeMedlemskap = harForutgåendeMedlemskap,
            varMedlemMedNedsattArbeidsevne = null,
            medlemMedUnntakAvMaksFemAar = null,
            vurdertAv = Bruker("Saksbehandler"),
            vurdertTidspunkt = LocalDateTime.of(2025, 1, 2, 12, 0),
            vurdertIBehandling = behandling.id,
            fom = sak.rettighetsperiode.fom
        )
}
