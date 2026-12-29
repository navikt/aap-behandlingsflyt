package no.nav.aap.behandlingsflyt.behandling.vedtakslengde

import io.mockk.every
import io.mockk.mockk
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.VirkningstidspunktService
import no.nav.aap.behandlingsflyt.behandling.underveis.RettighetstypeService
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.GjeldendeStansEllerOpphør
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.Opphør
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.StansOpphørGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.StansOpphørRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager.Companion.plussEtÅrMedHverdager
import no.nav.aap.behandlingsflyt.test.august
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.fixedClock
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVedtakslengdeRepository
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juli
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.behandlingsflyt.test.november
import no.nav.aap.behandlingsflyt.test.september
import no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering.VedtakslengdeBeslutningerPåskrudd
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.api.util.RestoreSystemProperties
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong

// Unike id-er siden InMemoryVedtakslengdeRepository er delt i hele JVM-en
private val idTeller = AtomicLong(9_100_000L)
private fun nesteId() = idTeller.incrementAndGet()

@RestoreSystemProperties
class VedtakslengdeServiceTest {

    @BeforeEach
    fun setup() {
        System.setProperty("NAIS_CLUSTER_NAME", "LOCAL")
    }

    private val forrigeBehandlingId = BehandlingId(1L)
    private val behandlingId = BehandlingId(2L)
    private val dagensDato = 1 mars 2026
    private val clock = fixedClock(dagensDato)

    private val vedtakslengdeRepository = mockk<VedtakslengdeRepository>()
    private val underveisRepository = mockk<UnderveisRepository>()
    private val vilkårsresultatRepository = mockk<VilkårsresultatRepository>()
    private val rettighetstypeService = mockk<RettighetstypeService>()
    private val stansOpphørRepository = mockk<StansOpphørRepository>()

    @Test
    fun `returnerer IngenFremtidigBistandsbehovRettighet når det ikke finnes fremtidige perioder med rettighet`() {
        val vedtattSluttdato = 1 desember 2025

        setupForrigeBehandling(vedtattSluttdato)
        setupRettighetstypeTidslinje(emptyList())

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isEqualTo(VedtakslengdeUtvidelse.IngenFremtidigBistandsbehovRettighet)
    }

    @Test
    fun `returnerer IngenFremtidigBistandsbehovRettighet når rettighetstyper kun inneholder ikke-bistandsbehov typer`() {
        val vedtattSluttdato = 1 desember 2025

        setupForrigeBehandling(vedtattSluttdato)
        // SYKEPENGEERSTATNING er ikke BISTANDSBEHOV
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(1 januar 2026, 1 juni 2027), RettighetsType.SYKEPENGEERSTATNING))
        )

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isEqualTo(VedtakslengdeUtvidelse.IngenFremtidigBistandsbehovRettighet)
    }

    @Test
    fun `returnerer Automatisk med ett helt år når sammenhengende bistandsbehov rettighet er over ett år frem`() {
        val vedtattSluttdato = 1 desember 2025

        setupForrigeBehandling(vedtattSluttdato)
        // BISTANDSBEHOV langt frem i tid
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(1 januar 2025, Tid.MAKS), RettighetsType.BISTANDSBEHOV))
        )

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        val automatisk = resultat as VedtakslengdeUtvidelse.Automatisk
        assertThat(automatisk.forrigeSluttdato).isEqualTo(vedtattSluttdato)
        assertThat(automatisk.nySluttdato).isAfter(vedtattSluttdato)
        assertThat(automatisk.avslagsårsaker).isEmpty()
    }

    @Test
    fun `returnerer Manuell når det finnes flere ikke-sammenhengende bistandsbehov rettighetsperioder`() {
        val vedtattSluttdato = 1 desember 2025

        setupForrigeBehandling(vedtattSluttdato)
        // To separate perioder med bistandsbehov rettighet
        setupRettighetstypeTidslinje(
            listOf(
                Segment(Periode(2 desember 2025, 1 mars 2026), RettighetsType.BISTANDSBEHOV),
                Segment(Periode(2 mars 2026, 1 juni 2026), RettighetsType.SYKEPENGEERSTATNING),
                Segment(Periode(2 juni 2026, 1 desember 2026), RettighetsType.BISTANDSBEHOV),
            )
        )

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Manuell::class.java)
        val manuell = resultat as VedtakslengdeUtvidelse.Manuell
        assertThat(manuell.forrigeSluttdato).isEqualTo(vedtattSluttdato)
        assertThat(manuell.avslagsårsaker).isEmpty()
    }

    @Test
    fun `returnerer Automatisk når sammenhengende bistandsbehov rettighet er under ett år med gyldig avslagsårsak`() {
        val vedtattSluttdato = 1 desember 2025
        val bistandsbehovRettighetTom = 1 juni 2026

        setupForrigeBehandling(vedtattSluttdato)
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(1 januar 2025, bistandsbehovRettighetTom), RettighetsType.BISTANDSBEHOV))
        )
        setupStansOpphør(behandlingId, bistandsbehovRettighetTom.plusDays(1), setOf(Avslagsårsak.BRUKER_OVER_67))

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        val automatisk = resultat as VedtakslengdeUtvidelse.Automatisk
        assertThat(automatisk.forrigeSluttdato).isEqualTo(vedtattSluttdato)
        assertThat(automatisk.nySluttdato).isEqualTo(bistandsbehovRettighetTom)
        assertThat(automatisk.avslagsårsaker).containsExactly(Avslagsårsak.BRUKER_OVER_67)
    }

    @Test
    fun `returnerer Manuell når sammenhengende bistandsbehov rettighet er under ett år med ugyldig avslagsårsak`() {
        val vedtattSluttdato = 1 desember 2025
        val bistandsbehovRettighetTom = 1 juni 2026

        setupForrigeBehandling(vedtattSluttdato)
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(1 januar 2025, bistandsbehovRettighetTom), RettighetsType.BISTANDSBEHOV))
        )
        // IKKE_BEHOV_FOR_OPPFOLGING er ikke blant de gyldige automatiske avslagsårsakene
        setupStansOpphør(behandlingId, bistandsbehovRettighetTom.plusDays(1), setOf(Avslagsårsak.IKKE_BEHOV_FOR_OPPFOLGING))

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Manuell::class.java)
        val manuell = resultat as VedtakslengdeUtvidelse.Manuell
        assertThat(manuell.avslagsårsaker).containsExactly(Avslagsårsak.IKKE_BEHOV_FOR_OPPFOLGING)
    }

    @Test
    fun `returnerer Manuell når sammenhengende bistandsbehov rettighet er under ett år uten avslagsårsaker`() {
        val vedtattSluttdato = 1 desember 2025
        val bistandsbehovRettighetTom = 1 juni 2026

        setupForrigeBehandling(vedtattSluttdato)
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(1 januar 2025, bistandsbehovRettighetTom), RettighetsType.BISTANDSBEHOV))
        )
        every { stansOpphørRepository.hentHvisEksisterer(behandlingId) } returns null

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Manuell::class.java)
        val manuell = resultat as VedtakslengdeUtvidelse.Manuell
        assertThat(manuell.avslagsårsaker).isEmpty()
    }

    @Test
    fun `bruker ANDRE_ÅR som utvidelse når forrige vedtakslengde hadde FØRSTE_ÅR`() {
        val vedtattSluttdato = 1 desember 2025

        setupForrigeBehandlingMedVedtakslengde(vedtattSluttdato, ÅrMedHverdager.FØRSTE_ÅR)
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(1 januar 2025, Tid.MAKS), RettighetsType.BISTANDSBEHOV))
        )

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        val automatisk = resultat as VedtakslengdeUtvidelse.Automatisk
        // ANDRE_ÅR har 261 hverdager, ny sluttdato er vedtattSluttdato + 261 hverdager
        assertThat(automatisk.nySluttdato).isEqualTo(vedtattSluttdato.plussHverdager(261))
    }

    @Test
    fun `bruker TREDJE_ÅR som utvidelse når forrige vedtakslengde hadde ANDRE_ÅR`() {
        val vedtattSluttdato = 1 desember 2025

        setupForrigeBehandlingMedVedtakslengde(vedtattSluttdato, ÅrMedHverdager.ANDRE_ÅR)
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(1 januar 2025, Tid.MAKS), RettighetsType.BISTANDSBEHOV))
        )

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        val automatisk = resultat as VedtakslengdeUtvidelse.Automatisk
        // TREDJE_ÅR har 262 hverdager
        assertThat(automatisk.nySluttdato).isEqualTo(vedtattSluttdato.plussHverdager(262))
    }

    @Test
    fun `bruker vedtakslengdevurdering sluttdato når den er senere enn underveisperiode sluttdato`() {
        val underveisSluttdato = 1 desember 2025
        val vedtakslengdeSluttdato = 15 desember 2025

        every { vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId) } returns VedtakslengdeGrunnlag(
            listOf(vedtakslengdeVurdering(vedtakslengdeSluttdato))
        )
        every { underveisRepository.hentHvisEksisterer(forrigeBehandlingId) } returns UnderveisGrunnlag(
            id = 1L,
            perioder = listOf(mockk { every { periode } returns Periode(1 januar 2025, underveisSluttdato) })
        )
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(1 januar 2025, Tid.MAKS), RettighetsType.BISTANDSBEHOV))
        )

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        val automatisk = resultat as VedtakslengdeUtvidelse.Automatisk
        assertThat(automatisk.forrigeSluttdato).isEqualTo(vedtakslengdeSluttdato)
    }

    @Test
    fun `returnerer Manuell når sammenhengende bistandsbehov rettighet ikke starter fra fraDato`() {
        val vedtattSluttdato = 1 desember 2025

        setupForrigeBehandling(vedtattSluttdato)
        setupRettighetstypeTidslinje(
            listOf(
                Segment(Periode(1 januar 2025, 1 desember 2025), RettighetsType.BISTANDSBEHOV),
                Segment(Periode(1 januar 2026, Tid.MAKS), RettighetsType.BISTANDSBEHOV)
            )
        )

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isInstanceOf(VedtakslengdeUtvidelse.Manuell::class.java)
        val manuell = resultat as VedtakslengdeUtvidelse.Manuell
        assertThat(manuell.forrigeSluttdato).isEqualTo(vedtattSluttdato)
    }

    @Test
    fun `returnerer IngenFremtidigBistandsbehovRettighet med ARBEIDSSØKER som har null kvote`() {
        val vedtattSluttdato = 1 desember 2025

        setupForrigeBehandling(vedtattSluttdato)
        // ARBEIDSSØKER er ikke BISTANDSBEHOV, filtreres bort
        setupRettighetstypeTidslinje(
            listOf(Segment(Periode(2 desember 2025, Tid.MAKS), RettighetsType.ARBEIDSSØKER))
        )

        val resultat = vedtakslengdeService().hentNesteVedtakslengdeUtvidelse(
            behandlingId = behandlingId,
            forrigeBehandlingId = forrigeBehandlingId
        )

        assertThat(resultat).isEqualTo(VedtakslengdeUtvidelse.IngenFremtidigBistandsbehovRettighet)
    }

    @Nested
    inner class LagreAutomatiskVedtakslengde {
        private val virkningstidspunkt = 1 januar 2026
        private val rettighetsperiode = Periode(virkningstidspunkt, Tid.MAKS)
        private val forrigeId = BehandlingId(nesteId())
        private val nåværendeId = BehandlingId(nesteId())

        @Test
        fun `revurdering utvider ikke vedtakslengde ved bistandsbehov når vedtatt sluttdato er kortere enn ett år`() {
            val migrertSluttdato = 31 august 2026
            settOppForrigeVedtak(migrertSluttdato)
            settOppRettighetstyper(
                Segment(Periode(virkningstidspunkt, Tid.MAKS), RettighetsType.BISTANDSBEHOV)
            )

            val sluttdato = lagreAutomatisk(forrigeId)

            assertThat(sluttdato).isEqualTo(migrertSluttdato)
            assertThat(InMemoryVedtakslengdeRepository.hentHvisEksisterer(nåværendeId)?.vurderinger)
                .extracting<LocalDate> { it.sluttdato }
                .containsExactly(migrertSluttdato)
        }

        @Test
        fun `revurdering utvider vedtakslengde ved overgang til sykepengeerstatning som varer forbi vedtatt sluttdato`() {
            val vedtattSluttdato = 31 desember 2026
            val sykepengeerstatningTom = 28 februar 2027
            settOppForrigeVedtak(vedtattSluttdato)
            settOppRettighetstyper(
                Segment(Periode(virkningstidspunkt, 31 august 2026), RettighetsType.BISTANDSBEHOV),
                Segment(Periode(1 september 2026, sykepengeerstatningTom), RettighetsType.SYKEPENGEERSTATNING),
            )

            val sluttdato = lagreAutomatisk(forrigeId)

            assertThat(sluttdato).isEqualTo(sykepengeerstatningTom)
            val gjeldende = InMemoryVedtakslengdeRepository.hentHvisEksisterer(nåværendeId)?.gjeldendeVurdering()
            assertThat(gjeldende?.sluttdato).isEqualTo(sykepengeerstatningTom)
            assertThat(gjeldende?.vurdertIBehandling).isEqualTo(nåværendeId)
        }

        @Test
        fun `revurdering utvider ikke vedtakslengde når unntaksrettighet slutter før vedtatt sluttdato`() {
            val vedtattSluttdato = 31 august 2026
            settOppForrigeVedtak(vedtattSluttdato)
            settOppRettighetstyper(
                Segment(Periode(virkningstidspunkt, 30 juni 2026), RettighetsType.STUDENT),
                Segment(Periode(1 juli 2026, Tid.MAKS), RettighetsType.BISTANDSBEHOV),
            )

            val sluttdato = lagreAutomatisk(forrigeId)

            assertThat(sluttdato).isEqualTo(vedtattSluttdato)
        }

        @Test
        fun `førstegangsbehandling setter sluttdato ett år frem ved bistandsbehov`() {
            settOppRettighetstyper(
                Segment(Periode(virkningstidspunkt, Tid.MAKS), RettighetsType.BISTANDSBEHOV)
            )

            val sluttdato = lagreAutomatisk(forrigeBehandlingId = null)

            assertThat(sluttdato).isEqualTo(virkningstidspunkt.plussEtÅrMedHverdager(ÅrMedHverdager.FØRSTE_ÅR))
        }

        @Test
        fun `fjerner automatisk vurdering fra behandlingen når sluttdato ikke lenger utvides`() {
            val vedtattSluttdato = 31 august 2026
            settOppForrigeVedtak(vedtattSluttdato)
            leggTilVurderingIBehandlingen(31 desember 2026, SYSTEMBRUKER)
            settOppRettighetstyper(
                Segment(Periode(virkningstidspunkt, Tid.MAKS), RettighetsType.BISTANDSBEHOV)
            )

            val sluttdato = lagreAutomatisk(forrigeId)

            assertThat(sluttdato).isEqualTo(vedtattSluttdato)
            val grunnlag = InMemoryVedtakslengdeRepository.hentHvisEksisterer(nåværendeId)!!
            assertThat(grunnlag.vurderinger.filter { it.vurdertIBehandling == nåværendeId }).isEmpty()
            assertThat(grunnlag.gjeldendeVurdering()?.sluttdato).isEqualTo(vedtattSluttdato)
        }

        @Test
        fun `beholder manuell vurdering fra behandlingen når automatisk vurdering fjernes`() {
            val vedtattSluttdato = 31 august 2026
            val manuellSluttdato = 30 november 2026
            settOppForrigeVedtak(vedtattSluttdato)
            leggTilVurderingIBehandlingen(31 desember 2026, SYSTEMBRUKER)
            leggTilVurderingIBehandlingen(manuellSluttdato, Bruker("Z123456"))
            settOppRettighetstyper(
                Segment(Periode(virkningstidspunkt, Tid.MAKS), RettighetsType.BISTANDSBEHOV)
            )

            lagreAutomatisk(forrigeId)

            val grunnlag = InMemoryVedtakslengdeRepository.hentHvisEksisterer(nåværendeId)!!
            assertThat(grunnlag.vurderinger.filter { it.vurdertIBehandling == nåværendeId })
                .singleElement()
                .matches { it.vurdertManuelt && it.sluttdato == manuellSluttdato }
            assertThat(grunnlag.gjeldendeVurdering()?.sluttdato).isEqualTo(manuellSluttdato)
        }

        private fun leggTilVurderingIBehandlingen(sluttdato: LocalDate, vurdertAv: Bruker) {
            val eksisterende = InMemoryVedtakslengdeRepository.hentHvisEksisterer(nåværendeId)?.vurderinger.orEmpty()
            val vurdering = vedtakslengdeVurdering(sluttdato).copy(
                vurdertAv = vurdertAv,
                vurdertIBehandling = nåværendeId,
                opprettet = Instant.now(clock).minusSeconds(30),
            )
            InMemoryVedtakslengdeRepository.lagre(nåværendeId, eksisterende + vurdering)
        }

        private fun settOppForrigeVedtak(sluttdato: LocalDate) {
            val vurdering = vedtakslengdeVurdering(sluttdato).copy(
                vurdertIBehandling = forrigeId,
                opprettet = Instant.now(clock).minusSeconds(60),
            )
            InMemoryVedtakslengdeRepository.lagre(forrigeId, listOf(vurdering))
            InMemoryVedtakslengdeRepository.kopier(forrigeId, nåværendeId)
            every { underveisRepository.hentHvisEksisterer(forrigeId) } returns UnderveisGrunnlag(
                id = 1L,
                perioder = listOf(mockk { every { periode } returns Periode(virkningstidspunkt, sluttdato) })
            )
        }

        private fun settOppRettighetstyper(vararg segmenter: Segment<RettighetsType>) {
            every { rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(nåværendeId) } returns
                    Tidslinje(segmenter.toList())
        }

        private fun lagreAutomatisk(forrigeBehandlingId: BehandlingId?): LocalDate {
            val virkningstidspunktService = mockk<VirkningstidspunktService> {
                every { finnVirkningstidspunkt(nåværendeId) } returns virkningstidspunkt
            }
            val service = VedtakslengdeService(
                vedtakslengdeRepository = InMemoryVedtakslengdeRepository,
                underveisRepository = underveisRepository,
                rettighetstypeService = rettighetstypeService,
                stansOpphørRepository = stansOpphørRepository,
                clock = clock,
                virkningstidspunktService = virkningstidspunktService,
                unleashGateway = AlleAvskruddUnleash,
            )
            return service.lagreAutomatiskVedtakslengde(nåværendeId, forrigeBehandlingId, rettighetsperiode)
        }
    }

    @Nested
    inner class OvergangFraUnntakTilBistandsbehov {

        @ParameterizedTest
        @EnumSource(RettighetsType::class, names = ["SYKEPENGEERSTATNING", "STUDENT", "VURDERES_FOR_UFØRETRYGD", "ARBEIDSSØKER"])
        fun `gir true når siste rettighet går fra unntak til bistandsbehov`(unntak: RettighetsType) {
            settOppSisteRettighet(forrigeBehandlingId, Segment(Periode(1 januar 2025, 31 desember 2025), unntak))
            settOppSisteRettighet(
                behandlingId,
                Segment(Periode(1 januar 2025, 31 desember 2025), unntak),
                Segment(Periode(1 januar 2026, 31 desember 2026), RettighetsType.BISTANDSBEHOV),
            )

            assertThat(vedtakslengdeService().harOvergangFraUnntakTilBistandsbehov(behandlingId, forrigeBehandlingId))
                .isTrue()
        }

        @Test
        fun `gir false når siste rettighet er bistandsbehov i begge behandlinger`() {
            settOppSisteRettighet(
                forrigeBehandlingId,
                Segment(Periode(1 januar 2025, 31 desember 2025), RettighetsType.BISTANDSBEHOV)
            )
            settOppSisteRettighet(
                behandlingId,
                Segment(Periode(1 januar 2025, 31 desember 2026), RettighetsType.BISTANDSBEHOV)
            )

            assertThat(vedtakslengdeService().harOvergangFraUnntakTilBistandsbehov(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når siste rettighet er samme unntak i begge behandlinger`() {
            settOppSisteRettighet(
                forrigeBehandlingId,
                Segment(Periode(1 januar 2025, 31 desember 2025), RettighetsType.STUDENT)
            )
            settOppSisteRettighet(
                behandlingId,
                Segment(Periode(1 januar 2025, 31 desember 2026), RettighetsType.STUDENT)
            )

            assertThat(vedtakslengdeService().harOvergangFraUnntakTilBistandsbehov(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når siste rettighet går fra bistandsbehov til unntak`() {
            settOppSisteRettighet(
                forrigeBehandlingId,
                Segment(Periode(1 januar 2025, 31 desember 2025), RettighetsType.BISTANDSBEHOV)
            )
            settOppSisteRettighet(
                behandlingId,
                Segment(Periode(1 januar 2025, 31 desember 2025), RettighetsType.BISTANDSBEHOV),
                Segment(Periode(1 januar 2026, 31 desember 2026), RettighetsType.SYKEPENGEERSTATNING),
            )

            assertThat(vedtakslengdeService().harOvergangFraUnntakTilBistandsbehov(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når forrige behandling ikke har rettighetstyper`() {
            settOppSisteRettighet(forrigeBehandlingId)
            settOppSisteRettighet(
                behandlingId,
                Segment(Periode(1 januar 2026, 31 desember 2026), RettighetsType.BISTANDSBEHOV)
            )

            assertThat(vedtakslengdeService().harOvergangFraUnntakTilBistandsbehov(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når inneværende behandling ikke har rettighetstyper`() {
            settOppSisteRettighet(
                forrigeBehandlingId,
                Segment(Periode(1 januar 2025, 31 desember 2025), RettighetsType.STUDENT)
            )
            settOppSisteRettighet(behandlingId)

            assertThat(vedtakslengdeService().harOvergangFraUnntakTilBistandsbehov(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når det ikke finnes forrige behandling`() {
            assertThat(vedtakslengdeService().harOvergangFraUnntakTilBistandsbehov(behandlingId, null))
                .isFalse()
        }

        private fun settOppSisteRettighet(id: BehandlingId, vararg segmenter: Segment<RettighetsType>) {
            every { rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(id) } returns
                    Tidslinje(segmenter.toList())
        }
    }

    @Nested
    inner class NærmerSegSluttOgRettighetGårLenger {

        @Test
        fun `gir true når 28 dager eller færre igjen og rettighet går lenger`() {
            setupForrigeBehandling(dagensDato.plusDays(27))
            settOppRettighet(Segment(Periode(1 januar 2026, dagensDato.plusDays(28)), RettighetsType.BISTANDSBEHOV))

            assertThat(service().vedtakslengdeNærmerSegSluttOgRettighetGårLenger(behandlingId, forrigeBehandlingId))
                .isTrue()
        }

        @Test
        fun `gir true når nøyaktig 28 dager igjen og rettighet går lenger`() {
            setupForrigeBehandling(dagensDato.plusDays(28))
            settOppRettighet(Segment(Periode(1 januar 2026, dagensDato.plusDays(29)), RettighetsType.BISTANDSBEHOV))

            assertThat(service().vedtakslengdeNærmerSegSluttOgRettighetGårLenger(behandlingId, forrigeBehandlingId))
                .isTrue()
        }

        @Test
        fun `gir true når vedtatt sluttdato allerede er passert`() {
            setupForrigeBehandling(dagensDato.minusDays(5))
            settOppRettighet(Segment(Periode(1 januar 2026, dagensDato.plusDays(100)), RettighetsType.BISTANDSBEHOV))

            assertThat(service().vedtakslengdeNærmerSegSluttOgRettighetGårLenger(behandlingId, forrigeBehandlingId))
                .isTrue()
        }

        @Test
        fun `gir false når mer enn 28 dager igjen`() {
            setupForrigeBehandling(dagensDato.plusDays(29))
            settOppRettighet(Segment(Periode(1 januar 2026, dagensDato.plusDays(300)), RettighetsType.BISTANDSBEHOV))

            assertThat(service().vedtakslengdeNærmerSegSluttOgRettighetGårLenger(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når rettighet ikke går lenger enn vedtatt sluttdato`() {
            val vedtatt = dagensDato.plusDays(10)
            setupForrigeBehandling(vedtatt)
            settOppRettighet(Segment(Periode(1 januar 2026, vedtatt), RettighetsType.BISTANDSBEHOV))

            assertThat(service().vedtakslengdeNærmerSegSluttOgRettighetGårLenger(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når det ikke finnes rettighetstyper`() {
            setupForrigeBehandling(dagensDato.plusDays(10))
            settOppRettighet()

            assertThat(service().vedtakslengdeNærmerSegSluttOgRettighetGårLenger(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når forrige behandling mangler vedtakslengde`() {
            every { vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId) } returns null
            every { underveisRepository.hentHvisEksisterer(forrigeBehandlingId) } returns null
            settOppRettighet(Segment(Periode(1 januar 2026, dagensDato.plusDays(300)), RettighetsType.BISTANDSBEHOV))

            assertThat(service().vedtakslengdeNærmerSegSluttOgRettighetGårLenger(behandlingId, forrigeBehandlingId))
                .isFalse()
        }

        @Test
        fun `gir false når det ikke finnes forrige behandling`() {
            assertThat(service().vedtakslengdeNærmerSegSluttOgRettighetGårLenger(behandlingId, null)).isFalse()
        }

        private fun service() = vedtakslengdeService()

        private fun settOppRettighet(vararg segmenter: Segment<RettighetsType>) {
            every { rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(behandlingId) } returns
                    Tidslinje(segmenter.toList())
        }
    }

    @Nested
    inner class SluttdatoBeholdt {
        private val sluttdato = 1 desember 2025

        @Test
        fun `utvider ikke når saksbehandler beholdt sluttdatoen mens saken var kandidat`() {
            setupManuellVurdering(vurdertDato = sluttdato.minusDays(10))
            assertThat(nesteUtvidelse()).isEqualTo(VedtakslengdeUtvidelse.SluttdatoBeholdt(sluttdato))
        }

        @Test
        fun `utvider ikke når sluttdatoen ble beholdt nøyaktig 28 dager før`() {
            setupManuellVurdering(vurdertDato = sluttdato.minusDays(28))
            assertThat(nesteUtvidelse()).isEqualTo(VedtakslengdeUtvidelse.SluttdatoBeholdt(sluttdato))
        }

        @Test
        fun `utvider ikke når sluttdatoen ble beholdt etter at den var passert`() {
            setupManuellVurdering(vurdertDato = sluttdato.plusDays(5))
            assertThat(nesteUtvidelse()).isEqualTo(VedtakslengdeUtvidelse.SluttdatoBeholdt(sluttdato))
        }

        @Test
        fun `utvider når sluttdatoen ble beholdt før saken var kandidat`() {
            setupManuellVurdering(vurdertDato = sluttdato.minusDays(29))
            assertThat(nesteUtvidelse()).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        }

        @Test
        fun `utvider når saksbehandler forlenget vedtaket`() {
            setupManuellVurdering(vurdertDato = sluttdato.minusDays(10), forrigeSluttdato = sluttdato.minusMonths(1))
            assertThat(nesteUtvidelse()).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        }

        @Test
        fun `utvider igjen når saken har fått ny sluttdato etter at den ble beholdt`() {
            val nySluttdato = sluttdato.plusYears(1)
            val beholdt = manuell(sluttdato, sluttdato.minusDays(10))
            val forlenget = manuell(nySluttdato, sluttdato.plusDays(30)).copy(vurdertIBehandling = BehandlingId(12L))
            setupVurderinger(listOf(førsteVurdering(sluttdato), beholdt, forlenget), nySluttdato)

            assertThat(nesteUtvidelse()).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        }

        @Test
        fun `utvider som før når toggelen er av`() {
            setupManuellVurdering(vurdertDato = sluttdato.minusDays(10))
            assertThat(nesteUtvidelse(AlleAvskruddUnleash)).isInstanceOf(VedtakslengdeUtvidelse.Automatisk::class.java)
        }

        private fun nesteUtvidelse(unleashGateway: UnleashGateway = VedtakslengdeBeslutningerPåskrudd) =
            vedtakslengdeService(unleashGateway).hentNesteVedtakslengdeUtvidelse(
                behandlingId = behandlingId,
                forrigeBehandlingId = forrigeBehandlingId
            )

        private fun setupManuellVurdering(vurdertDato: LocalDate, forrigeSluttdato: LocalDate = sluttdato) =
            setupVurderinger(listOf(førsteVurdering(forrigeSluttdato), manuell(sluttdato, vurdertDato)), sluttdato)

        private fun setupVurderinger(vurderinger: List<VedtakslengdeVurdering>, vedtattSluttdato: LocalDate) {
            setupForrigeBehandling(vedtattSluttdato)
            every { vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId) } returns
                    VedtakslengdeGrunnlag(vurderinger)
            setupRettighetstypeTidslinje(
                listOf(Segment(Periode(1 januar 2025, Tid.MAKS), RettighetsType.BISTANDSBEHOV))
            )
        }

        private fun førsteVurdering(sluttdato: LocalDate) = vedtakslengdeVurdering(sluttdato).copy(
            vurdertIBehandling = BehandlingId(10L),
            opprettet = Instant.parse("2025-01-01T12:00:00Z")
        )

        private fun manuell(sluttdato: LocalDate, vurdertDato: LocalDate) = vedtakslengdeVurdering(sluttdato).copy(
            vurdertAv = Bruker("Z999999"),
            vurdertIBehandling = BehandlingId(11L),
            opprettet = vurdertDato.atStartOfDay(ZoneId.of("Europe/Oslo")).toInstant()
        )
    }

    // -- Hjelpefunksjoner --

    private fun vedtakslengdeService(unleashGateway: UnleashGateway = AlleAvskruddUnleash) =
        VedtakslengdeService(
            vedtakslengdeRepository = vedtakslengdeRepository,
            underveisRepository = underveisRepository,
            rettighetstypeService = rettighetstypeService,
            stansOpphørRepository = stansOpphørRepository,
            clock = clock,
            virkningstidspunktService = VirkningstidspunktService(vilkårsresultatRepository, mockk(), mockk(), mockk()),
            unleashGateway = unleashGateway,
        )

    /**
     * Setter opp forrige behandling uten vedtakslengdegrunnlag, med en underveisperiode
     * som gir [vedtattSluttdato] som siste sluttdato.
     */
    private fun setupForrigeBehandling(vedtattSluttdato: LocalDate) {
        every { vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId) } returns null
        every { underveisRepository.hentHvisEksisterer(forrigeBehandlingId) } returns UnderveisGrunnlag(
            id = 1L,
            perioder = listOf(mockk { every { periode } returns Periode(1 januar 2025, vedtattSluttdato) })
        )
    }

    /**
     * Setter opp forrige behandling med en vedtakslengdevurdering, slik at vi kan teste
     * progresjon av ÅrMedHverdager (FØRSTE_ÅR → ANDRE_ÅR → TREDJE_ÅR).
     */
    private fun setupForrigeBehandlingMedVedtakslengde(vedtattSluttdato: LocalDate, utvidetMed: ÅrMedHverdager) {
        every { vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId) } returns VedtakslengdeGrunnlag(
            listOf(vedtakslengdeVurdering(vedtattSluttdato, utvidetMed))
        )
        every { underveisRepository.hentHvisEksisterer(forrigeBehandlingId) } returns UnderveisGrunnlag(
            id = 1L,
            perioder = listOf(mockk { every { periode } returns Periode(1 januar 2025, vedtattSluttdato) })
        )
    }

    private fun setupRettighetstypeTidslinje(segmenter: List<Segment<RettighetsType>>) {
        every { rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(behandlingId) } returns Tidslinje(segmenter)
    }

    private fun setupStansOpphør(behandlingId: BehandlingId, fom: LocalDate, årsaker: Set<Avslagsårsak>) {
        every { stansOpphørRepository.hentHvisEksisterer(behandlingId) } returns StansOpphørGrunnlag(
            setOf(
                GjeldendeStansEllerOpphør(
                    fom = fom,
                    opprettet = Instant.now(clock),
                    vurdertIBehandling = forrigeBehandlingId,
                    vurdering = Opphør(årsaker),
                )
            )
        )
    }

    private fun vedtakslengdeVurdering(
        sluttdato: LocalDate,
        utvidetMed: ÅrMedHverdager = ÅrMedHverdager.FØRSTE_ÅR,
    ) = VedtakslengdeVurdering(
        sluttdato = sluttdato,
        utvidetMed = utvidetMed,
        årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
        vurdertAv = SYSTEMBRUKER,
        vurdertIBehandling = forrigeBehandlingId,
        opprettet = Instant.now(clock),
        begrunnelse = "Automatisk vurdert"
    )

    /**
     * Hjelpefunksjon for å beregne forventet dato etter N hverdager fra en gitt dato.
     * Brukes til å verifisere at ÅrMedHverdager-beregningen gir forventet resultat.
     */
    private fun LocalDate.plussHverdager(antall: Int): LocalDate {
        var dag = this
        var teller = 0
        while (teller < antall) {
            dag = dag.plusDays(1)
            if (dag.dayOfWeek.value <= 5) {
                teller++
            }
        }
        return dag
    }
}



