package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.behandling.søknad.AarsakTilTrekkSoknad
import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.KantIKantMedArena
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.KantIKantUtfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash as TestAlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.komponenter.type.Periode as Rettighetsperiode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårService
import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadService
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVilkårsresultatRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryTrukketSøknadRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import no.nav.aap.behandlingsflyt.ARENA_MIGRERING_BRUKER
import io.mockk.verify
import no.nav.aap.arenaoppslag.kontrakt.migrering.GjenstaaendeKvote
import no.nav.aap.arenaoppslag.kontrakt.migrering.KravResponse
import no.nav.aap.arenaoppslag.kontrakt.modeller.Periode
import no.nav.aap.behandlingsflyt.arena.ArenaOppslagGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.arena.tilDomene
import no.nav.aap.behandlingsflyt.arena.ArenaMigreringService
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.ArenaMigrering
import no.nav.aap.behandlingsflyt.test.FakeArenaOppslagGateway
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryArenaMigreringsdataRepository
import no.nav.aap.komponenter.json.DefaultJsonMapper
import org.assertj.core.api.Assertions.assertThatThrownBy
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.MigrertRettighetstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFraÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvslag11_27Repository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryMottattDokumentRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySakRepository
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.FeatureToggle
import no.nav.aap.verdityper.dokument.JournalpostId
import no.nav.aap.verdityper.dokument.Kanal
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

class KravStegTest {

    private lateinit var sakService: SakService
    private lateinit var steg: KravSteg
    private lateinit var arenaMigreringService: ArenaMigreringService
    private var arenaMigreringForSak: ArenaMigrering? = null

    @BeforeEach
    fun setup() {
        sakService = mockk()
        arenaMigreringForSak = null
        InMemoryArenaMigreringsdataRepository.reset()
        arenaMigreringService = ArenaMigreringService(
            arenaMigreringRepository = mockk {
                every { hentForSakHvisEksisterer(any()) } answers { arenaMigreringForSak }
            },
            arenaMigreringsdataRepository = InMemoryArenaMigreringsdataRepository,
            arenaOppslagGateway = FakeArenaOppslagGateway(),
            kravRepository = InMemoryKravRepository,
        )
        steg = KravSteg(
            unleashGateway = AlleAvskruddUnleash,
            kravRepository = InMemoryKravRepository,
            mottattDokumentRepository = InMemoryMottattDokumentRepository,
            avklaringsbehovService = mockk(relaxed = true),
            sakRepository = InMemorySakRepository,
            sakService = sakService,
            arenaMigreringService = arenaMigreringService,
            avslag11_27Repository = InMemoryAvslag11_27Repository,
            stønadsperiodeRepository = InMemoryStønadsperiodeRepository,
            trukketSøknadService = TrukketSøknadService(InMemoryTrukketSøknadRepository),
            vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
        )

        every { sakService.overstyrRettighetsperioden(any(), any(), any()) } just Runs
    }

    @Test
    fun `toggle KravAutomatiskVurdering av - grunnlag forblir uendret`() {
        val stegUtenAutomatisk = KravSteg(
            unleashGateway = AlleAvskruddUnleash,
            kravRepository = InMemoryKravRepository,
            mottattDokumentRepository = InMemoryMottattDokumentRepository,
            avklaringsbehovService = mockk(relaxed = true),
            sakRepository = InMemorySakRepository,
            sakService = sakService,
            arenaMigreringService = arenaMigreringService,
            avslag11_27Repository = InMemoryAvslag11_27Repository,
            stønadsperiodeRepository = InMemoryStønadsperiodeRepository,
            trukketSøknadService = TrukketSøknadService(InMemoryTrukketSøknadRepository),
            vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
        )
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)

        val resultat = stegUtenAutomatisk.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        assertThat(resultat).isEqualTo(Fullført)
        assertThat(InMemoryKravRepository.hentHvisEksisterer(behandling.id)).isNull()
    }

    @Test
    fun `migrering fra Arena - hopper over automatisk krav-vurdering selv med søknad i behandlingen`() {
        val stegMedManuellVurdering = KravSteg(
            unleashGateway = KravManuellVurderingUnleash,
            kravRepository = InMemoryKravRepository,
            mottattDokumentRepository = InMemoryMottattDokumentRepository,
            avklaringsbehovService = mockk(relaxed = true),
            sakRepository = InMemorySakRepository,
            sakService = sakService,
            arenaMigreringService = arenaMigreringService,
            avslag11_27Repository = InMemoryAvslag11_27Repository,
            stønadsperiodeRepository = InMemoryStønadsperiodeRepository,
            trukketSøknadService = TrukketSøknadService(InMemoryTrukketSøknadRepository),
            vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
        )
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 1, 15).atStartOfDay())

        stegMedManuellVurdering.utfør(flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.MIGERING_FRA_ARENA
        })

        assertThat(InMemoryKravRepository.hentHvisEksisterer(behandling.id)).isNull()
    }

    @Test
    fun `migrering fra Arena med automatisk migrering - lagrer RelevantMigrertKrav basert på data fra Arena`() {
        val stegMedAutomatiskMigrering = stegMedAutomatiskMigrering()
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)

        val resultat = stegMedAutomatiskMigrering.utfør(migreringKontekst(behandling))

        assertThat(resultat).isEqualTo(Fullført)
        val fraArena = FakeArenaOppslagGateway().hentKravDataForSak("2016-123456").tilDomene()
        val krav = InMemoryKravRepository.hentHvisEksisterer(behandling.id)!!.vurderinger.single() as RelevantMigrertKrav
        assertThat(krav.virkningstidspunktArena).isEqualTo(fraArena.søknadsdato)
        assertThat(krav.muligRettFra).isEqualTo(fraArena.migreringsdato)
        assertThat(krav.arenaSaksnummer).isEqualTo(fraArena.arenaSaksnummer)
        assertThat(krav.rettighetstype).isEqualTo(MigrertRettighetstype.ORDINÆR)
        assertThat(krav.resterendeKvoteOrdinær).isEqualTo(fraArena.gjenståendeKvoteOrdinær)
        assertThat(krav.vurdertAv).isEqualTo(ARENA_MIGRERING_BRUKER)
        assertThat(krav.vurdertIBehandling).isEqualTo(behandling.id)
    }

    @Test
    fun `migrering fra Arena med automatisk migrering - lagrer migreringsdata for sporing`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)

        stegMedAutomatiskMigrering().utfør(migreringKontekst(behandling))

        val lagret = InMemoryArenaMigreringsdataRepository.hentAktivHvisEksisterer(behandling.id, StegType.KRAV)
        assertThat(lagret).isNotNull
        assertThat(lagret!!.data)
            .isEqualTo(DefaultJsonMapper.toJson(FakeArenaOppslagGateway().hentKravDataForSak("2016-123456").tilDomene()))
    }

    @Test
    fun `migrering fra Arena med automatisk migrering - vedtaket behøver ikke manuell vurdering av krav`() {
        val avklaringsbehovService = mockk<AvklaringsbehovService>(relaxed = true)
        val steg = stegMedAutomatiskMigrering(avklaringsbehovService)
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)

        val vedtakBehøverVurdering = slot<() -> Boolean>()
        val erTilstrekkeligVurdert = slot<() -> Boolean>()
        every {
            avklaringsbehovService.oppdaterAvklaringsbehov(
                definisjon = any(),
                vedtakBehøverVurdering = capture(vedtakBehøverVurdering),
                erTilstrekkeligVurdert = capture(erTilstrekkeligVurdert),
                tilbakestillGrunnlag = any(),
                kontekst = any(),
            )
        } returns Unit

        steg.utfør(migreringKontekst(behandling))

        assertThat(vedtakBehøverVurdering.captured()).isFalse()
        assertThat(erTilstrekkeligVurdert.captured()).isTrue()
    }

    @Test
    fun `migrering fra Arena med automatisk migrering - feiler når sak ikke finnes i Arena`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)

        assertThatThrownBy { stegMedAutomatiskMigrering().utfør(migreringKontekst(behandling)) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }


    @Test
    fun `migrering fra Arena - oppdaterer RelevantMigrertKrav når data fra Arena er endret`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)

        val førsteRespons = kravResponse(
            søknadsdato = LocalDate.of(2025, 1, 6),
            migreringsdato = LocalDate.of(2026, 9, 28),
            kvote = 150,
        )
        val andreRespons = kravResponse(
            søknadsdato = LocalDate.of(2025, 2, 3),
            migreringsdato = LocalDate.of(2026, 9, 21),
            kvote = 120,
        )
        val arenaOppslagGateway = mockk<ArenaOppslagGateway>()
        every { arenaOppslagGateway.hentKravDataForSak(any()) } returnsMany listOf(førsteRespons, andreRespons)
        val steg = stegMedAutomatiskMigrering(arenaOppslagGateway = arenaOppslagGateway)
        val kontekst = migreringKontekst(behandling)

        steg.utfør(kontekst)

        val førsteKrav = InMemoryKravRepository.hent(behandling.id).vurderinger.single() as RelevantMigrertKrav
        assertThat(førsteKrav.virkningstidspunktArena).isEqualTo(LocalDate.of(2025, 1, 6))
        assertThat(førsteKrav.muligRettFra).isEqualTo(LocalDate.of(2026, 9, 28))
        assertThat(førsteKrav.resterendeKvoteOrdinær).isEqualTo(150)
        assertThat(førsteKrav.arenaSaksnummer).isEqualTo("2016-123456")

        steg.utfør(kontekst)

        val oppdatertKrav = InMemoryKravRepository.hent(behandling.id).vurderinger.single() as RelevantMigrertKrav
        assertThat(oppdatertKrav.referanse).isNotEqualTo(førsteKrav.referanse)
        assertThat(oppdatertKrav.virkningstidspunktArena).isEqualTo(LocalDate.of(2025, 2, 3))
        assertThat(oppdatertKrav.muligRettFra).isEqualTo(LocalDate.of(2026, 9, 21))
        assertThat(oppdatertKrav.resterendeKvoteOrdinær).isEqualTo(120)
        assertThat(oppdatertKrav.arenaSaksnummer).isEqualTo("2016-123456")
        assertThat(oppdatertKrav.vurdertIBehandling).isEqualTo(behandling.id)

        verify(exactly = 1) {
            sakService.overstyrRettighetsperioden(sak, LocalDate.of(2026, 9, 28), any())
        }
        verify(exactly = 1) {
            sakService.overstyrRettighetsperioden(sak, LocalDate.of(2026, 9, 21), any())
        }
    }

    @Test
    fun `migrering fra Arena - lagrer ikke på nytt når data fra Arena er uendret`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)

        val arenaOppslagGateway = mockk<ArenaOppslagGateway>()
        every { arenaOppslagGateway.hentKravDataForSak(any()) } returns kravResponse(
            søknadsdato = LocalDate.of(2025, 1, 6),
            migreringsdato = LocalDate.of(2026, 9, 28),
            kvote = 150,
        )
        val kravRepository = mockk<KravRepository> {
            every { hentHvisEksisterer(any()) } answers { InMemoryKravRepository.hentHvisEksisterer(firstArg()) }
            every { lagre(any(), any()) } answers { InMemoryKravRepository.lagre(firstArg(), secondArg()) }
        }
        val steg = stegMedAutomatiskMigrering(
            arenaOppslagGateway = arenaOppslagGateway,
            kravRepository = kravRepository,
        )
        val kontekst = migreringKontekst(behandling)

        steg.utfør(kontekst)
        val kravEtterFørsteKjøring = InMemoryKravRepository.hent(behandling.id).vurderinger.single()
        verify(exactly = 1) { kravRepository.lagre(behandling.id, any()) }

        steg.utfør(kontekst)

        verify(exactly = 1) { kravRepository.lagre(any(), any()) }
        verify(exactly = 1) { sakService.overstyrRettighetsperioden(any(), any(), any()) }
        assertThat(InMemoryKravRepository.hent(behandling.id).vurderinger.single()).isEqualTo(kravEtterFørsteKjøring)
    }

    @Test
    fun `saksbehandlers revurdering av migrert krav skal vurderes manuelt selv om helautomatisk-vurdering er påskrudd`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val migreringsbehandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)
        stegMedAutomatiskMigrering().utfør(migreringKontekst(migreringsbehandling))
        val migrertKrav = InMemoryKravRepository.hent(migreringsbehandling.id).vurderinger.single() as RelevantMigrertKrav

        val revurdering = opprettRevurdering(sak.id, migreringsbehandling.id)
        InMemoryKravRepository.kopier(migreringsbehandling.id, revurdering.id)

        val avklaringsbehovService = mockk<AvklaringsbehovService>(relaxed = true)
        val vedtakBehøverVurdering = slot<() -> Boolean>()
        every {
            avklaringsbehovService.oppdaterAvklaringsbehov(
                definisjon = Definisjon.VURDER_KRAV,
                vedtakBehøverVurdering = capture(vedtakBehøverVurdering),
                erTilstrekkeligVurdert = any(),
                tilbakestillGrunnlag = any(),
                kontekst = any(),
            )
        } returns Unit
        val stegUtenManuellVurdering = KravSteg(
            unleashGateway = AlleAvskruddUnleash,
            kravRepository = InMemoryKravRepository,
            mottattDokumentRepository = InMemoryMottattDokumentRepository,
            avklaringsbehovService = avklaringsbehovService,
            sakRepository = InMemorySakRepository,
            sakService = sakService,
            arenaMigreringService = arenaMigreringService,
            avslag11_27Repository = InMemoryAvslag11_27Repository,
            stønadsperiodeRepository = InMemoryStønadsperiodeRepository,
            trukketSøknadService = TrukketSøknadService(InMemoryTrukketSøknadRepository),
            vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
        )

        val resultat = stegUtenManuellVurdering.utfør(flytKontekstMedPerioder {
            this.behandling = revurdering
            this.vurderingType = VurderingType.REVURDERING
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.VURDER_KRAV)
        })

        assertThat(resultat).isEqualTo(Fullført)
        assertThat(InMemoryKravRepository.hent(revurdering.id).vurderinger).containsExactly(migrertKrav)
        verify(exactly = 1) {
            avklaringsbehovService.oppdaterAvklaringsbehov(
                Definisjon.VURDER_KRAV, any(), any(), any(), any()
            )
        }
        assertThat(vedtakBehøverVurdering.captured()).isTrue()
    }

    @Test
    fun `migrering fra Arena - feiler når siste ferdig behandlede meldekortperiode mangler`() {
        val sak = opprettInMemorySak()
        val behandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)
        val arenaOppslagGateway = mockk<ArenaOppslagGateway>()
        every { arenaOppslagGateway.hentKravDataForSak(any()) } returns kravResponse(
            søknadsdato = LocalDate.of(2025, 1, 6),
            migreringsdato = LocalDate.of(2026, 9, 28),
            kvote = 150,
            sisteMeldekortperiode = null,
        )

        assertThatThrownBy {
            stegMedAutomatiskMigrering(arenaOppslagGateway = arenaOppslagGateway).utfør(migreringKontekst(behandling))
        }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("ingen ferdig behandlet meldekortperiode")
    }

    @Test
    fun `migrering fra Arena - feiler når migreringsdato ikke er dagen etter siste ferdig behandlede meldekortperiode`() {
        val sak = opprettInMemorySak()
        val behandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)
        val arenaOppslagGateway = mockk<ArenaOppslagGateway>()
        every { arenaOppslagGateway.hentKravDataForSak(any()) } returns kravResponse(
            søknadsdato = LocalDate.of(2025, 1, 6),
            migreringsdato = LocalDate.of(2026, 9, 28),
            kvote = 150,
            sisteMeldekortperiode = Periode(LocalDate.of(2026, 9, 7), LocalDate.of(2026, 9, 20)),
        )

        assertThatThrownBy {
            stegMedAutomatiskMigrering(arenaOppslagGateway = arenaOppslagGateway).utfør(migreringKontekst(behandling))
        }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("2026-09-28")
            .hasMessageContaining("2026-09-20")
    }

    @Test
    fun `revurdering uten migrert krav vurderes helautomatisk når automatisk migrering er påskrudd`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val forrigeBehandling = opprettFørstegangsbehandling(sak.id)
        val revurdering = opprettRevurdering(sak.id, forrigeBehandling.id)
        leggTilSøknad(revurdering.id, sak.id, LocalDate.of(2026, 10, 1).atStartOfDay())
        val avklaringsbehovService = mockk<AvklaringsbehovService>(relaxed = true)
        val steg = KravSteg(
            unleashGateway = AlleAvskruddUnleash,
            kravRepository = InMemoryKravRepository,
            mottattDokumentRepository = InMemoryMottattDokumentRepository,
            avklaringsbehovService = avklaringsbehovService,
            sakRepository = InMemorySakRepository,
            sakService = sakService,
            arenaMigreringService = arenaMigreringService,
            avslag11_27Repository = InMemoryAvslag11_27Repository,
            stønadsperiodeRepository = InMemoryStønadsperiodeRepository,
            trukketSøknadService = TrukketSøknadService(InMemoryTrukketSøknadRepository),
            vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
        )

        steg.utfør(flytKontekstMedPerioder {
            this.behandling = revurdering
            this.vurderingType = VurderingType.REVURDERING
        })

        assertThat(InMemoryKravRepository.hent(revurdering.id).vurderinger.filterIsInstance<RelevantSøknadKrav>()).hasSize(1)
        verify(exactly = 0) { avklaringsbehovService.oppdaterAvklaringsbehov(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `søknad i revurdering etter migrering blir Tilleggsopplysning når manuell kravvurdering er av`() {
        verifiserSøknadEtterMigreringBlirTilleggsopplysning(AlleAvskruddUnleash)
    }

    @Test
    fun `søknad i revurdering etter migrering blir Tilleggsopplysning når manuell kravvurdering er på`() {
        verifiserSøknadEtterMigreringBlirTilleggsopplysning(KravManuellVurderingUnleash)
    }

    private fun verifiserSøknadEtterMigreringBlirTilleggsopplysning(unleash: FakeUnleashBaseWithDefaultDisabled) {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val migreringsbehandling = opprettFørstegangsbehandling(sak.id)
        arenaMigreringForSak = arenaMigrering(sak.id)
        stegMedAutomatiskMigrering().utfør(migreringKontekst(migreringsbehandling))
        val migrertKrav = InMemoryKravRepository.hent(migreringsbehandling.id).vurderinger.single() as RelevantMigrertKrav

        val revurdering = opprettRevurdering(sak.id, migreringsbehandling.id)
        InMemoryKravRepository.kopier(migreringsbehandling.id, revurdering.id)
        leggTilSøknad(revurdering.id, sak.id, LocalDate.of(2026, 10, 1).atStartOfDay())

        val avklaringsbehovService = mockk<AvklaringsbehovService>(relaxed = true)
        val vedtakBehøverVurdering = slot<() -> Boolean>()
        val erTilstrekkeligVurdert = slot<() -> Boolean>()
        every {
            avklaringsbehovService.oppdaterAvklaringsbehov(
                definisjon = Definisjon.VURDER_KRAV,
                vedtakBehøverVurdering = capture(vedtakBehøverVurdering),
                erTilstrekkeligVurdert = capture(erTilstrekkeligVurdert),
                tilbakestillGrunnlag = any(),
                kontekst = any(),
            )
        } returns Unit
        val steg = KravSteg(
            unleashGateway = unleash,
            kravRepository = InMemoryKravRepository,
            mottattDokumentRepository = InMemoryMottattDokumentRepository,
            avklaringsbehovService = avklaringsbehovService,
            sakRepository = InMemorySakRepository,
            sakService = sakService,
            arenaMigreringService = arenaMigreringService,
            avslag11_27Repository = InMemoryAvslag11_27Repository,
            stønadsperiodeRepository = InMemoryStønadsperiodeRepository,
            trukketSøknadService = TrukketSøknadService(InMemoryTrukketSøknadRepository),
            vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
        )
        val kontekst = flytKontekstMedPerioder {
            this.behandling = revurdering
            this.vurderingType = VurderingType.REVURDERING
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.MOTTATT_SØKNAD)
        }

        steg.utfør(kontekst)
        val etterFørsteKjøring = InMemoryKravRepository.hent(revurdering.id).gjeldendeVurderinger()
        steg.utfør(kontekst)

        val gjeldende = InMemoryKravRepository.hent(revurdering.id).gjeldendeVurderinger()
        assertThat(gjeldende).containsExactlyInAnyOrderElementsOf(etterFørsteKjøring)
        assertThat(gjeldende.filterIsInstance<RelevantSøknadKrav>()).isEmpty()
        assertThat(gjeldende.filterIsInstance<RelevantKrav>()).containsExactly(migrertKrav)
        val tilleggsopplysning = gjeldende.filterIsInstance<Tilleggsopplysning>().single()
        assertThat(tilleggsopplysning.vurdertIBehandling).isEqualTo(revurdering.id)
        assertThat(tilleggsopplysning.erAutomatiskVurdert()).isTrue()
        if (vedtakBehøverVurdering.isCaptured) {
            assertThat(vedtakBehøverVurdering.captured()).isFalse()
        }
        if (erTilstrekkeligVurdert.isCaptured) {
            assertThat(erTilstrekkeligVurdert.captured()).isTrue()
        }
    }

    private fun kravResponse(
        søknadsdato: LocalDate,
        migreringsdato: LocalDate,
        kvote: Int,
        sisteMeldekortperiode: Periode? = Periode(migreringsdato.minusDays(14), migreringsdato.minusDays(1)),
    ) = KravResponse(
        lopenr = 123456,
        aar = 2016,
        soknadsdato = søknadsdato,
        migreringsdato = migreringsdato,
        gjenstaaendeKvote = GjenstaaendeKvote(ordinaer = kvote),
        sisteFerdigBehandledeMeldekortperiode = sisteMeldekortperiode,
    )

    private fun stegMedAutomatiskMigrering(
        avklaringsbehovService: AvklaringsbehovService = mockk(relaxed = true),
        arenaOppslagGateway: ArenaOppslagGateway? = null,
        kravRepository: KravRepository = InMemoryKravRepository,
    ) = KravSteg(
        unleashGateway = KravMigreringAutomatiskUnleash,
        kravRepository = kravRepository,
        mottattDokumentRepository = InMemoryMottattDokumentRepository,
        avklaringsbehovService = avklaringsbehovService,
        sakRepository = InMemorySakRepository,
        sakService = sakService,
        arenaMigreringService = arenaOppslagGateway?.let {
            ArenaMigreringService(
                arenaMigreringRepository = mockk {
                    every { hentForSakHvisEksisterer(any()) } answers { arenaMigreringForSak }
                },
                arenaMigreringsdataRepository = InMemoryArenaMigreringsdataRepository,
                arenaOppslagGateway = it,
                kravRepository = kravRepository,
            )
        } ?: arenaMigreringService,
        avslag11_27Repository = InMemoryAvslag11_27Repository,
        stønadsperiodeRepository = InMemoryStønadsperiodeRepository,
        trukketSøknadService = TrukketSøknadService(InMemoryTrukketSøknadRepository),
        vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
    )

    private fun migreringKontekst(behandling: Behandling) = flytKontekstMedPerioder {
        this.behandling = behandling
        this.vurderingType = VurderingType.MIGERING_FRA_ARENA
    }

    private fun arenaMigrering(sakId: SakId) = ArenaMigrering(
        sakId = sakId,
        saksnummerArena = "2016-123456",
        ident = "12345678910",
        migrertTidspunkt = LocalDateTime.now(),
    )

    @Test
    fun `førstegangsbehandling med én søknad - lagrer ett NyttKrav med riktig dato`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        val søknadsdato = LocalDate.of(2024, 1, 15)
        leggTilSøknad(behandling.id, sak.id, søknadsdato.atStartOfDay())

        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).vurderinger
        assertThat(vurderinger).hasSize(1)
        val krav = vurderinger.single()
        assertThat(krav).isInstanceOf(RelevantSøknadKrav::class.java)
        assertThat((krav as RelevantSøknadKrav).muligRettFra).isEqualTo(søknadsdato)
        assertThat(krav.overstyrMuligRettFra).isNull()
    }

    @Test
    fun `førstegangsbehandling med tre søknader - ett NyttKrav for eldste og to Tilleggsopplysning`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        val eldsteDato = LocalDate.of(2024, 1, 10)
        leggTilSøknad(behandling.id, sak.id, eldsteDato.atStartOfDay())
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 2, 1).atStartOfDay())
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 3, 1).atStartOfDay())

        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).vurderinger
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>()).hasSize(1)
        assertThat(vurderinger.filterIsInstance<Tilleggsopplysning>()).hasSize(2)
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>().single().muligRettFra).isEqualTo(eldsteDato)
    }

    @Test
    fun `revurdering uten rent avslag med én søknad - lagrer Tilleggsopplysning`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val forrigeBehandling = opprettFørstegangsbehandling(sak.id)
        val behandling = opprettRevurdering(sak.id, forrigeBehandling.id)
        leggTilSøknad(forrigeBehandling.id, sak.id, LocalDate.of(2024, 5, 1).atStartOfDay())
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2025, 5, 1).atStartOfDay())

        steg.utfør(flytKontekstMedPerioder { this.behandling = forrigeBehandling })
        val vurderingerFørstegangsbehandling = InMemoryKravRepository.hent(forrigeBehandling.id).vurderinger
        assertThat(vurderingerFørstegangsbehandling).hasSize(1)
        assertThat(vurderingerFørstegangsbehandling.single()).isInstanceOf(RelevantSøknadKrav::class.java)

        // Simulerer GrunnlagKopierer.kopier som kjøres ved opprettelse av revurdering
        InMemoryKravRepository.kopier(forrigeBehandling.id, behandling.id)

        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).vurderinger
        assertThat(vurderinger).hasSize(2)
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>()).hasSize(1)
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>().first().vurdertIBehandling).isEqualTo(forrigeBehandling.id)
        assertThat(vurderinger.filterIsInstance<Tilleggsopplysning>()).hasSize(1)
        assertThat(vurderinger.filterIsInstance<Tilleggsopplysning>().first().vurdertIBehandling).isEqualTo(behandling.id)
    }

    @Test
    @Disabled("Starte med kun ett relevant krav")
    fun `revurdering etter rent avslag bevarer NyttKrav fra forrige behandling og oppretter nytt`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val forrigeBehandling = opprettFørstegangsbehandling(sak.id)
        val behandling = opprettRevurdering(sak.id, forrigeBehandling.id)

        val gammeltNyttKrav = lagNyttKrav(forrigeBehandling.id, JournalpostId("JP001"), LocalDate.of(2023, 1, 1))
        InMemoryKravRepository.lagre(forrigeBehandling.id, setOf(gammeltNyttKrav))

        // Simulerer GrunnlagKopierer.kopier som kjøres ved opprettelse av revurdering
        InMemoryKravRepository.kopier(forrigeBehandling.id, behandling.id)

        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 1, 1).atStartOfDay())
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 2, 1).atStartOfDay())

        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).vurderinger
        assertThat(vurderinger.filter{it.vurdertIBehandling == forrigeBehandling.id}).hasSize(1)
        assertThat(vurderinger.filter{it.vurdertIBehandling == behandling.id}).hasSize(2)
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>()).hasSize(2)
        assertThat(vurderinger.filterIsInstance<Tilleggsopplysning>()).hasSize(1)
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>().map { it.referanse }).contains(gammeltNyttKrav.referanse)
    }

    @Test
    fun `overstyrt krav i inneværende behandling – overstyring kopieres til nytt RelevantSøknadKrav fra søknad`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        val overstyrtDato = LocalDate.of(2023, 6, 1)

        val overstyrtKrav = lagNyttKrav(
            behandlingId = behandling.id,
            journalpostId = JournalpostId("JP_OVERSTYRT"),
            mottattDato = LocalDate.of(2024, 1, 1),
            overstyrMuligRettFra = OverstyrMuligRettFra(
                dato = overstyrtDato,
                årsak = OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere,
                begrunnelse = "Overstyrt",
            ),
        )
        InMemoryKravRepository.lagre(behandling.id, setOf(overstyrtKrav))

        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 3, 1).atStartOfDay())

        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).vurderinger
        val relevanteKrav = vurderinger.filterIsInstance<RelevantSøknadKrav>()
        assertThat(relevanteKrav).hasSize(1)
        // Ny RelevantSøknadKrav fra søknad – ikke den gamle manuelle
        assertThat(relevanteKrav.single().referanse).isNotEqualTo(overstyrtKrav.referanse)
        // Overstyringen er kopiert
        assertThat(relevanteKrav.single().overstyrMuligRettFra?.dato).isEqualTo(overstyrtDato)
        assertThat(relevanteKrav.single().muligRettFra).isEqualTo(overstyrtDato)
        assertThat(vurderinger.filterIsInstance<Tilleggsopplysning>()).isEmpty()
    }

    @Test
    @Disabled("Starter med kun ett relevant krav")
    fun `søknad etter rent avslag skal lagres som NyttKrav selv om det finnes et overstyrt krav fra forrige behandling`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val forrigeBehandling = opprettFørstegangsbehandling(sak.id)
        val behandling = opprettRevurdering(sak.id, forrigeBehandling.id)

        val overstyrtKravFraForrige = lagNyttKrav(
            behandlingId = forrigeBehandling.id,
            journalpostId = JournalpostId("JP_FORRIGE"),
            mottattDato = LocalDate.of(2023, 1, 1),
            overstyrMuligRettFra = OverstyrMuligRettFra(
                dato = LocalDate.of(2022, 6, 1),
                årsak = OverstyrMuligRettFraÅrsak.MisvisendeOpplysninger,
                begrunnelse = "Overstyrt",
            ),
        )
        InMemoryKravRepository.lagre(forrigeBehandling.id, setOf(overstyrtKravFraForrige))

        // Simulerer GrunnlagKopierer.kopier som kjøres ved opprettelse av revurdering
        InMemoryKravRepository.kopier(forrigeBehandling.id, behandling.id)

        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 1, 1).atStartOfDay())

        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).vurderinger
        val relevantKravIInneværende = vurderinger.filterIsInstance<RelevantSøknadKrav>()
            .filter { it.vurdertIBehandling == behandling.id }
        assertThat(relevantKravIInneværende).hasSize(1)
        assertThat(vurderinger.filterIsInstance<Tilleggsopplysning>()).isEmpty()
    }

    @Test
    fun `re-kjøring av steget gir stabilt grunnlag uten duplikater`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 1, 1).atStartOfDay())

        val kontekst = flytKontekstMedPerioder { this.behandling = behandling }
        steg.utfør(kontekst)
        steg.utfør(kontekst)

        val vurderinger = InMemoryKravRepository.hent(behandling.id).vurderinger
        assertThat(vurderinger).hasSize(1)
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>()).hasSize(1)
    }
    
    @Test
    fun `søknad før legeerklæring – søknad er krav, legeerklæring ignoreres`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        val søknadDato = LocalDate.of(2024, 1, 1)
        val legeerklæringDato = LocalDate.of(2024, 2, 1)
        leggTilSøknad(behandling.id, sak.id, søknadDato.atStartOfDay())
        leggTilLegeerklæring(behandling.id, sak.id, legeerklæringDato.atStartOfDay())

        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).vurderinger
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>()).hasSize(1)
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>().single().muligRettFra).isEqualTo(søknadDato)
        assertThat(vurderinger.filterIsInstance<Tilleggsopplysning>()).isEmpty()
    }

    @Test
    fun `revurdering med søknad eldre enn vedtatt krav – søknad tar over som RelevantSøknadKrav, gammelt krav nedgraderes`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        val revurdering = opprettRevurdering(sak.id, behandling.id)

        val gammeltSøknadDato = LocalDate.of(2024, 2, 1)
        val nyttSøknadDato = LocalDate.of(2024, 1, 1) // eldre

        leggTilSøknad(behandling.id, sak.id, gammeltSøknadDato.atStartOfDay())
        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val gammeltKrav = InMemoryKravRepository.hent(behandling.id).gjeldendeSøknadKrav().single()
        InMemoryKravRepository.kopier(behandling.id, revurdering.id)

        leggTilSøknad(revurdering.id, sak.id, nyttSøknadDato.atStartOfDay())
        steg.utfør(flytKontekstMedPerioder { this.behandling = revurdering })

        val gjeldendeVurderinger = InMemoryKravRepository.hent(revurdering.id).gjeldendeVurderinger()
        val relevanteKrav = gjeldendeVurderinger.filterIsInstance<RelevantSøknadKrav>()
        val tilleggsopplysninger = gjeldendeVurderinger.filterIsInstance<Tilleggsopplysning>()

        assertThat(relevanteKrav).hasSize(1)
        assertThat(relevanteKrav.single().muligRettFra).isEqualTo(nyttSøknadDato)
        assertThat(tilleggsopplysninger).hasSize(1)
        assertThat(tilleggsopplysninger.single().referanse).isEqualTo(gammeltKrav.referanse)
    }

    @Test
    fun `Tilbakedatert søknad i revurdering arver overstyrMuligRettFra fra vedtatt krav`() {
        val sak = opprettInMemorySak()
        every { sakService.hent(sak.id) } returns sak
        val behandling = opprettFørstegangsbehandling(sak.id)
        val revurdering = opprettRevurdering(sak.id, behandling.id)

        val gammeltSøknadDato = LocalDate.of(2024, 2, 1)
        val overstyrtDato = LocalDate.of(2023, 6, 1)
        val nyttSøknadDato = LocalDate.of(2024, 1, 15) // eldre enn søknadsdato, men nyere enn overstyrtDato

        leggTilSøknad(behandling.id, sak.id, gammeltSøknadDato.atStartOfDay())
        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        val gammeltKrav = InMemoryKravRepository.hent(behandling.id).gjeldendeSøknadKrav().single()
        InMemoryKravRepository.lagre(
            behandling.id,
            InMemoryKravRepository.hent(behandling.id).vurderinger
                .map { if (it.referanse == gammeltKrav.referanse) gammeltKrav.copy(
                    overstyrMuligRettFra = OverstyrMuligRettFra(overstyrtDato, OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere, "Min begrunnelse"),
                    muligRettFra = overstyrtDato,
                ) else it }
                .toSet()
        )
        InMemoryKravRepository.kopier(behandling.id, revurdering.id)

        leggTilSøknad(revurdering.id, sak.id, nyttSøknadDato.atStartOfDay())
        steg.utfør(flytKontekstMedPerioder { this.behandling = revurdering })

        val nyttKrav = InMemoryKravRepository.hent(revurdering.id).gjeldendeSøknadKrav().single()
        assertThat(nyttKrav.søknadsdato.dato).isEqualTo(nyttSøknadDato)
        assertThat(nyttKrav.overstyrMuligRettFra).isNotNull()
        assertThat(nyttKrav.overstyrMuligRettFra!!.dato).isEqualTo(overstyrtDato)
        assertThat(nyttKrav.muligRettFra).isEqualTo(overstyrtDato) // min(15 jan 2024, 1 jun 2023)
    }

    @Test
    fun `delautomatisk førstegangsbehandling vurderer tidligste søknad som krav og oppdaterer rettighetsperioden`() {
        val opprinneligStart = LocalDate.of(2025, 1, 1)
        val eldsteSøknadsdato = LocalDate.of(2024, 1, 10)
        val sak = opprettInMemorySak(opprinneligStart)
        val behandling = opprettFørstegangsbehandling(sak.id)
        leggTilSøknad(behandling.id, sak.id, eldsteSøknadsdato.atStartOfDay())
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 2, 1).atStartOfDay())

        kravSteg(
            avklaringsbehovService = avklaringsbehovServiceInMemory(),
            sakService = sakServiceInMemory(),
        ).utfør(flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
        })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).gjeldendeVurderinger()
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>().single().muligRettFra)
            .isEqualTo(eldsteSøknadsdato)
        assertThat(vurderinger.filterIsInstance<Tilleggsopplysning>()).hasSize(1)
        assertThat(InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.VURDER_KRAV)).isNull()
        assertThat(sak.rettighetsperiode.fom).isEqualTo(eldsteSøknadsdato)
    }

    @Test
    fun `delautomatisk revurdering etter avslag oppretter nytt krav og beholder tidligste rettighetsdato`() {
        val opprinneligStart = LocalDate.of(2025, 1, 1)
        val datoA = LocalDate.of(2023, 1, 10)
        val datoNySøknad = LocalDate.of(2024, 1, 10)
        val sak = opprettInMemorySak(opprinneligStart)
        val forrigeBehandling = opprettFørstegangsbehandling(sak.id)
        val behandling = opprettRevurdering(sak.id, forrigeBehandling.id)
        val journalpostA = leggTilSøknad(forrigeBehandling.id, sak.id, datoA.atStartOfDay())
        val kravA = lagNyttKrav(forrigeBehandling.id, journalpostA, datoA)
        InMemoryKravRepository.lagre(forrigeBehandling.id, setOf(kravA))
        InMemoryKravRepository.kopier(forrigeBehandling.id, behandling.id)
        InMemoryAvslag11_27Repository.lagre(behandling.id, setOf(avslagFor(behandling.id, kravA)))
        val journalpostNy = leggTilSøknad(behandling.id, sak.id, datoNySøknad.atStartOfDay())

        kravSteg(
            avklaringsbehovService = avklaringsbehovServiceInMemory(),
            sakService = sakServiceInMemory(),
        ).utfør(flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.REVURDERING
        })

        val vurderinger = InMemoryKravRepository.hent(behandling.id).gjeldendeVurderinger()
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>().map { it.journalpostId })
            .contains(journalpostA, journalpostNy)
        assertThat(vurderinger.filterIsInstance<RelevantSøknadKrav>()
            .single { it.journalpostId == journalpostNy }.muligRettFra).isEqualTo(datoNySøknad)
        assertThat(sak.rettighetsperiode.fom).isEqualTo(kravA.muligRettFra)
    }

    @Test
    fun `delautomatisk revurdering med søknad før avslått krav venter på saksbehandler`() {
        val opprinneligStart = LocalDate.of(2025, 1, 1)
        val datoA = LocalDate.of(2023, 1, 10)
        val datoNySøknad = LocalDate.of(2022, 12, 10)
        val sak = opprettInMemorySak(opprinneligStart)
        val forrigeBehandling = opprettFørstegangsbehandling(sak.id)
        val behandling = opprettRevurdering(sak.id, forrigeBehandling.id)
        val journalpostA = leggTilSøknad(forrigeBehandling.id, sak.id, datoA.atStartOfDay())
        val kravA = lagNyttKrav(forrigeBehandling.id, journalpostA, datoA)
        InMemoryKravRepository.lagre(forrigeBehandling.id, setOf(kravA))
        InMemoryKravRepository.kopier(forrigeBehandling.id, behandling.id)
        InMemoryAvslag11_27Repository.lagre(behandling.id, setOf(avslagFor(behandling.id, kravA)))
        val journalpostNy = leggTilSøknad(behandling.id, sak.id, datoNySøknad.atStartOfDay())

        kravSteg(
            avklaringsbehovService = avklaringsbehovServiceInMemory(),
            sakService = sakServiceInMemory(),
        ).utfør(flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.REVURDERING
        })

        assertThat(InMemoryKravRepository.hent(behandling.id).gjeldendeVurderinger()
            .none { it.forJournalpostId(journalpostNy) }).isTrue()
        assertThat(InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.VURDER_KRAV)!!.erÅpent()).isTrue()
        assertThat(sak.rettighetsperiode.fom).isEqualTo(opprinneligStart)
    }

    @Test
    fun `delautomatisk kravvurdering er idempotent med samme referanser`() {
        val sak = opprettInMemorySak()
        val behandling = opprettFørstegangsbehandling(sak.id)
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 1, 1).atStartOfDay())
        val kontekst = flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
        }
        val stegMedManuellVurdering = kravSteg(sakService = sakServiceInMemory())

        stegMedManuellVurdering.utfør(kontekst)
        val førsteVurderinger = InMemoryKravRepository.hent(behandling.id).gjeldendeVurderinger()
        stegMedManuellVurdering.utfør(kontekst)
        val andreVurderinger = InMemoryKravRepository.hent(behandling.id).gjeldendeVurderinger()

        assertThat(andreVurderinger).isEqualTo(førsteVurderinger)
        assertThat(andreVurderinger.map { it.referanse }).containsExactlyInAnyOrderElementsOf(
            førsteVurderinger.map { it.referanse }
        )
    }

    @Test
    fun `delautomatisk kravvurdering bevarer saksbehandlers vurdering`() {
        val sak = opprettInMemorySak()
        val behandling = opprettFørstegangsbehandling(sak.id)
        val datoKrav = LocalDate.of(2024, 1, 1)
        val journalpostKrav = leggTilSøknad(behandling.id, sak.id, datoKrav.atStartOfDay())
        val manuellVurdering = manueltKrav(behandling.id, journalpostKrav, datoKrav)
        InMemoryKravRepository.lagre(behandling.id, setOf(manuellVurdering))
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 2, 1).atStartOfDay())
        val kontekst = flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
        }
        val stegMedManuellVurdering = kravSteg(sakService = sakServiceInMemory())

        stegMedManuellVurdering.utfør(kontekst)
        val vurderingerEtterFørsteKjøring = InMemoryKravRepository.hent(behandling.id).gjeldendeVurderinger()
        stegMedManuellVurdering.utfør(kontekst)
        val vurderingerEtterAndreKjøring = InMemoryKravRepository.hent(behandling.id).gjeldendeVurderinger()

        assertThat(vurderingerEtterFørsteKjøring).contains(manuellVurdering)
        assertThat(vurderingerEtterAndreKjøring).contains(manuellVurdering)
        assertThat(vurderingerEtterAndreKjøring).isEqualTo(vurderingerEtterFørsteKjøring)
    }

    @Test
    fun `rettighetsperioden følger sjuende ledd og vilkårene tilpasses når overstyringen endres`() {
        val sak = opprettInMemorySak(LocalDate.of(2025, 1, 1))
        val behandling = opprettFørstegangsbehandling(sak.id)
        val søknadsdato = LocalDate.of(2024, 1, 10)
        val overstyrtDato = LocalDate.of(2023, 1, 10)
        val journalpost = leggTilSøknad(behandling.id, sak.id, søknadsdato.atStartOfDay())
        val kravMedOverstyring = manueltKrav(
            behandling.id,
            journalpost,
            søknadsdato,
            OverstyrMuligRettFra(
                dato = overstyrtDato,
                årsak = OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere,
                begrunnelse = "Sjuende ledd",
            ),
        )
        InMemoryKravRepository.lagre(behandling.id, setOf(kravMedOverstyring))
        val stegMedManuellVurdering = kravSteg(sakService = sakServiceInMemory())
        val kontekst = flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
        }

        stegMedManuellVurdering.utfør(kontekst)

        assertThat(sak.rettighetsperiode.fom).isEqualTo(overstyrtDato)
        assertObligatoriskeVilkårDekker(behandling.id, Rettighetsperiode(overstyrtDato, Tid.MAKS))

        val kravUtenOverstyring = kravMedOverstyring.copy(
            opprettet = kravMedOverstyring.opprettet.plusSeconds(1),
            overstyrMuligRettFra = null,
            muligRettFra = søknadsdato,
        )
        InMemoryKravRepository.lagre(behandling.id, setOf(kravUtenOverstyring))
        stegMedManuellVurdering.utfør(kontekst)

        assertThat(sak.rettighetsperiode.fom).isEqualTo(søknadsdato)
        assertObligatoriskeVilkårDekker(behandling.id, Rettighetsperiode(søknadsdato, Tid.MAKS))
    }

    @Test
    fun `rettighetsperioden endres ikke når stønadsperiodevurderingen er kant i kant med Arena`() {
        val opprinneligStart = LocalDate.of(2025, 1, 1)
        val søknadsdato = LocalDate.of(2024, 1, 10)
        val sak = opprettInMemorySak(opprinneligStart)
        val behandling = opprettFørstegangsbehandling(sak.id)
        val journalpost = leggTilSøknad(behandling.id, sak.id, søknadsdato.atStartOfDay())
        val krav = manueltKrav(behandling.id, journalpost, søknadsdato)
        InMemoryKravRepository.lagre(behandling.id, setOf(krav))
        InMemoryStønadsperiodeRepository.lagre(
            behandling.id,
            setOf(
                StønadsperiodeVurdering(
                    referanse = krav.referanse,
                    opprettet = Instant.now(),
                    vurdertIBehandling = behandling.id,
                    vurdertAv = Bruker("Z123456"),
                    begrunnelse = "Kant i kant",
                    harHattOrdinærSiste52Uker = false,
                    harGjenværendeKvote = false,
                    relevantKravType = RelevantKravType.NY_STØNADSPERIODE,
                    startDato = søknadsdato,
                    kantIKant = KantIKantMedArena(KantIKantUtfall.KANT_I_KANT, arenaMaksdatoId = 1L),
                )
            ),
        )

        kravSteg(sakService = sakServiceInMemory()).utfør(flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
        })

        assertThat(sak.rettighetsperiode.fom).isEqualTo(opprinneligStart)
    }

    @Test
    fun `rettighetsperioden endres ikke når søknaden er trukket`() {
        val opprinneligStart = LocalDate.of(2025, 1, 1)
        val søknadsdato = LocalDate.of(2024, 1, 10)
        val sak = opprettInMemorySak(opprinneligStart)
        val behandling = opprettFørstegangsbehandling(sak.id)
        val journalpost = leggTilSøknad(behandling.id, sak.id, søknadsdato.atStartOfDay())
        InMemoryTrukketSøknadRepository.lagreTrukketSøknadVurdering(
            behandling.id,
            TrukketSøknadVurdering(
                journalpostId = journalpost,
                begrunnelse = "Søknaden er trukket",
                skalTrekkes = true,
                vurdertAv = Bruker("Z123456"),
                vurdert = Instant.now(),
                aarsak = AarsakTilTrekkSoknad.ANNET,
            ),
        )

        kravSteg(sakService = sakServiceInMemory()).utfør(flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
        })

        assertThat(sak.rettighetsperiode.fom).isEqualTo(opprinneligStart)
    }

    @Test
    fun `rettighetsperioden endres ikke når saken har et migrert krav`() {
        val opprinneligStart = LocalDate.of(2025, 1, 1)
        val migreringsdato = LocalDate.of(2024, 1, 8)
        val sak = opprettInMemorySak(opprinneligStart)
        val behandling = opprettFørstegangsbehandling(sak.id)
        val migrertKrav = RelevantMigrertKrav(
            referanse = Kravreferanse.ny(),
            vurdertAv = ARENA_MIGRERING_BRUKER,
            begrunnelse = "Migrert fra Arena",
            vurdertIBehandling = behandling.id,
            opprettet = Instant.now(),
            virkningstidspunktArena = LocalDate.of(2023, 1, 1),
            muligRettFra = migreringsdato,
            arenaSaksnummer = "2016-123456",
            rettighetstype = MigrertRettighetstype.ORDINÆR,
            resterendeKvoteOrdinær = 100,
        )
        InMemoryKravRepository.lagre(behandling.id, setOf(migrertKrav))
        leggTilSøknad(behandling.id, sak.id, LocalDate.of(2024, 2, 1).atStartOfDay())

        kravSteg(sakService = sakServiceInMemory()).utfør(flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
        })

        assertThat(sak.rettighetsperiode.fom).isEqualTo(opprinneligStart)
    }

    @Test
    fun `VURDER_KRAV forblir åpent når saksbehandlers vurderinger bryter K-reglene`() {
        val sak = opprettInMemorySak()
        val behandling = opprettFørstegangsbehandling(sak.id)
        val tidligsteDato = LocalDate.of(2024, 1, 10)
        val senereDato = LocalDate.of(2024, 2, 10)
        val tidligsteJournalpost = leggTilSøknad(behandling.id, sak.id, tidligsteDato.atStartOfDay())
        val senereJournalpost = leggTilSøknad(behandling.id, sak.id, senereDato.atStartOfDay())
        val tilleggsopplysning = Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = tidligsteJournalpost,
            vurdertAv = Bruker("Z123456"),
            begrunnelse = "Feilvurdert som tilleggsopplysning",
            vurdertIBehandling = behandling.id,
            opprettet = Instant.now(),
        )
        val senereKrav = manueltKrav(behandling.id, senereJournalpost, senereDato)
        InMemoryKravRepository.lagre(behandling.id, setOf(tilleggsopplysning, senereKrav))
        val avklaringsbehovService = avklaringsbehovServiceInMemory()
        val kravSteg = kravSteg(avklaringsbehovService = avklaringsbehovService)
        val kontekst = flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.FØRSTEGANGSBEHANDLING
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.VURDER_KRAV)
        }

        kravSteg.utfør(kontekst)
        val behov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.VURDER_KRAV)!!
        assertThat(behov.erÅpent()).isTrue()
        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .løsAvklaringsbehov(Definisjon.VURDER_KRAV, "Vurdert", Bruker("Z123456"))

        kravSteg.utfør(kontekst)

        assertThat(InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.VURDER_KRAV)!!.erÅpent()).isTrue()
    }

    @Test
    fun `toggle av bruker helautomatisk vurdering og lar rettighetsperioden være uendret`() {
        val opprinneligStart = LocalDate.of(2024, 1, 1)
        val søknadsdatoA = LocalDate.of(2022, 1, 10)
        val sak = opprettInMemorySak(opprinneligStart)
        val forrigeBehandling = opprettFørstegangsbehandling(sak.id)
        val behandling = opprettRevurdering(sak.id, forrigeBehandling.id)
        val journalpostA = leggTilSøknad(forrigeBehandling.id, sak.id, søknadsdatoA.atStartOfDay())
        val kravA = lagNyttKrav(
            forrigeBehandling.id,
            journalpostA,
            søknadsdatoA,
            OverstyrMuligRettFra(
                dato = LocalDate.of(2021, 1, 10),
                årsak = OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere,
                begrunnelse = "Overstyrt i forrige behandling",
            ),
        )
        InMemoryKravRepository.lagre(forrigeBehandling.id, setOf(kravA))
        InMemoryKravRepository.kopier(forrigeBehandling.id, behandling.id)
        val journalpostNy = leggTilSøknad(behandling.id, sak.id, LocalDate.of(2023, 1, 10).atStartOfDay())

        kravSteg(
            unleash = AlleAvskruddUnleash,
            sakService = sakServiceInMemory(),
        ).utfør(flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingType = VurderingType.REVURDERING
        })

        assertThat(InMemoryKravRepository.hent(behandling.id).gjeldendeVurderinger()
            .filterIsInstance<Tilleggsopplysning>().map { it.journalpostId }).contains(journalpostNy)
        assertThat(sak.rettighetsperiode.fom).isEqualTo(opprinneligStart)
    }

    private fun kravSteg(
        unleash: FakeUnleashBaseWithDefaultDisabled = KravManuellVurderingUnleash,
        avklaringsbehovService: AvklaringsbehovService = mockk(relaxed = true),
        sakService: SakService = this.sakService,
    ) = KravSteg(
        unleashGateway = unleash,
        kravRepository = InMemoryKravRepository,
        mottattDokumentRepository = InMemoryMottattDokumentRepository,
        avklaringsbehovService = avklaringsbehovService,
        sakRepository = InMemorySakRepository,
        sakService = sakService,
        arenaMigreringService = arenaMigreringService,
        avslag11_27Repository = InMemoryAvslag11_27Repository,
        stønadsperiodeRepository = InMemoryStønadsperiodeRepository,
        trukketSøknadService = TrukketSøknadService(InMemoryTrukketSøknadRepository),
        vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
    )

    private fun sakServiceInMemory() = SakService(InMemorySakRepository, InMemoryBehandlingRepository)

    private fun avklaringsbehovServiceInMemory() = AvklaringsbehovService(
        inMemoryRepositoryProvider,
        createGatewayProvider { register<TestAlleAvskruddUnleash>() },
    )

    private fun avslagFor(behandlingId: BehandlingId, krav: RelevantSøknadKrav) = Avslag11_27Vurdering(
        referanse = krav.referanse,
        vurdertIBehandling = behandlingId,
        opprettet = Instant.now(),
        vurdertAv = Bruker("Z123456"),
        begrunnelse = "Avslag etter § 11-27",
        harAnnenFullYtelse = false,
        skalAvslås1127 = true,
    )

    private fun manueltKrav(
        behandlingId: BehandlingId,
        journalpostId: JournalpostId,
        søknadsdato: LocalDate,
        overstyrMuligRettFra: OverstyrMuligRettFra? = null,
    ) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = journalpostId,
        vurdertAv = Bruker("Z123456"),
        begrunnelse = "Vurdert av saksbehandler",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.now(),
        søknadsdato = Søknadsdato(søknadsdato, SøknadsdatoÅrsak.SøknadMottatt, "Søknad mottatt"),
        overstyrMuligRettFra = overstyrMuligRettFra,
        muligRettFra = overstyrMuligRettFra?.dato ?: søknadsdato,
    )

    private fun assertObligatoriskeVilkårDekker(behandlingId: BehandlingId, periode: Rettighetsperiode) {
        val obligatoriskeVilkår = InMemoryVilkårsresultatRepository.hent(behandlingId)
            .alle()
            .filter { it.type.obligatorisk }

        assertThat(obligatoriskeVilkår.map { it.type })
            .containsExactlyInAnyOrderElementsOf(Vilkårtype.entries.filter { it.obligatorisk })
        assertThat(obligatoriskeVilkår).allSatisfy { vilkår ->
            assertThat(vilkår.vilkårsperioder().map { it.periode }).containsExactly(periode)
        }
    }

    private fun opprettFørstegangsbehandling(sakId: SakId) =
        InMemoryBehandlingRepository.opprettBehandling(
            sakId = sakId,
            typeBehandling = TypeBehandling.Førstegangsbehandling,
            forrigeBehandlingId = null,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                årsak = ÅrsakTilOpprettelse.SØKNAD,
            ),
        )

    private fun opprettRevurdering(sakId: SakId, forrigeBehandlingId: BehandlingId) =
        InMemoryBehandlingRepository.opprettBehandling(
            sakId = sakId,
            typeBehandling = TypeBehandling.Revurdering,
            forrigeBehandlingId = forrigeBehandlingId,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                årsak = ÅrsakTilOpprettelse.SØKNAD,
            ),
        )

    private fun leggTilSøknad(
        behandlingId: BehandlingId,
        sakId: SakId,
        mottattTidspunkt: LocalDateTime,
    ): JournalpostId {
        val referanse = InnsendingReferanse(InnsendingReferanse.Type.JOURNALPOST, UUID.randomUUID().toString())
        InMemoryMottattDokumentRepository.lagre(
            MottattDokument(
                referanse = referanse,
                sakId = sakId,
                behandlingId = behandlingId,
                mottattTidspunkt = mottattTidspunkt,
                type = InnsendingType.SØKNAD,
                kanal = Kanal.DIGITAL,
                strukturertDokument = null,
            )
        )
        return referanse.asJournalpostId
    }

    private fun leggTilLegeerklæring(behandlingId: BehandlingId, sakId: SakId, mottattTidspunkt: LocalDateTime) {
        InMemoryMottattDokumentRepository.lagre(
            MottattDokument(
                referanse = InnsendingReferanse(InnsendingReferanse.Type.JOURNALPOST, UUID.randomUUID().toString()),
                sakId = sakId,
                behandlingId = behandlingId,
                mottattTidspunkt = mottattTidspunkt,
                type = InnsendingType.LEGEERKLÆRING,
                kanal = Kanal.DIGITAL,
                strukturertDokument = null,
            )
        )
    }

    private fun lagNyttKrav(
        behandlingId: BehandlingId,
        journalpostId: JournalpostId,
        mottattDato: LocalDate,
        overstyrMuligRettFra: OverstyrMuligRettFra? = null,
    ) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = journalpostId,
        vurdertAv = SYSTEMBRUKER,
        begrunnelse = "Test",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.now(),
        søknadsdato = Søknadsdato(mottattDato, SøknadsdatoÅrsak.SøknadMottatt, begrunnelse = "Test"),
        overstyrMuligRettFra = overstyrMuligRettFra,
        muligRettFra = overstyrMuligRettFra?.dato ?: mottattDato,
    )
    
    private object AlleAvskruddUnleash : FakeUnleashBaseWithDefaultDisabled(emptyList())

    private object KravMigreringAutomatiskUnleash : FakeUnleashBaseWithDefaultDisabled(
        listOf(BehandlingsflytFeature.KravSteg, BehandlingsflytFeature.MigrererKravFraArenaAutomatisk)
    )

    /**
     * Unleash-fake som simulerer at manuell vurdering av krav er skrudd på for alle saker,
     * slik at KravSteg tar veien via when(vurderingType)-grenen (inkl. migrering fra Arena).
     */
    private object KravManuellVurderingUnleash : FakeUnleashBaseWithDefaultDisabled(
        listOf(BehandlingsflytFeature.KravSteg)
    ) {
        override fun isEnabled(featureToggle: FeatureToggle) =
            featureToggle == BehandlingsflytFeature.KravManuellVurdering || super.isEnabled(featureToggle)
    }
}
