package no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

@Fakes
class ForutgåendeMedlemskapInformasjonskravPerKravTest {

    private val informasjonskrav = ForutgåendeMedlemskapInformasjonskrav.konstruer(
        inMemoryRepositoryProvider,
        testGatewayProvider()
    )

    @Test
    fun `registerperioden dekker femårsvinduet til alle relevante krav`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 mars 2025, medKrav = false)
        lagreKrav(
            behandling,
            1 mars 2025 to RelevantKravType.NY_STØNADSPERIODE,
            1 januar 2026 to RelevantKravType.MIGRERT_STØNADSPERIODE
        )

        val input = informasjonskrav.klargjør(kontekst(sak.rettighetsperiode, behandling))

        assertThat(input.kravViKreverVurderingFor.map { it.startDato })
            .containsExactlyInAnyOrder(1 mars 2025, 1 januar 2026)
        assertThat(input.registerperiode).isEqualTo(Periode(1 mars 2020, 1 januar 2026))
        assertThat(input.datoerSomInntektSkalHentesIForholdTil).containsExactlyInAnyOrder(1 mars 2025, 1 januar 2026)
    }

    @Test
    fun `gjenopptak etter stans er ikke et relevant krav`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 mars 2025, medKrav = false)
        lagreKrav(
            behandling,
            1 mars 2025 to RelevantKravType.NY_STØNADSPERIODE,
            1 februar 2026 to RelevantKravType.GJENOPPTAK_ETTER_STANS(listOf(Avslagsårsak.BRUDD_PÅ_AKTIVITETSPLIKT_STANS))
        )

        val input = informasjonskrav.klargjør(kontekst(sak.rettighetsperiode, behandling))

        assertThat(input.kravViKreverVurderingFor.map { it.startDato }).containsExactly(1 mars 2025)
        assertThat(input.registerperiode).isEqualTo(Periode(1 mars 2020, 1 mars 2025))
    }

    @Test
    fun `input uten krav avvises`() {
        val (sak, _) = opprettInMemorySakOgBehandling(søknadsdato = 1 mars 2025, medKrav = false)

        assertThatThrownBy {
            ForutgåendeMedlemskapInformasjonskrav.MedlemsskapInput(sak, emptyList(), emptySet(), null)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `samme registerdata to ganger gir ikke ny endring`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 mars 2025, medKrav = false)
        lagreKrav(behandling, 1 mars 2025 to RelevantKravType.NY_STØNADSPERIODE, 1 januar 2026 to RelevantKravType.MIGRERT_STØNADSPERIODE)
        val kontekst = kontekst(sak.rettighetsperiode, behandling)
        val inntekt = forutgåendeRegisterdata().inntektPerDato.values.flatten()
        val registerdata = forutgåendeRegisterdata().copy(inntektPerDato = mapOf(1 mars 2025 to inntekt, 1 januar 2026 to inntekt))

        informasjonskrav.oppdater(informasjonskrav.klargjør(kontekst), registerdata, kontekst)

        assertThat(informasjonskrav.oppdater(informasjonskrav.klargjør(kontekst), registerdata, kontekst))
            .isEqualTo(Informasjonskrav.Endret.IKKE_ENDRET)
    }

    @Test
    fun `henter inntekt for alle krav første gang, deretter kun siste og nye krav`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 mars 2025, medKrav = false)
        lagreKrav(behandling, 1 mars 2025 to RelevantKravType.NY_STØNADSPERIODE, 1 januar 2026 to RelevantKravType.MIGRERT_STØNADSPERIODE)
        val kontekst = kontekst(sak.rettighetsperiode, behandling)
        val inntekt = forutgåendeRegisterdata().inntektPerDato.values.flatten()

        val første = informasjonskrav.klargjør(kontekst)
        assertThat(første.datoerSomInntektSkalHentesIForholdTil).containsExactlyInAnyOrder(1 mars 2025, 1 januar 2026)
        informasjonskrav.oppdater(
            første,
            forutgåendeRegisterdata().copy(inntektPerDato = mapOf(1 mars 2025 to inntekt, 1 januar 2026 to inntekt)),
            kontekst
        )

        val lagret = InMemoryForutgåendeMedlemskapRepository.hentHvisEksisterer(behandling.id)
        assertThat(lagret?.registerGrunnlag?.inntekterINorgeGrunnlag?.inntekterForKrav?.map { it.relevantDato })
            .containsExactlyInAnyOrder(1 mars 2025, 1 januar 2026)
        // Overlappende måneder fra flere krav gir bare én inntekt i den flate listen
        assertThat(lagret?.registerGrunnlag?.inntekterINorgeGrunnlag?.alleInntekter())
            .hasSize(inntekt.sumOf { it.arbeidsInntektInformasjon.inntektListe.size })

        val andre = informasjonskrav.klargjør(kontekst)
        assertThat(andre.datoerSomInntektSkalHentesIForholdTil).containsExactly(1 januar 2026)

        lagreKrav(
            behandling,
            1 mars 2025 to RelevantKravType.NY_STØNADSPERIODE,
            1 januar 2026 to RelevantKravType.MIGRERT_STØNADSPERIODE,
            1 januar 2027 to RelevantKravType.MIGRERT_STØNADSPERIODE
        )
        val tredje = informasjonskrav.klargjør(kontekst)
        assertThat(tredje.datoerSomInntektSkalHentesIForholdTil).containsExactlyInAnyOrder(1 januar 2027)
    }

    @Test
    fun `inntekt for krav som ikke hentes på nytt beholdes og gir ikke endring`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 mars 2025, medKrav = false)
        lagreKrav(behandling, 1 mars 2025 to RelevantKravType.NY_STØNADSPERIODE, 1 januar 2026 to RelevantKravType.MIGRERT_STØNADSPERIODE)
        val kontekst = kontekst(sak.rettighetsperiode, behandling)
        val inntekt = forutgåendeRegisterdata().inntektPerDato.values.flatten()
        val registerdata = forutgåendeRegisterdata()
        informasjonskrav.oppdater(
            informasjonskrav.klargjør(kontekst),
            registerdata.copy(inntektPerDato = mapOf(1 mars 2025 to inntekt, 1 januar 2026 to inntekt)),
            kontekst
        )

        val resultat = informasjonskrav.oppdater(
            informasjonskrav.klargjør(kontekst),
            registerdata.copy(inntektPerDato = mapOf(1 januar 2026 to inntekt)),
            kontekst
        )

        assertThat(resultat).isEqualTo(Informasjonskrav.Endret.IKKE_ENDRET)
        assertThat(InMemoryForutgåendeMedlemskapRepository.hentHvisEksisterer(behandling.id)?.registerGrunnlag?.inntekterINorgeGrunnlag?.inntekterForKrav?.map { it.relevantDato })
            .containsExactlyInAnyOrder(1 mars 2025, 1 januar 2026)
    }

    private fun kontekst(rettighetsperiode: Periode, behandling: Behandling) = flytKontekstMedPerioder {
        this.behandling = behandling
        this.rettighetsperiode = rettighetsperiode
    }

    private fun lagreKrav(behandling: Behandling, vararg krav: Pair<LocalDate, RelevantKravType>) {
        val kravOgStønadsperioder = krav.map { (dato, type) ->
            val referanse = Kravreferanse.ny()
            RelevantSøknadKrav(
                referanse = referanse,
                journalpostId = JournalpostId(dato.toString()),
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = "Test",
                vurdertIBehandling = behandling.id,
                opprettet = Instant.now(),
                søknadsdato = Søknadsdato(dato, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
                overstyrMuligRettFra = null,
                muligRettFra = dato,
            ) to StønadsperiodeVurdering(
                referanse = referanse,
                opprettet = Instant.now(),
                vurdertIBehandling = behandling.id,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = "Test",
                harHattOrdinærSiste52Uker = type != RelevantKravType.NY_STØNADSPERIODE,
                harGjenværendeKvote = type != RelevantKravType.NY_STØNADSPERIODE,
                relevantKravType = type,
                startDato = dato,
            )
        }
        InMemoryKravRepository.lagre(behandling.id, kravOgStønadsperioder.map { it.first }.toSet())
        InMemoryStønadsperiodeRepository.lagre(behandling.id, kravOgStønadsperioder.map { it.second }.toSet())
    }
}
