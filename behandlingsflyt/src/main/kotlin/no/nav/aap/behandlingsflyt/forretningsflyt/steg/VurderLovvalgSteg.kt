package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovMetadataUtleder
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.behandling.lovvalg.MedlemskapLovvalgRegisterGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.MedlemskapLovvalgFaktagrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderingerImpl
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.BeregnLovvalgDelvurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.LovvalgDelvurderingRepository
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.LovvalgDelvurderingerSporingGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.LovvalgDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.kanVurderesAutomatiskTidslinje
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.Medlemskapvilkåret
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForLovvalgMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.utenlandsopphold.OppgittUtenlandsopplysningerRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.LovvalgMedlemskapRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.gjeldendeVurderinger
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.NyeStønadsperioder
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
import no.nav.aap.behandlingsflyt.flyt.steg.BehandlingSteg
import no.nav.aap.behandlingsflyt.flyt.steg.FlytSteg
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.StegResultat
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.etterlevelse.sporing.SporingService
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.LocalDate
import kotlin.lazy

class VurderLovvalgSteg private constructor(
    private val vilkårsresultatRepository: VilkårsresultatRepository,
    private val personopplysningRepository: PersonopplysningRepository,
    private val lovvalgMedlemskapRepository: LovvalgMedlemskapRepository,
    private val oppgittUtenlandsopplysningerRepository: OppgittUtenlandsopplysningerRepository,
    private val tidligereVurderinger: TidligereVurderinger,
    private val avklaringsbehovService: AvklaringsbehovService,
    private val lovvalgDelvurderingRepository: LovvalgDelvurderingRepository,
    private val stønadsperiodeRepository: StønadsperiodeRepository,
    private val kravRepository: KravRepository,
    private val behandlingRepository: BehandlingRepository,
    private val sporingService: SporingService,
    private val unleashGateway: UnleashGateway
) : BehandlingSteg, AvklaringsbehovMetadataUtleder {
    private val kravsjekk = NyeStønadsperioder(kravRepository, stønadsperiodeRepository)

    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        vilkårsresultatRepository = repositoryProvider.provide(),
        personopplysningRepository = repositoryProvider.provide(),
        lovvalgMedlemskapRepository = repositoryProvider.provide(),
        oppgittUtenlandsopplysningerRepository = repositoryProvider.provide(),
        tidligereVurderinger = TidligereVurderingerImpl(repositoryProvider, gatewayProvider),
        avklaringsbehovService = AvklaringsbehovService(repositoryProvider, gatewayProvider),
        lovvalgDelvurderingRepository = repositoryProvider.provide(),
        stønadsperiodeRepository = repositoryProvider.provide(),
        kravRepository = repositoryProvider.provide(),
        behandlingRepository = repositoryProvider.provide(),
        sporingService = SporingService(repositoryProvider, gatewayProvider),
        unleashGateway = gatewayProvider.provide()
    )

    override fun utfør(kontekst: FlytKontekstMedPerioder): StegResultat {
        val registerGrunnlag = lazy { hentRegisterGrunnlag(kontekst.sakId, kontekst.behandlingId) }
        opprettDelvurderinger(kontekst, registerGrunnlag)

        val tvingerAvklaringsbehov = vurderingsbehovSomTvingerAvklaringsbehov()  // med MOTTATT_SØKNAD
        avklaringsbehovService.oppdaterAvklaringsbehovForPeriodisertYtelsesvilkårTilstrekkeligVurdert(
            kontekst = kontekst,
            definisjon = Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP,
            tvingerAvklaringsbehov = tvingerAvklaringsbehov,
            nårVurderingErRelevant = ::nårVurderingErRelevant,
            perioderSomIkkeErTilstrekkeligVurdert = ::perioderSomIkkeErTilstrekkeligVurdert,
            tilbakestillGrunnlag = { tilbakestillVurderinger(kontekst) },
        )

        when (kontekst.vurderingType) {
            VurderingType.FØRSTEGANGSBEHANDLING,
            VurderingType.MIGRER_RETTIGHETSPERIODE,
            VurderingType.MIGERING_FRA_ARENA,
            VurderingType.REVURDERING -> {
                val vilkårsresultat = vilkårsresultatRepository.hent(kontekst.behandlingId)
                // Manuelle vurderinger hentes på nytt da de kan ha blitt tilbakestilt
                val faktagrunnlag = MedlemskapLovvalgFaktagrunnlag(
                    register = registerGrunnlag.value,
                    delvurderinger = lovvalgDelvurderingRepository.hentAlle(kontekst.behandlingId),
                    manuelleVurderinger = hentManuelleVurderinger(kontekst.behandlingId),
                )
                Medlemskapvilkåret(vilkårsresultat, kontekst.rettighetsperiode)
                    .vurder(faktagrunnlag)
                vilkårsresultatRepository.lagre(kontekst.behandlingId, vilkårsresultat)
            }

            VurderingType.EFFEKTUER_AKTIVITETSPLIKT,
            VurderingType.EFFEKTUER_AKTIVITETSPLIKT_11_9,
            VurderingType.UTVID_VEDTAKSLENGDE,
            VurderingType.MELDEKORT,
            VurderingType.AUTOMATISK_BREV,
            VurderingType.G_REGULERING,
            VurderingType.OVERGANG_UFORE_STANS,
            VurderingType.IKKE_RELEVANT -> {
                /* noop */
            }
        }


        return Fullført
    }

    private fun opprettDelvurderinger(
        kontekst: FlytKontekstMedPerioder,
        registerGrunnlag: Lazy<MedlemskapLovvalgRegisterGrunnlag>
    ) {
        when (kontekst.vurderingType) {
            VurderingType.FØRSTEGANGSBEHANDLING,
            VurderingType.MIGRER_RETTIGHETSPERIODE,
            VurderingType.MIGERING_FRA_ARENA,
            VurderingType.REVURDERING -> {
                if (tidligereVurderinger.harBehandlingsgrunnlag(kontekst, type())) {
                    oppdaterDelvurderinger(kontekst, registerGrunnlag)
                }
            }

            else -> {
                /* noop */
            }
        }
    }

    /**
     * Utleder og lagrer delvurderinger for de relevante datoene med sporing, se [BeregnLovvalgDelvurderinger]
     * for reglene om gjenbruk og ny beregning.
     */
    private fun oppdaterDelvurderinger(
        kontekst: FlytKontekstMedPerioder,
        registerGrunnlag: Lazy<MedlemskapLovvalgRegisterGrunnlag>
    ) {
        val relevanteDatoer = utledRelevanteDatoer(kontekst).sorted()

        // Sporbar kode skal ikke lese fra repositories, så alt den trenger hentes her og sendes inn som grunnlag
        val grunnlag = LovvalgDelvurderingerSporingGrunnlag(
            behandlingId = kontekst.behandlingId,
            relevanteDatoer = relevanteDatoer,
            forrigeBehandlingsVurderinger = kontekst.forrigeBehandlingId
                ?.let { lovvalgDelvurderingRepository.hentAlle(it) }
                .orEmpty(),
            eksisterendeVurderinger = lovvalgDelvurderingRepository.hentAlle(kontekst.behandlingId),
            register = registerGrunnlag.value,
            rettighetsperiodeTom = kontekst.rettighetsperiode.tom,
        )

        // Sporingen lagrer også resultatet via lovvalgDelvurderingRepository
        sporingService.kjørMedSporing(
            behandling = behandlingRepository.hent(kontekst.behandlingId),
            sporbar = BeregnLovvalgDelvurderinger,
            sporbartResultatRepo = lovvalgDelvurderingRepository,
            grunnlag = grunnlag,
        )
    }

    /**
     * Startdatoene til gjeldende stønadsperioder. Faller tilbake til rettighetsperiodens start
     * når ingen stønadsperioder er vurdert.
     */
    private fun utledRelevanteDatoer(kontekst: FlytKontekstMedPerioder): Set<LocalDate> {
        val gjeldendeKravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId)
        val gjeldendeStønadsperiodeGrunnlag = stønadsperiodeRepository.hentHvisEksisterer(kontekst.behandlingId)
        requireNotNull(gjeldendeKravGrunnlag)
        requireNotNull(gjeldendeStønadsperiodeGrunnlag)

        val relevanteStønadsperiodeDatoer = gjeldendeStønadsperiodeGrunnlag
            .tilTidslinje(gjeldendeKravGrunnlag)
            .segmenter()
            .filter {
                it.verdi.relevantKravType in setOf(
                    RelevantKravType.NY_STØNADSPERIODE,
                    RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR,
                    RelevantKravType.MIGRERT_STØNADSPERIODE,
                )
            }
            .map { it.verdi.startDato }
            .toSet()

        return relevanteStønadsperiodeDatoer.ifEmpty { setOf(kontekst.rettighetsperiode.fom) }
    }

    private fun perioderSomIkkeErTilstrekkeligVurdert (
        kontekst: FlytKontekstMedPerioder,
    ): Set<Periode> {
        val relevantTidslinje = nårVurderingErRelevant(kontekst)
        val kanVurderesAutomatiskTidslinje = lovvalgDelvurderingRepository.hentAlle(kontekst.behandlingId).kanVurderesAutomatiskTidslinje()
        val manuelleVurderinger = hentManuelleVurderinger(kontekst.behandlingId).gjeldendeVurderinger()

        val manglerManuellVurdering = Tidslinje.map3(relevantTidslinje, manuelleVurderinger, kanVurderesAutomatiskTidslinje) { relevant, manuellVurdering, automatiskVurdering ->
            relevant == true && manuellVurdering == null && automatiskVurdering != true
        }

        // En manuell vurdering fra et tidligere krav gjelder til Tid.MAKS og dekker dermed også en ny stønadsperiode.
        // Den nye stønadsperioden må ha en egen vurdering, med mindre den kan vurderes automatisk.
        val nyeStønadsperioder = kravsjekk.sidenForrigeBehandling(
            behandlingId = kontekst.behandlingId,
            forrigeBehandlingId = kontekst.forrigeBehandlingId,
            rettighetsperiode = kontekst.rettighetsperiode,
            definisjon = Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP,
        )
        val manglerVurderingForNyStønadsperiode = Tidslinje.map3(
            relevantTidslinje,
            kanVurderesAutomatiskTidslinje,
            kravsjekk.udekketAvManuellVurdering(nyeStønadsperioder, manuelleVurderinger),
        ) { relevant, automatiskVurdering, udekket ->
            relevant == true && automatiskVurdering != true && udekket == true
        }

        return Tidslinje.map2(manglerManuellVurdering, manglerVurderingForNyStønadsperiode) { a, b ->
            a == true || b == true
        }.filter { it.verdi }.perioder().toSet()
    }

    override fun nårVurderingErRelevant(kontekst: FlytKontekstMedPerioder): Tidslinje<Boolean> {
        val tidligereVurderingsutfall = tidligereVurderinger.behandlingsutfall(kontekst, type())
        val kanVurderesAutomatiskTidslinje = lovvalgDelvurderingRepository.hentAlle(kontekst.behandlingId).kanVurderesAutomatiskTidslinje()

        val forrigeHaddeAvslagPåLovvalg = kontekst.forrigeBehandlingId?.let { forrigeId ->
            vilkårsresultatRepository.hent(forrigeId)
                .finnVilkår(Vilkårtype.LOVVALG)
                .vilkårsperioder()
                .lastOrNull()?.erOppfylt() == false
        } ?: false

        val tvingerRelevans = kontekst.vurderingsbehovRelevanteForSteg.any {
            it in vurderingsbehovSomGjørAtRevurderingSkalTvinges()
        } || (forrigeHaddeAvslagPåLovvalg && Vurderingsbehov.MOTTATT_SØKNAD in kontekst.vurderingsbehovRelevanteForSteg)

        return Tidslinje.zip2(tidligereVurderingsutfall, kanVurderesAutomatiskTidslinje)
            .mapValue { (behandlingsutfall, automatiskVilkårsvurderingLovvalg) ->
                val automatiskIkkeOppfylt = automatiskVilkårsvurderingLovvalg != true
                when (behandlingsutfall) {
                    null -> false
                    TidligereVurderinger.IkkeBehandlingsgrunnlag -> false
                    is TidligereVurderinger.UunngåeligAvslag -> false
                    is TidligereVurderinger.PotensieltOppfylt -> automatiskIkkeOppfylt || tvingerRelevans
                }
            }

    }


    private fun vurderingsbehovSomGjørAtRevurderingSkalTvinges(): Set<Vurderingsbehov> =
        setOf(
            Vurderingsbehov.REVURDER_LOVVALG,
            Vurderingsbehov.LOVVALG_OG_MEDLEMSKAP,
        )

    private fun tilbakestillVurderinger(
        kontekst: FlytKontekstMedPerioder,
    ) {
        val forrigeVurderinger = kontekst.forrigeBehandlingId?.let { forrigeBehandlingId ->
            lovvalgMedlemskapRepository.hentHvisEksisterer(forrigeBehandlingId)
                ?.vurderinger
        } ?: emptyList()

        if (forrigeVurderinger.toSet() != hentManuelleVurderinger(kontekst.behandlingId).toSet()) {
            lovvalgMedlemskapRepository.lagreVurderinger(
                kontekst.behandlingId,
                forrigeVurderinger,
            )
        }
    }

    private fun vurderingsbehovSomTvingerAvklaringsbehov(): Set<Vurderingsbehov> =
        setOf(Vurderingsbehov.REVURDER_LOVVALG, Vurderingsbehov.LOVVALG_OG_MEDLEMSKAP, Vurderingsbehov.MOTTATT_SØKNAD)

    private fun hentManuelleVurderinger(behandlingId: BehandlingId): List<ManuellVurderingForLovvalgMedlemskap> {
        return lovvalgMedlemskapRepository.hentHvisEksisterer(behandlingId)?.vurderinger.orEmpty()
    }

    private fun hentRegisterGrunnlag(sakId: SakId, behandlingId: BehandlingId): MedlemskapLovvalgRegisterGrunnlag {
        val medlemskapArbeidInntektGrunnlag =
            lovvalgMedlemskapRepository.hentHvisEksisterer(behandlingId)
        val oppgittUtenlandsOppholdGrunnlag =
            oppgittUtenlandsopplysningerRepository.hentOppgittUtenlandsOppholdHvisEksisterer(behandlingId)
                ?: oppgittUtenlandsopplysningerRepository.hentSistRelevanteOppgitteUtenlandsOppholdHvisEksisterer(sakId)

        val brukerPersonopplysning = personopplysningRepository.hentBrukerPersonOpplysningHvisEksisterer(behandlingId)

        return MedlemskapLovvalgRegisterGrunnlag.fra(
            medlemskapArbeidInntektGrunnlag,
            brukerPersonopplysning,
            oppgittUtenlandsOppholdGrunnlag,
            vurderBosattStatusOgNorskStatsborgerskap =
                unleashGateway.isEnabled(BehandlingsflytFeature.BosattStatsborgerskapGjennomslipp),
        )
    }

    override val stegType = type()

    companion object : FlytSteg {
        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): VurderLovvalgSteg {
            return VurderLovvalgSteg(repositoryProvider, gatewayProvider)
        }

        override fun type(): StegType {
            return StegType.VURDER_LOVVALG
        }
    }
}
