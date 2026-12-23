package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.BeregnForutgåendeDelvurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerSporingGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeDelvurderingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySporingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVilkårsresultatRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
import no.nav.aap.komponenter.json.DefaultJsonMapper
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

@Fakes
class VurderForutgåendeMedlemskapStegDelvurderingerTest {
    private val steg = VurderForutgåendeMedlemskapSteg(inMemoryRepositoryProvider, testGatewayProvider())
    private val repository = InMemoryForutgåendeDelvurderingRepository

    private val dato1 = 1 januar 2024
    private val dato2 = 1 januar 2025
    private val dato3 = 1 januar 2026

    @Test
    fun `lagrer delvurdering for ny stønadsperiode, gjeninntreden og migrert stønadsperiode og sporer beregningen`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = dato1)
        gjørPotensieltOppfyltRettighetstype(behandling, sak.rettighetsperiode)
        stønadsperioder(
            behandling,
            dato1 to RelevantKravType.NY_STØNADSPERIODE,
            dato2 to RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR,
            dato3 to RelevantKravType.MIGRERT_STØNADSPERIODE,
        )
        val kontekst = kontekst(sak.rettighetsperiode, behandling)

        steg.utfør(kontekst)

        val lagret = repository.hentAlle(behandling.id)
        assertThat(lagret.map { it.relevantDato }).containsExactly(dato1, dato2, dato3)
        assertThat(lagret.map { it.vurdertIBehandling }).containsOnly(behandling.id)

        val sporing = InMemorySporingRepository.hent(behandling.id, BeregnForutgåendeDelvurderinger.sporingsnøkkel)
        assertThat(sporing).isNotNull
        val sporetGrunnlag = DefaultJsonMapper.fromJson<ForutgåendeDelvurderingerSporingGrunnlag>(
            sporing!!.grunnlag.toString()
        )
        assertThat(sporetGrunnlag.relevanteDatoer).containsExactly(dato1, dato2, dato3)
        assertThat(BeregnForutgåendeDelvurderinger.kjørMedSporing(sporetGrunnlag)).isEqualTo(lagret)
    }

    @Test
    fun `gjentatt kjøring bevarer de lagrede delvurderingene`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = dato1)
        gjørPotensieltOppfyltRettighetstype(behandling, sak.rettighetsperiode)
        stønadsperioder(behandling, dato1 to RelevantKravType.NY_STØNADSPERIODE)
        val kontekst = kontekst(sak.rettighetsperiode, behandling)

        steg.utfør(kontekst)
        val førsteResultat = repository.hentAlle(behandling.id)

        steg.utfør(kontekst)

        assertThat(repository.hentAlle(behandling.id)).isEqualTo(førsteResultat)
    }

    @Test
    fun `krever minst én relevant dato`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = dato1)
        gjørPotensieltOppfyltRettighetstype(behandling, sak.rettighetsperiode)
        stønadsperioder(behandling, dato1 to RelevantKravType.AVSLAG)

        assertThatThrownBy { steg.utfør(kontekst(sak.rettighetsperiode, behandling)) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("Må ha minst ett relevant krav")
    }

    private fun kontekst(rettighetsperiode: Periode, behandling: Behandling) = flytKontekstMedPerioder {
        this.behandling = behandling
        this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
        this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.MOTTATT_SØKNAD)
        this.rettighetsperiode = rettighetsperiode
    }

    private fun gjørPotensieltOppfyltRettighetstype(behandling: Behandling, rettighetsperiode: Periode) {
        val vilkårsresultat = InMemoryVilkårsresultatRepository.hent(behandling.id)
        vilkårsresultat.leggTilHvisIkkeEksisterer(Vilkårtype.OVERGANGUFØREVILKÅRET).leggTilVurderinger(
            tidslinjeOf(
                rettighetsperiode to Vilkårsvurdering(
                    utfall = Utfall.OPPFYLT,
                    manuellVurdering = true,
                    begrunnelse = null,
                    faktagrunnlag = null,
                )
            )
        )
        InMemoryVilkårsresultatRepository.lagre(behandling.id, vilkårsresultat)
    }

    private fun stønadsperioder(behandling: Behandling, vararg perioder: Pair<LocalDate, RelevantKravType>) {
        val kravOgStønadsperioder = perioder.map { (startDato, type) ->
            val referanse = Kravreferanse.ny()
            val krav = RelevantSøknadKrav(
                referanse = referanse,
                journalpostId = JournalpostId(startDato.toString()),
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = "Test",
                vurdertIBehandling = behandling.id,
                opprettet = Instant.now(),
                søknadsdato = Søknadsdato(startDato, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
                overstyrMuligRettFra = null,
                muligRettFra = startDato,
            )
            val gjeninntreden = type == RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR
            krav to StønadsperiodeVurdering(
                referanse = referanse,
                opprettet = Instant.now(),
                vurdertIBehandling = behandling.id,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = "Test",
                harHattOrdinærSiste52Uker = gjeninntreden,
                harGjenværendeKvote = gjeninntreden,
                relevantKravType = type,
                startDato = startDato,
            )
        }
        InMemoryKravRepository.lagre(behandling.id, kravOgStønadsperioder.map { it.first }.toSet())
        InMemoryStønadsperiodeRepository.lagre(
            behandling.id,
            kravOgStønadsperioder.map { it.second }.toSet()
        )
    }
}
