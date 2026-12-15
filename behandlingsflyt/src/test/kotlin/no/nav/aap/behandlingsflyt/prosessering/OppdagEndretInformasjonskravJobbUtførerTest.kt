package no.nav.aap.behandlingsflyt.prosessering

import no.nav.aap.behandlingsflyt.behandling.vedtak.VedtakRepository
import no.nav.aap.behandlingsflyt.behandling.samordning.Ytelse
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskravkonstruktør
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonForhold
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonInformasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.gateway.TjenestePensjonGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningYtelseVurderingInformasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingPeriode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway.ForeldrepengerGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway.ForeldrepengerRequest
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway.ForeldrepengerResponse
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway.SykepengerGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway.SykepengerResponse
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway.UtbetaltePerioder
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.barnetillegg.BarnGateway
import no.nav.aap.barnetillegg.BarnInformasjonskrav
import no.nav.aap.barnetillegg.BarnInnhentingRespons
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway.GjenståendeSykedager
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway.GjenståendeSykedagerGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonsopphold
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdInformasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Oppholdstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Fødselsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonStatus
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Personopplysning
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningInformasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningMedHistorikk
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.uføre.Uføre
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.uføre.UføreInformasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.uføre.UføreRegisterGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.uføre.UføreSøknad
import no.nav.aap.behandlingsflyt.help.FakePdlGateway
import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.genererVilkårsresultat
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.sak
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Person
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.DummyBehandlingHendelseServiceFactory
import no.nav.aap.behandlingsflyt.test.fixedClock
import no.nav.aap.behandlingsflyt.test.august
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juli
import no.nav.aap.behandlingsflyt.test.november
import no.nav.aap.behandlingsflyt.test.oktober
import no.nav.aap.behandlingsflyt.test.september
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.motor.FlytJobbRepository
import no.nav.aap.motor.JobbType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Tag
import java.time.LocalDate
import java.time.LocalDateTime

@Tag("db")
class OppdagEndretInformasjonskravJobbUtførerTest {
    init {
        JobbType.leggTil(ProsesserBehandlingJobbUtfører)
    }

    private val periode = Periode(1 januar 2020, 1 januar 2021)

    object FakeBarnGateway : BarnGateway {
        var barnInnhentingRespons = BarnInnhentingRespons(
            registerBarn = emptyList(),
            oppgitteBarnFraPDL = emptyList(),
            saksbehandlerOppgitteBarnPDL = emptyList()
        )

        override fun hentBarn(
            person: Person,
            oppgitteBarnIdenter: List<Ident>,
            saksbehandlerOppgitteBarnIdenter: List<Ident>
        ) = barnInnhentingRespons
    }

    object FakeForeldrepengerGateway : ForeldrepengerGateway {
        var response = ForeldrepengerResponse(emptyList())
        override fun hentVedtakYtelseForPerson(request: ForeldrepengerRequest) = response
    }

    object FakeSykepengerGateway : SykepengerGateway {
        var sykepengerRespons = SykepengerResponse(emptyList())
        override fun hentGjenståendeSykedager(fødselsnummer: String): GjenståendeSykedager =
            GjenståendeSykedager(GjenståendeSykedagerGrunnlag.INGEN_SYKEPENGER_SISTE_26_UKER)


        override fun hentYtelseSykepenger(
            personidentifikatorer: Set<String>,
            fom: LocalDate,
            tom: LocalDate
        ): List<UtbetaltePerioder> {
            return sykepengerRespons.utbetaltePerioder
        }
    }

    object FakeTjenestePensjonGateway : TjenestePensjonGateway {
        override fun hentTjenestePensjon(ident: String): List<TjenestePensjonForhold> = emptyList()
    }

    object FakeUføreRegisterGateway : UføreRegisterGateway {
        var response: Set<Uføre> = emptySet()
        override fun innhentMedHistorikk(person: Person, fraDato: LocalDate) = response
        override fun hentÅpenUføreSøknad(person: Person): UføreSøknad? = null
    }

    object FakeInstitusjonsoppholdGateway : InstitusjonsoppholdGateway {
        var response: List<Institusjonsopphold> = emptyList()
        override fun innhent(person: Person) = response
        override fun hentDataForHendelse(oppholdId: Long): Institusjonsopphold {
            TODO("Not yet implemented")
        }
    }

    object FakePersonopplysningGateway : PersonopplysningGateway {
        override fun innhent(person: Person): Personopplysning = Personopplysning(
            fødselsdato = Fødselsdato(1 januar 1990),
            status = PersonStatus.bosatt,
            statsborgerskap = emptyList()
        )

        override fun innhentMedHistorikk(person: Person): PersonopplysningMedHistorikk {
            TODO("Not yet implemented")
        }
    }

    private val gatewayProvider = createGatewayProvider {
        register<FakeBarnGateway>()
        register<FakePdlGateway>()
        register<FakeForeldrepengerGateway>()
        register<FakeSykepengerGateway>()
        register<FakeTjenestePensjonGateway>()
        register<FakeUføreRegisterGateway>()
        register<FakeInstitusjonsoppholdGateway>()
        register<FakePersonopplysningGateway>()
        register<AlleAvskruddUnleash>()
        register<DummyBehandlingHendelseServiceFactory>()
    }

    companion object {
        private lateinit var dataSource: TestDataSource

        @BeforeAll
        @JvmStatic
        fun setup() {
            dataSource = TestDataSource()
        }

        @AfterAll
        @JvmStatic
        fun tearDown() = dataSource.close()
    }

    @BeforeEach
    fun nullstillRegisterdata() {
        FakeSykepengerGateway.sykepengerRespons = SykepengerResponse(emptyList())
        FakeForeldrepengerGateway.response = ForeldrepengerResponse(emptyList())
        FakeUføreRegisterGateway.response = emptySet()
        FakeInstitusjonsoppholdGateway.response = emptyList()
    }

    @Test
    fun `forlenget sykepengeperiode skal ikke opprette revurdering hvis periode ikke er dekket av vurderingen er før søknadsdatoen`() {
        val opprinneligePerioder = listOf(
            UtbetaltePerioder(1 juli 2026, 26 juli 2026, 50, null),
            UtbetaltePerioder(17 august 2026, 30 august 2026, 50, null),
            UtbetaltePerioder(31 august 2026, 30 september 2026, 100, null),
            UtbetaltePerioder(1 oktober 2026, 4 oktober 2026, 80, null),
            UtbetaltePerioder(12 oktober 2026, 26 oktober 2026, 80, null),
            UtbetaltePerioder(27 oktober 2026, 8 november 2026, 100, null)
        )
        val vurdering = SamordningVurderingGrunnlag(
            begrunnelse = "Samordning med sykepenger",
            vurderinger = setOf(
                SamordningVurdering(
                    ytelseType = Ytelse.SYKEPENGER,
                    vurderingPerioder = setOf(
                        SamordningVurderingPeriode(
                            periode = Periode(5 august 2026, 30 november 2026),
                            gradering = Prosent.`100_PROSENT`,
                            manuell = true
                        )
                    )
                )
            ),
            vurdertAv = Bruker("saksbehandler"),
            vurdertTidspunkt = LocalDateTime.of(2026, 11, 9, 12, 0)
        )
        FakeSykepengerGateway.sykepengerRespons = SykepengerResponse(opprinneligePerioder)
        val (sak, førstegangsbehandlingen) = settOppFørstegangsvurdering(5 august  2026, vurdering)
        FakeSykepengerGateway.sykepengerRespons = SykepengerResponse(
            opprinneligePerioder.dropLast(1) + opprinneligePerioder.last().copy(tom = 22 november 2026)
        )

        dataSource.transaction { connection ->
            val repositoryProvider = postgresRepositoryRegistry.provider(connection)
            OppdagEndretInformasjonskravJobbUtfører
                .konstruerMedKlokke(repositoryProvider, gatewayProvider, fixedClock(25 november 2026))
                .utfør(sak.id)

            val gjeldendeEllerÅpenBehandling = BehandlingService(repositoryProvider, gatewayProvider)
                .finnSisteGjeldendeEllerÅpneYtelsesbehandling(sak.id)!!
            assertThat(gjeldendeEllerÅpenBehandling.id).isEqualTo(førstegangsbehandlingen.id)
            assertThat(gjeldendeEllerÅpenBehandling.typeBehandling()).isEqualTo(TypeBehandling.Førstegangsbehandling)
            assertThat(gjeldendeEllerÅpenBehandling.vurderingsbehov().map { it.type })
                .doesNotContain(Vurderingsbehov.REVURDER_SAMORDNING_ANDRE_FOLKETRYGDYTELSER)
        }
    }

    @Test
    fun `oppretter ikke revurdering når hele sykepengeperioden er dekket av full samordning`() {
        val (førstegangsbehandlingen, sisteBehandling) = sjekkEndredeSykepengerMotFullSamordning(
            Periode(10 januar 2020, 20 januar 2020)
        )

        assertThat(sisteBehandling.id).isEqualTo(førstegangsbehandlingen.id)
    }

    @Test
    fun `oppretter ikke revurdering når bare delen før rettighetsperioden mangler samordning`() {
        val (førstegangsbehandlingen, sisteBehandling) = sjekkEndredeSykepengerMotFullSamordning(
            Periode(20 desember 2019, 20 januar 2020)
        )

        assertThat(sisteBehandling.id).isEqualTo(førstegangsbehandlingen.id)
    }

    @Test
    fun `oppretter revurdering når sykepengeperioden går en dag utover samordningen`() {
        val (førstegangsbehandlingen, sisteBehandling) = sjekkEndredeSykepengerMotFullSamordning(
            Periode(20 desember 2019, 21 januar 2020)
        )

        assertThat(sisteBehandling.id).isNotEqualTo(førstegangsbehandlingen.id)
        assertThat(sisteBehandling.vurderingsbehov().map { it.type })
            .containsExactly(Vurderingsbehov.REVURDER_SAMORDNING_ANDRE_FOLKETRYGDYTELSER)
    }

    @Test
    fun `oppretter revurdering når sykepengeperioden starter dagen etter samordningen`() {
        val (førstegangsbehandlingen, sisteBehandling) = sjekkEndredeSykepengerMotFullSamordning(
            Periode(21 januar 2020, 25 januar 2020)
        )

        assertThat(sisteBehandling.id).isNotEqualTo(førstegangsbehandlingen.id)
        assertThat(sisteBehandling.vurderingsbehov().map { it.type })
            .containsExactly(Vurderingsbehov.REVURDER_SAMORDNING_ANDRE_FOLKETRYGDYTELSER)
    }

    @Test
    fun `endring i register fører til revurdering og deduplisering av vurderingsbehov`() {
        val (sak, førstegangsbehandlingen) = settOppFørstegangsvurdering()

        dataSource.transaction { connection ->
            val repositoryProvider = postgresRepositoryRegistry.provider(connection)

            FakeSykepengerGateway.sykepengerRespons = SykepengerResponse(
                listOf(
                    UtbetaltePerioder(
                        fom = 10 januar 2020,
                        tom = 20 januar 2020,
                        grad = 100,
                        organisasjonsnummer = null
                    )
                )
            )
            FakeUføreRegisterGateway.response =
                setOf(
                    Uføre(
                        virkningstidspunkt = periode.fom,
                        uføregrad = Prosent.`100_PROSENT`,
                    )
                )
            FakeInstitusjonsoppholdGateway.response = listOf(
                Institusjonsopphold(
                    institusjonstype = Institusjonstype.FO,
                    kategori = Oppholdstype.A,
                    startdato = periode.fom,
                    sluttdato = periode.tom,
                    orgnr = "0".repeat(9),
                    institusjonsnavn = "hei"
                )
            )

            val klokke = fixedClock(sak.rettighetsperiode.fom.plusWeeks(2))

            OppdagEndretInformasjonskravJobbUtfører.konstruerMedKlokke(repositoryProvider, gatewayProvider, klokke)
                .utfør(førstegangsbehandlingen.sakId)

            val sisteYtelsesbehandling = BehandlingService(repositoryProvider, gatewayProvider)
                .finnSisteGjeldendeEllerÅpneYtelsesbehandling(førstegangsbehandlingen.sakId)!!
            assertThat(sisteYtelsesbehandling.id)
                .isNotEqualTo(førstegangsbehandlingen.id)
            assertThat(sisteYtelsesbehandling.vurderingsbehov()).hasSize(3)
            assertThat(sisteYtelsesbehandling.vurderingsbehov().toSet())
                .usingRecursiveComparison()
                .ignoringCollectionOrder()
                .ignoringFields("oppdatertTid")
                .isEqualTo(
                    setOf(
                        VurderingsbehovMedPeriode(Vurderingsbehov.REVURDER_SAMORDNING_ANDRE_FOLKETRYGDYTELSER),
                        VurderingsbehovMedPeriode(Vurderingsbehov.REVURDER_SAMORDNING_UFØRE),
                        VurderingsbehovMedPeriode(Vurderingsbehov.INSTITUSJONSOPPHOLD),
                    )
                )
            assertThat(sisteYtelsesbehandling.typeBehandling())
                .isEqualTo(TypeBehandling.Revurdering)

            val jobber = repositoryProvider.provide<FlytJobbRepository>()
                .hentJobberForBehandling(sisteYtelsesbehandling.id.toLong())
                .filter { it.type() == ProsesserBehandlingJobbUtfører.type }
            assertThat(jobber).isNotEmpty
        }
    }

    @Test
    fun `ingen endring i register fører til ingen ny revurdering`() {
        val (sak, førstegangsbehandlingen) = settOppFørstegangsvurdering()
        val klokke = fixedClock(sak.rettighetsperiode.fom.plusWeeks(2))

        dataSource.transaction { connection ->
            val repositoryProvider = postgresRepositoryRegistry.provider(connection)

            val oppdagEndretInformasjonskravJobbUtfører = OppdagEndretInformasjonskravJobbUtfører.konstruerMedKlokke(
                repositoryProvider = repositoryProvider,
                gatewayProvider = gatewayProvider,
                klokke = klokke
            )

            oppdagEndretInformasjonskravJobbUtfører.utfør(førstegangsbehandlingen.sakId)

            val sisteYtelsesbehandling = BehandlingService(repositoryProvider, gatewayProvider)
                .finnSisteGjeldendeEllerÅpneYtelsesbehandling(førstegangsbehandlingen.sakId)
            assertThat(sisteYtelsesbehandling?.id)
                .isEqualTo(førstegangsbehandlingen.id)
        }
    }

    private fun sjekkEndredeSykepengerMotFullSamordning(sykepengeperiode: Periode): Pair<Behandling, Behandling> {
        val vurdering = SamordningVurderingGrunnlag(
            begrunnelse = "Samordning med sykepenger",
            vurderinger = setOf(
                SamordningVurdering(
                    ytelseType = Ytelse.SYKEPENGER,
                    vurderingPerioder = setOf(
                        SamordningVurderingPeriode(
                            periode = Periode(1 januar 2020, 20 januar 2020),
                            gradering = Prosent.`100_PROSENT`,
                            manuell = true
                        )
                    )
                )
            ),
            vurdertAv = Bruker("saksbehandler"),
            vurdertTidspunkt = LocalDateTime.of(2020, 1, 1, 12, 0)
        )
        val (sak, førstegangsbehandlingen) = settOppFørstegangsvurdering(samordningVurdering = vurdering)
        FakeSykepengerGateway.sykepengerRespons = SykepengerResponse(
            listOf(UtbetaltePerioder(sykepengeperiode.fom, sykepengeperiode.tom, 70, null))
        )

        val sisteBehandling = dataSource.transaction { connection ->
            val repositoryProvider = postgresRepositoryRegistry.provider(connection)
            OppdagEndretInformasjonskravJobbUtfører
                .konstruerMedKlokke(repositoryProvider, gatewayProvider, fixedClock(25 januar 2020))
                .utfør(sak.id)

            BehandlingService(repositoryProvider, gatewayProvider)
                .finnSisteGjeldendeEllerÅpneYtelsesbehandling(sak.id)!!
        }
        return Pair(førstegangsbehandlingen, sisteBehandling)
    }

    private fun settOppFørstegangsvurdering(
        søknadsdato: LocalDate = periode.fom,
        samordningVurdering: SamordningVurderingGrunnlag? = null
    ): Pair<Sak, Behandling> {
        return dataSource.transaction { connection ->
            val repositoryProvider = postgresRepositoryRegistry.provider(connection)
            val sak = sak(connection, søknadsdato)
            val førstegangsbehandlingen = finnEllerOpprettBehandling(connection, sak)

            val kontekst = flytKontekstMedPerioder {
                this.behandling = førstegangsbehandlingen
                this.rettighetsperiode = sak.rettighetsperiode
                this.vurderingsbehovRelevanteForSteg = emptySet()
            }

            fun klargjørInformasjonskrav(informasjonskrav: List<Informasjonskravkonstruktør>) {
                informasjonskrav.forEach {
                    val krav = it.konstruer(repositoryProvider, gatewayProvider)
                    val input = krav.klargjør(kontekst)
                    val data = krav.hentData(input)
                    krav.oppdater(input, data, kontekst)
                }
            }

            listOf(
                BarnInformasjonskrav,
                SamordningYtelseVurderingInformasjonskrav,
                TjenestePensjonInformasjonskrav,
                UføreInformasjonskrav,
                InstitusjonsoppholdInformasjonskrav,
                PersonopplysningInformasjonskrav
            ).let(::klargjørInformasjonskrav)

            if (samordningVurdering != null) {
                repositoryProvider.provide<SamordningVurderingRepository>()
                    .lagreVurderinger(førstegangsbehandlingen.id, samordningVurdering)
            }

            repositoryProvider.provide<VilkårsresultatRepository>().lagre(
                førstegangsbehandlingen.id,
                genererVilkårsresultat(Periode(sak.rettighetsperiode.fom, Tid.MAKS))

            )
            repositoryProvider.provide<VedtakRepository>()
                .lagre(førstegangsbehandlingen.id, LocalDateTime.now(), LocalDate.now())
            repositoryProvider.provide<BehandlingRepository>()
                .oppdaterBehandlingStatus(førstegangsbehandlingen.id, Status.AVSLUTTET)
            Pair(sak, førstegangsbehandlingen)
        }
    }
}