package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.VurderingsPunkt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgRevurdering
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class AvklaringsbehovServiceKravendringTest {
    private val service = AvklaringsbehovService(
        inMemoryRepositoryProvider,
        createGatewayProvider { register<AlleAvskruddUnleash>() }
    )
    private val saksbehandler = Bruker("Z00000")

    @Test
    fun `gjenåpner løst behov når vedtatt vurdering er eldre enn en ny stønadsperiode`() {
        val revurdering = revurderingMedLøstBehov(Definisjon.AVKLAR_SYKDOM, VurderingsPunkt(Instant.now(), erVedtatt = true))

        leggTilNyttKrav(revurdering, Instant.now().plusSeconds(10))
        oppdater(revurdering, Definisjon.AVKLAR_SYKDOM, VurderingsPunkt(Instant.now(), erVedtatt = true))

        assertThat(status(revurdering, Definisjon.AVKLAR_SYKDOM)).isEqualTo(Status.OPPRETTET)
    }

    @Test
    fun `gjenåpner ikke løst behov når det ikke er kommet ny stønadsperiode`() {
        val vurdering = VurderingsPunkt(Instant.now(), erVedtatt = true)
        val revurdering = revurderingMedLøstBehov(Definisjon.AVKLAR_SYKDOM, vurdering)

        oppdater(revurdering, Definisjon.AVKLAR_SYKDOM, vurdering)

        assertThat(status(revurdering, Definisjon.AVKLAR_SYKDOM)).isEqualTo(Status.AVSLUTTET)
    }

    @Test
    fun `vurdering gjort i denne behandlingen gjenåpnes bare av krav som kom etter vurderingen`() {
        val vurdertTidspunkt = Instant.now()
        val kravOpprettet = vurdertTidspunkt.plusSeconds(10)

        val revurdering = revurderingMedLøstBehov(
            Definisjon.AVKLAR_SYKDOM, VurderingsPunkt(vurdertTidspunkt, erVedtatt = false)
        )
        leggTilNyttKrav(revurdering, kravOpprettet)

        // Vurdert etter at kravet kom inn: ingen endring.
        oppdater(
            revurdering, Definisjon.AVKLAR_SYKDOM, VurderingsPunkt(kravOpprettet.plusSeconds(1), erVedtatt = false)
        )
        assertThat(status(revurdering, Definisjon.AVKLAR_SYKDOM)).isEqualTo(Status.AVSLUTTET)

        // Vurdert før kravet kom inn: kravet er nytt siden vurderingen.
        oppdater(revurdering, Definisjon.AVKLAR_SYKDOM, VurderingsPunkt(vurdertTidspunkt, erVedtatt = false))
        assertThat(status(revurdering, Definisjon.AVKLAR_SYKDOM)).isEqualTo(Status.OPPRETTET)
    }

    @Test
    fun `gjenåpner ikke når vurderingstidspunktet er ukjent`() {
        val revurdering = revurderingMedLøstBehov(Definisjon.AVKLAR_SYKDOM, VurderingsPunkt(Instant.now(), true))
        leggTilNyttKrav(revurdering, Instant.now().plusSeconds(10))

        oppdater(revurdering, Definisjon.AVKLAR_SYKDOM, vurdering = null)

        assertThat(status(revurdering, Definisjon.AVKLAR_SYKDOM)).isEqualTo(Status.AVSLUTTET)
    }

    @Test
    fun `oppretter ikke behov bare fordi det er kommet ny stønadsperiode`() {
        val (_, _, revurdering) = opprettInMemorySakOgRevurdering()
        leggTilNyttKrav(revurdering, Instant.now().plusSeconds(10))

        service.oppdaterAvklaringsbehovMedKravendring(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            behov = { AvklaringsbehovService.Behov.INGEN_BEHOV },
            erTilstrekkeligVurdert = { true },
            tilbakestillGrunnlag = {},
            gjeldendeVurdering = { VurderingsPunkt(Instant.now(), erVedtatt = true) },
            kontekst = kontekst(revurdering),
        )

        assertThat(
            InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(revurdering.id)
                .hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)
        ).isNull()
    }

    @Test
    fun `gjeninntreden gjenåpner ikke definisjon som ikke må revurderes etter opphør`() {
        val vurdering = VurderingsPunkt(Instant.now(), erVedtatt = true)
        val revurdering = revurderingMedLøstBehov(Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT, vurdering)
        leggTilNyttKrav(revurdering, Instant.now().plusSeconds(10), RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR)

        oppdater(revurdering, Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT, vurdering)

        assertThat(status(revurdering, Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT)).isEqualTo(Status.AVSLUTTET)
    }

    @Test
    fun `gjeninntreden gjenåpner definisjon som må revurderes etter opphør`() {
        val vurdering = VurderingsPunkt(Instant.now(), erVedtatt = true)
        val revurdering = revurderingMedLøstBehov(Definisjon.AVKLAR_SYKDOM, vurdering)
        leggTilNyttKrav(revurdering, Instant.now().plusSeconds(10), RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR)

        oppdater(revurdering, Definisjon.AVKLAR_SYKDOM, vurdering)

        assertThat(status(revurdering, Definisjon.AVKLAR_SYKDOM)).isEqualTo(Status.OPPRETTET)
    }

    private fun revurderingMedLøstBehov(definisjon: Definisjon, vurdering: VurderingsPunkt): Behandling {
        val (_, _, revurdering) = opprettInMemorySakOgRevurdering()
        oppdater(revurdering, definisjon, vurdering)
        val avklaringsbehovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(revurdering.id)
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(definisjon)!!.status()).isEqualTo(Status.OPPRETTET)
        avklaringsbehovene.løsAvklaringsbehov(definisjon, "en løsning", saksbehandler)
        assertThat(status(revurdering, definisjon)).isEqualTo(Status.AVSLUTTET)
        return revurdering
    }

    private fun oppdater(revurdering: Behandling, definisjon: Definisjon, vurdering: VurderingsPunkt?) {
        service.oppdaterAvklaringsbehovMedKravendring(
            definisjon = definisjon,
            behov = { AvklaringsbehovService.Behov.PÅKREVD },
            erTilstrekkeligVurdert = { true },
            tilbakestillGrunnlag = {},
            gjeldendeVurdering = { vurdering },
            kontekst = kontekst(revurdering),
        )
    }

    private fun status(revurdering: Behandling, definisjon: Definisjon): Status =
        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(revurdering.id)
            .hentBehovForDefinisjon(definisjon)!!.status()

    private fun kontekst(revurdering: Behandling): FlytKontekstMedPerioder = flytKontekstMedPerioder {
        this.behandling = revurdering
        this.vurderingsbehovRelevanteForSteg = emptySet()
    }

    /** Legger et nytt krav med tilhørende stønadsperiode til behandlingen, slik en ny søknad ville gjort. */
    private fun leggTilNyttKrav(
        behandling: Behandling,
        opprettet: Instant,
        type: RelevantKravType = RelevantKravType.NY_STØNADSPERIODE,
    ) {
        val startDato = LocalDate.now().plusMonths(1)
        val krav = RelevantSøknadKrav(
            referanse = Kravreferanse.ny(),
            journalpostId = JournalpostId("JP-ny-$startDato"),
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Nytt krav",
            vurdertIBehandling = behandling.id,
            opprettet = opprettet,
            søknadsdato = Søknadsdato(startDato, SøknadsdatoÅrsak.SøknadMottatt, "Søknad mottatt"),
            overstyrMuligRettFra = null,
            muligRettFra = startDato,
        )
        val gjeninntredenEllerGjenopptak = type != RelevantKravType.NY_STØNADSPERIODE
        val stønadsperiode = StønadsperiodeVurdering(
            referanse = krav.referanse,
            opprettet = opprettet,
            vurdertIBehandling = behandling.id,
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Ny stønadsperiode",
            harHattOrdinærSiste52Uker = gjeninntredenEllerGjenopptak,
            harGjenværendeKvote = gjeninntredenEllerGjenopptak,
            relevantKravType = type,
            startDato = startDato,
        )

        InMemoryKravRepository.lagre(behandling.id, InMemoryKravRepository.hent(behandling.id).vurderinger + krav)
        InMemoryStønadsperiodeRepository.lagre(
            behandling.id,
            InMemoryStønadsperiodeRepository.hentHvisEksisterer(behandling.id)!!.vurderinger + stønadsperiode
        )
    }
}
