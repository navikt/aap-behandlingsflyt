package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.VurderingsPunkt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class StønadsperiodeTidslinjeServiceTest {
    private val service = StønadsperiodeTidslinjeService(inMemoryRepositoryProvider)

    private val t0 = Instant.parse("2025-01-01T10:00:00Z")
    private val t1 = Instant.parse("2025-01-02T10:00:00Z")
    private val t2 = Instant.parse("2025-01-03T10:00:00Z")
    private val t3 = Instant.parse("2025-01-04T10:00:00Z")

    private val førsteStart = LocalDate.of(2025, 1, 1)
    private val andreStart = LocalDate.of(2025, 3, 1)

    @Test
    fun `gjeldende vedtidspunkt dropper krav og stønadsperioder opprettet etter tidspunktet`() {
        val behandlingId = BehandlingId(51_001)
        val første = krav(behandlingId, førsteStart, t0)
        val andre = krav(behandlingId, andreStart, t2)
        lagre(behandlingId, krav = setOf(første, andre), stønadsperioder = setOf(
            stønadsperiode(behandlingId, første, t0),
            stønadsperiode(behandlingId, andre, t2),
        ))

        assertThat(service.gjeldende(behandlingId).segmenter().map { it.verdi.referanse })
            .containsExactly(første.referanse, andre.referanse)
        assertThat(service.gjeldendeVedTidspunkt(behandlingId, t1).segmenter().map { it.verdi.referanse })
            .containsExactly(første.referanse)
    }

    @Test
    fun `stønadsperiode for krav som ikke finnes på tidspunktet regnes som orphan og droppes`() {
        val behandlingId = BehandlingId(51_002)
        val første = krav(behandlingId, førsteStart, t0)
        val andre = krav(behandlingId, andreStart, t2)
        // Stønadsperioden for det andre kravet er opprettet før kravet selv, og skal ikke telle ved t1.
        lagre(behandlingId, krav = setOf(første, andre), stønadsperioder = setOf(
            stønadsperiode(behandlingId, første, t0),
            stønadsperiode(behandlingId, andre, t1),
        ))

        assertThat(service.gjeldendeVedTidspunkt(behandlingId, t1).segmenter().map { it.verdi.referanse })
            .containsExactly(første.referanse)
    }

    @Test
    fun `vedtatt vurdering sammenlignes mot forrige behandling og finner ny stønadsperiode`() {
        val forrige = BehandlingId(51_011)
        val denne = BehandlingId(51_012)
        val første = krav(forrige, førsteStart, t0)
        val andre = krav(denne, andreStart, t2)
        lagre(forrige, setOf(første), setOf(stønadsperiode(forrige, første, t0)))
        lagre(
            denne, setOf(første, andre), setOf(
                stønadsperiode(forrige, første, t0),
                stønadsperiode(denne, andre, t2),
            )
        )

        val nyeFra = nårNy(denne, forrige, VurderingsPunkt(t1, erVedtatt = true), Definisjon.AVKLAR_SYKDOM)

        assertThat(nyeFra).containsExactly(andreStart)
    }

    @Test
    fun `vedtatt vurdering uten nye stønadsperioder gir ingen endring`() {
        val forrige = BehandlingId(51_021)
        val denne = BehandlingId(51_022)
        val første = krav(forrige, førsteStart, t0)
        lagre(forrige, setOf(første), setOf(stønadsperiode(forrige, første, t0)))
        lagre(denne, setOf(første), setOf(stønadsperiode(forrige, første, t0)))

        assertThat(nårNy(denne, forrige, VurderingsPunkt(t1, erVedtatt = true), Definisjon.AVKLAR_SYKDOM)).isEmpty()
    }

    @Test
    fun `vurdering gjort i denne behandlingen sammenlignes mot krav og stønadsperioder på tidspunktet`() {
        val behandlingId = BehandlingId(51_031)
        val første = krav(behandlingId, førsteStart, t0)
        val andre = krav(behandlingId, andreStart, t2)
        lagre(
            behandlingId, setOf(første, andre), setOf(
                stønadsperiode(behandlingId, første, t0),
                stønadsperiode(behandlingId, andre, t2),
            )
        )

        // Vurdert mellom første og andre krav: andre krav har kommet inn etterpå.
        assertThat(nårNy(behandlingId, null, VurderingsPunkt(t1, erVedtatt = false), Definisjon.AVKLAR_SYKDOM))
            .containsExactly(andreStart)
        // Vurdert etter at begge kravene var inne: ingenting er nytt.
        assertThat(nårNy(behandlingId, null, VurderingsPunkt(t3, erVedtatt = false), Definisjon.AVKLAR_SYKDOM))
            .isEmpty()
    }

    @Test
    fun `gjeninntreden gir ikke endring for definisjon som ikke må revurderes etter opphør`() {
        val behandlingId = BehandlingId(51_041)
        val første = krav(behandlingId, førsteStart, t0)
        val andre = krav(behandlingId, andreStart, t2)
        lagre(
            behandlingId, setOf(første, andre), setOf(
                stønadsperiode(behandlingId, første, t0),
                stønadsperiode(behandlingId, andre, t2, RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR),
            )
        )
        val vurdertFør = VurderingsPunkt(t1, erVedtatt = false)

        assertThat(nårNy(behandlingId, null, vurdertFør, Definisjon.AVKLAR_SYKDOM)).containsExactly(andreStart)
        assertThat(nårNy(behandlingId, null, vurdertFør, Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT)).isEmpty()
    }

    @Test
    fun `gjenopptak gir endring bare når stansen var på definisjonens vilkår`() {
        val behandlingId = BehandlingId(51_051)
        val første = krav(behandlingId, førsteStart, t0)
        val andre = krav(behandlingId, andreStart, t2)
        fun stønadsperioderMedStans(årsak: Avslagsårsak) = setOf(
            stønadsperiode(behandlingId, første, t0),
            stønadsperiode(behandlingId, andre, t2, RelevantKravType.GJENOPPTAK_ETTER_STANS(listOf(årsak))),
        )
        val vurdertFør = VurderingsPunkt(t1, erVedtatt = false)

        lagre(behandlingId, setOf(første, andre), stønadsperioderMedStans(Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE))
        assertThat(nårNy(behandlingId, null, vurdertFør, Definisjon.AVKLAR_SYKDOM)).containsExactly(andreStart)

        lagre(behandlingId, setOf(første, andre), stønadsperioderMedStans(Avslagsårsak.IKKE_BEHOV_FOR_OPPFOLGING))
        assertThat(nårNy(behandlingId, null, vurdertFør, Definisjon.AVKLAR_SYKDOM)).isEmpty()
    }

    @Test
    fun `manglende krav eller stønadsperiode gir ingen endring`() {
        val behandlingId = BehandlingId(51_061)

        assertThat(nårNy(behandlingId, null, VurderingsPunkt(t1, erVedtatt = false), Definisjon.AVKLAR_SYKDOM))
            .isEmpty()
    }

    @Test
    fun `vedtatt vurdering uten forrige behandling er en utviklerfeil`() {
        assertThatThrownBy {
            service.nårNyStønadsperiodeSidenVurdering(
                BehandlingId(51_071), null, VurderingsPunkt(t1, erVedtatt = true), Definisjon.AVKLAR_SYKDOM
            )
        }.isInstanceOf(IllegalStateException::class.java).hasMessageContaining("[Utviklerfeil]")
    }

    /** Fom-datoene til segmentene som krever ny vurdering. */
    private fun nårNy(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?,
        vurdering: VurderingsPunkt,
        definisjon: Definisjon,
    ): List<LocalDate> {
        val tidslinje: Tidslinje<Boolean> =
            service.nårNyStønadsperiodeSidenVurdering(behandlingId, forrigeBehandlingId, vurdering, definisjon)
        return tidslinje.segmenter().filter { it.verdi }.map { it.periode.fom }
    }

    private fun lagre(
        behandlingId: BehandlingId,
        krav: Set<RelevantSøknadKrav>,
        stønadsperioder: Set<StønadsperiodeVurdering>,
    ) {
        InMemoryKravRepository.lagre(behandlingId, krav)
        InMemoryStønadsperiodeRepository.lagre(behandlingId, stønadsperioder)
    }

    private fun krav(behandlingId: BehandlingId, muligRettFra: LocalDate, opprettet: Instant) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = JournalpostId(muligRettFra.toString()),
        vurdertAv = SYSTEMBRUKER,
        begrunnelse = "Krav for test",
        vurdertIBehandling = behandlingId,
        opprettet = opprettet,
        søknadsdato = Søknadsdato(muligRettFra, SøknadsdatoÅrsak.SøknadMottatt, "Søknad mottatt"),
        overstyrMuligRettFra = null,
        muligRettFra = muligRettFra,
    )

    private fun stønadsperiode(
        behandlingId: BehandlingId,
        krav: RelevantSøknadKrav,
        opprettet: Instant,
        type: RelevantKravType = RelevantKravType.NY_STØNADSPERIODE,
    ): StønadsperiodeVurdering {
        val gjenopptakEllerGjeninntreden =
            type is RelevantKravType.GJENOPPTAK_ETTER_STANS || type == RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR
        return StønadsperiodeVurdering(
            referanse = krav.referanse,
            opprettet = opprettet,
            vurdertIBehandling = behandlingId,
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Stønadsperiode for test",
            harHattOrdinærSiste52Uker = gjenopptakEllerGjeninntreden,
            harGjenværendeKvote = gjenopptakEllerGjeninntreden,
            relevantKravType = type,
            startDato = krav.muligRettFra,
        )
    }
}
