package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.arena.ArenaMigreringMapper
import no.nav.aap.behandlingsflyt.arena.ArenaMigreringService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovMetadataUtleder
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.behandling.lovvalg.ForutgåendeMedlemskapFaktaGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderingerImpl
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.BeregnForutgåendeDelvurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingRepository
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerSporingGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeMedlemskapvilkåret
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.kanVurderesAutomatiskTidslinje
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.ForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.utenlandsopphold.OppgittUtenlandsopplysningerRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningForutgåendeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.NyeStønadsperioder
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
import no.nav.aap.behandlingsflyt.flyt.steg.BehandlingSteg
import no.nav.aap.behandlingsflyt.flyt.steg.FlytSteg
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.MigrerVurderingFraArena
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
import no.nav.aap.komponenter.tidslinje.orEmpty
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.LocalDate

class VurderForutgåendeMedlemskapSteg private constructor(
    private val vilkårsresultatRepository: VilkårsresultatRepository,
    private val forutgåendeMedlemskapRepository: ForutgåendeMedlemskapRepository,
    private val oppgittUtenlandsopplysningerRepository: OppgittUtenlandsopplysningerRepository,
    private val personopplysningForutgåendeRepository: PersonopplysningForutgåendeRepository,
    private val sykdomRepository: SykdomRepository,
    private val tidligereVurderinger: TidligereVurderinger,
    private val avklaringsbehovService: AvklaringsbehovService,
    private val forutgåendeDelvurderingRepository: ForutgåendeDelvurderingRepository,
    private val stønadsperiodeRepository: StønadsperiodeRepository,
    private val kravRepository: KravRepository,
    private val behandlingRepository: BehandlingRepository,
    private val sporingService: SporingService,
    private val arenaMigreringService: ArenaMigreringService,
    private val unleashGateway: UnleashGateway,
) : BehandlingSteg, AvklaringsbehovMetadataUtleder, MigrerVurderingFraArena {
    private val kravsjekk = NyeStønadsperioder(kravRepository, stønadsperiodeRepository)

    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        vilkårsresultatRepository = repositoryProvider.provide(),
        forutgåendeMedlemskapRepository = repositoryProvider.provide(),
        oppgittUtenlandsopplysningerRepository = repositoryProvider.provide(),
        personopplysningForutgåendeRepository = repositoryProvider.provide(),
        sykdomRepository = repositoryProvider.provide(),
        tidligereVurderinger = TidligereVurderingerImpl(repositoryProvider, gatewayProvider),
        avklaringsbehovService = AvklaringsbehovService(repositoryProvider, gatewayProvider),
        forutgåendeDelvurderingRepository = repositoryProvider.provide(),
        stønadsperiodeRepository = repositoryProvider.provide(),
        kravRepository = repositoryProvider.provide(),
        behandlingRepository = repositoryProvider.provide(),
        sporingService = SporingService(repositoryProvider, gatewayProvider),
        arenaMigreringService = ArenaMigreringService(repositoryProvider, gatewayProvider),
        unleashGateway = gatewayProvider.provide(),
    )

    override fun utfør(kontekst: FlytKontekstMedPerioder): StegResultat {
        if (kontekst.erMigreringFraArena()
            && unleashGateway.isEnabled(BehandlingsflytFeature.MigrererForutgaaendeMedlemskapFraArenaAutomatisk)
            && !harYrkesskadeSammenheng(kontekst)
            && nårVurderingErRelevant(kontekst).any { it }
        ) {
            migrerVurderingFraArena(kontekst)
        }

        val grunnlag = lazy { hentGrunnlag(kontekst.sakId, kontekst.behandlingId) }
        opprettDelvurderinger(kontekst, grunnlag)

        avklaringsbehovService.oppdaterAvklaringsbehovForPeriodisertYtelsesvilkårTilstrekkeligVurdert(
            definisjon = Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP,
            tvingerAvklaringsbehov = setOf(Vurderingsbehov.REVURDER_MEDLEMSKAP, Vurderingsbehov.FORUTGAENDE_MEDLEMSKAP),
            nårVurderingErRelevant = ::nårVurderingErRelevant,
            perioderSomIkkeErTilstrekkeligVurdert = ::perioderSomIkkeErTilstrekkeligVurdert,
            gjeldendeVurderinger = {
                forutgåendeMedlemskapRepository.hentHvisEksisterer(kontekst.behandlingId)
                    ?.gjeldendeVurderinger()
                    .orEmpty()
            },
            kontekst = kontekst,
            tilbakestillGrunnlag = { tilbakestillGrunnlagNy(kontekst, grunnlag.value.manuelleVurderinger) },
        )

        when (kontekst.vurderingType) {
            VurderingType.FØRSTEGANGSBEHANDLING,
            VurderingType.MIGRER_RETTIGHETSPERIODE,
            VurderingType.MIGERING_FRA_ARENA,
            VurderingType.REVURDERING -> {
                // Hent grunnlag på nytt da det kan ha blitt tilbakestilt
                val grunnlag = hentGrunnlag(kontekst.sakId, kontekst.behandlingId)
                vurderVilkår(kontekst, grunnlag)
            }

            VurderingType.EFFEKTUER_AKTIVITETSPLIKT,
            VurderingType.EFFEKTUER_AKTIVITETSPLIKT_11_9,
            VurderingType.MELDEKORT,
            VurderingType.UTVID_VEDTAKSLENGDE,
            VurderingType.AUTOMATISK_BREV,
            VurderingType.G_REGULERING,
            VurderingType.OVERGANG_UFORE_STANS,
            VurderingType.IKKE_RELEVANT -> {
            }
        }

        return Fullført
    }

    private fun tilbakestillGrunnlagNy(
        kontekst: FlytKontekstMedPerioder,
        eksisterendeVurderinger: List<ManuellVurderingForForutgåendeMedlemskap>
    ) {
        val forrigeVurderinger = kontekst.forrigeBehandlingId?.let { forrigeBehandlingId ->
            forutgåendeMedlemskapRepository.hentHvisEksisterer(forrigeBehandlingId)
                ?.vurderinger
        } ?: emptyList()

        if (forrigeVurderinger.toSet() != eksisterendeVurderinger.toSet()) {
            forutgåendeMedlemskapRepository.lagreVurderinger(
                kontekst.behandlingId,
                forrigeVurderinger,
            )
        }
    }

    private fun opprettDelvurderinger(
        kontekst: FlytKontekstMedPerioder,
        grunnlag: Lazy<ForutgåendeMedlemskapFaktaGrunnlag>,
    ) {
        when (kontekst.vurderingType) {
            VurderingType.FØRSTEGANGSBEHANDLING,
            VurderingType.MIGRER_RETTIGHETSPERIODE,
            VurderingType.MIGERING_FRA_ARENA,
            VurderingType.REVURDERING -> {
                if (tidligereVurderinger.harBehandlingsgrunnlag(kontekst, type())) {
                    oppdaterDelvurderinger(kontekst, grunnlag)
                }
            }

            VurderingType.EFFEKTUER_AKTIVITETSPLIKT,
            VurderingType.EFFEKTUER_AKTIVITETSPLIKT_11_9,
            VurderingType.MELDEKORT,
            VurderingType.UTVID_VEDTAKSLENGDE,
            VurderingType.AUTOMATISK_BREV,
            VurderingType.G_REGULERING,
            VurderingType.OVERGANG_UFORE_STANS,
            VurderingType.IKKE_RELEVANT -> {
            }
        }
    }

    private fun oppdaterDelvurderinger(
        kontekst: FlytKontekstMedPerioder,
        faktaGrunnlag: Lazy<ForutgåendeMedlemskapFaktaGrunnlag>,
    ) {
        val relevanteDatoer = utledRelevanteDatoer(kontekst)
        val grunnlag = ForutgåendeDelvurderingerSporingGrunnlag(
            behandlingId = kontekst.behandlingId,
            relevanteDatoer = relevanteDatoer,
            forrigeBehandlingsVurderinger = kontekst.forrigeBehandlingId
                ?.let { forrigeBehandlingId -> forutgåendeDelvurderingRepository.hentAlle(forrigeBehandlingId) }
                .orEmpty(),
            eksisterendeVurderinger = forutgåendeDelvurderingRepository.hentAlle(kontekst.behandlingId),
            register = faktaGrunnlag.value.register,
        )

        sporingService.kjørMedSporing(
            behandling = behandlingRepository.hent(kontekst.behandlingId),
            sporbar = BeregnForutgåendeDelvurderinger,
            sporbartResultatRepo = forutgåendeDelvurderingRepository,
            grunnlag = grunnlag,
        )
    }

    private fun utledRelevanteDatoer(kontekst: FlytKontekstMedPerioder): List<LocalDate> {
        val stønadsperiodeGrunnlag = requireNotNull(stønadsperiodeRepository.hentHvisEksisterer(kontekst.behandlingId)) {
            "Mangler stønadsperiodegrunnlag for behandling ${kontekst.behandlingId}"
        }
        val kravGrunnlag = requireNotNull(kravRepository.hentHvisEksisterer(kontekst.behandlingId)) {
            "Mangler kravgrunnlag for behandling ${kontekst.behandlingId}"
        }
        val relevanteDatoer = stønadsperiodeGrunnlag
            .gjeldendeVurderingerForGjeldendeKrav(kravGrunnlag)
            .filter {
                it.relevantKravType in setOf(
                    RelevantKravType.NY_STØNADSPERIODE,
                    RelevantKravType.MIGRERT_STØNADSPERIODE,
                )
            }
            .map { it.startDato }
            .distinct()
            .sorted()

        require(relevanteDatoer.isNotEmpty()) {
            "Må ha minst ett relevant krav å vurdere forutgående medlemskap for behandling ${kontekst.behandlingId}"
        }

        return relevanteDatoer
    }

    private fun perioderSomIkkeErTilstrekkeligVurdert (
        kontekst: FlytKontekstMedPerioder,
    ): Set<Periode> {
        val grunnlag = hentGrunnlag(kontekst.sakId, kontekst.behandlingId)
        val relevantTidslinje = nårVurderingErRelevant(kontekst)
        val automatiskVilkårsvurderingLovvalg = automatiskOppfylt(kontekst, grunnlag)
        val manuelleVurderinger = grunnlag.gjeldendeManuelleVurderinger().orEmpty()

        val manglerManuellVurdering = Tidslinje.map3(relevantTidslinje, manuelleVurderinger, automatiskVilkårsvurderingLovvalg) { relevant, manuellVurdering, automatiskVurdering ->
            relevant == true && manuellVurdering == null && automatiskVurdering != true
        }

        // En manuell vurdering fra et tidligere krav gjelder til Tid.MAKS og dekker dermed også en ny stønadsperiode.
        // Den nye stønadsperioden må ha en egen vurdering, med mindre den er automatisk oppfylt.
        val nyeStønadsperioder = kravsjekk.sidenForrigeBehandling(
            behandlingId = kontekst.behandlingId,
            forrigeBehandlingId = kontekst.forrigeBehandlingId,
            rettighetsperiode = kontekst.rettighetsperiode,
            definisjon = Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP,
        )
        val manglerVurderingForNyStønadsperiode = Tidslinje.map3(
            relevantTidslinje,
            automatiskVilkårsvurderingLovvalg,
            kravsjekk.udekketAvManuellVurdering(nyeStønadsperioder, manuelleVurderinger),
        ) { relevant, automatiskVurdering, udekket ->
            relevant == true && automatiskVurdering != true && udekket == true
        }

        return Tidslinje.map2(manglerManuellVurdering, manglerVurderingForNyStønadsperiode) { a, b ->
            a == true || b == true
        }.filter { it.verdi }.perioder().toSet()
    }

    private fun harYrkesskadeSammenheng(kontekst: FlytKontekstMedPerioder): Boolean {
        val sykdomGrunnlag = sykdomRepository.hentHvisEksisterer(kontekst.behandlingId)
        val harYrkesskadeSammenheng = sykdomGrunnlag?.yrkesskadevurdering?.erÅrsakssammenheng
        return harYrkesskadeSammenheng == true
    }

    private fun vurderVilkår(kontekst: FlytKontekstMedPerioder, grunnlag: ForutgåendeMedlemskapFaktaGrunnlag) {
        val vilkårsresultat = vilkårsresultatRepository.hent(kontekst.behandlingId)

        // TODO: Yrkesskade-sammenheng er ikke periodisert - vurdering per krav vil derfor ikke fungere her
        if (harYrkesskadeSammenheng(kontekst)) {
            ForutgåendeMedlemskapvilkåret(
                vilkårsresultat,
                kontekst.rettighetsperiode
            ).leggTilYrkesskadeVurdering()
            vilkårsresultatRepository.lagre(kontekst.behandlingId, vilkårsresultat)

        } else {
            ForutgåendeMedlemskapvilkåret(
                vilkårsresultat, kontekst.rettighetsperiode, brukDelvurderinger()
            ).vurder(grunnlag)
            vilkårsresultatRepository.lagre(kontekst.behandlingId, vilkårsresultat)
        }
    }

    override fun nårVurderingErRelevant(
        kontekst: FlytKontekstMedPerioder,
    ): Tidslinje<Boolean> {
        val grunnlag = hentGrunnlag(kontekst.sakId, kontekst.behandlingId)
        val tidligereVurderingsutfall = tidligereVurderinger.behandlingsutfall(kontekst, type())
        val automatiskOppfylt = automatiskOppfylt(kontekst, grunnlag)

        return Tidslinje.zip2(tidligereVurderingsutfall, automatiskOppfylt)
            .mapValue { (behandlingsutfall, automatiskVilkårsvurderingLovvalg) ->
                when (behandlingsutfall) {
                    null -> false
                    TidligereVurderinger.IkkeBehandlingsgrunnlag -> false
                    is TidligereVurderinger.UunngåeligAvslag -> false
                    is TidligereVurderinger.PotensieltOppfylt -> {
                        val automatiskVilkårsvurderingForutgåendeMedlemskapIkkeOppfylt =
                            automatiskVilkårsvurderingLovvalg == false

                        // Må gjøres slik for å trigge overstyrt avklaringsbehov hvis allerede automatisk oppfylt
                        val tvingerAvklaringsbehov = kontekst.vurderingsbehovRelevanteForSteg.any {
                            it in vurderingsbehovSomTvingerAvklaringsbehov()
                        }

                        automatiskVilkårsvurderingForutgåendeMedlemskapIkkeOppfylt || tvingerAvklaringsbehov
                    }
                }
            }
    }

    /**
     * Når forutgående medlemskap er automatisk oppfylt, uten å ta hensyn til manuelle vurderinger.
     * Perioder uten verdi er ikke vurdert av den gamle strategien; den nye gir `false` for hele rettighetsperioden.
     */
    private fun automatiskOppfylt(
        kontekst: FlytKontekstMedPerioder,
        grunnlag: ForutgåendeMedlemskapFaktaGrunnlag,
    ): Tidslinje<Boolean> {
        if (brukDelvurderinger()) {
            return automatiskOppfyltFraDelvurderinger(kontekst, grunnlag)
        }

        // TODO: Kan slettes når toggle for å utlede basert på delvurderinger skrus på
        val vilkårsresultat = Vilkårsresultat()
        val grunnlagUtenManuellVurdering = grunnlag.copy(manuelleVurderinger = emptyList())

        if (harYrkesskadeSammenheng(kontekst)) {
            ForutgåendeMedlemskapvilkåret(vilkårsresultat, kontekst.rettighetsperiode)
                .leggTilYrkesskadeVurdering()
        } else {
            ForutgåendeMedlemskapvilkåret(vilkårsresultat, kontekst.rettighetsperiode)
                .vurder(grunnlagUtenManuellVurdering)
        }

        return vilkårsresultat.finnVilkår(Vilkårtype.MEDLEMSKAP).tidslinje().mapValue { it.erOppfylt() }
    }

    private fun automatiskOppfyltFraDelvurderinger(
        kontekst: FlytKontekstMedPerioder,
        grunnlag: ForutgåendeMedlemskapFaktaGrunnlag,
    ): Tidslinje<Boolean> {
        val rettighetsperiode = kontekst.rettighetsperiode
        if (harYrkesskadeSammenheng(kontekst)) {
            return Tidslinje(rettighetsperiode, true)
        }
        if (grunnlag.register.nyeSoknadGrunnlag == null) {
            return Tidslinje(rettighetsperiode, false)
        }

        return Tidslinje(rettighetsperiode, false)
            .mergePrioriterHøyre(grunnlag.delvurderinger.kanVurderesAutomatiskTidslinje())
            .begrensetTil(rettighetsperiode)
    }

    private fun hentGrunnlag(sakId: SakId, behandlingId: BehandlingId): ForutgåendeMedlemskapFaktaGrunnlag {
        val personopplysningForutgåendeGrunnlag =
            personopplysningForutgåendeRepository.hentHvisEksisterer(behandlingId)

        val forutgåendeMedlemskapArbeidInntektGrunnlag =
            forutgåendeMedlemskapRepository.hentHvisEksisterer(behandlingId)
        val oppgittUtenlandsOppholdGrunnlag =
            oppgittUtenlandsopplysningerRepository.hentOppgittUtenlandsOppholdHvisEksisterer(behandlingId)
                ?: oppgittUtenlandsopplysningerRepository.hentSistRelevanteOppgitteUtenlandsOppholdHvisEksisterer(
                    sakId
                )

        return ForutgåendeMedlemskapFaktaGrunnlag.fra(
            forutgåendeMedlemskapArbeidInntektGrunnlag,
            personopplysningForutgåendeGrunnlag,
            oppgittUtenlandsOppholdGrunnlag,
            if (brukDelvurderinger()) forutgåendeDelvurderingRepository.hentAlle(behandlingId) else emptyList(),
        )
    }

    private fun brukDelvurderinger() =
        unleashGateway.isEnabled(BehandlingsflytFeature.ForutgaaendeMedlemskapFraDelvurderinger)

    private fun vurderingsbehovSomTvingerAvklaringsbehov(): Set<Vurderingsbehov> =
        setOf(Vurderingsbehov.REVURDER_MEDLEMSKAP, Vurderingsbehov.FORUTGAENDE_MEDLEMSKAP)

    override fun migrerVurderingFraArena(kontekst: FlytKontekstMedPerioder) {
        require(kontekst.erMigreringFraArena()) {
            "Kan ikke migrere vurdering fra Arena for sak ${kontekst.sakId} fordi vurderingstype ikke er migrering"
        }

        val forutgåendeMedlemskap = arenaMigreringService.hentForutgåendeMedlemskap(kontekst.sakId)
        arenaMigreringService.lagreMigreringsdataForSporing(kontekst.behandlingId, stegType, forutgåendeMedlemskap)

        val vurdering = ArenaMigreringMapper.tilOppfyltForutgåendeMedlemskapVurdering(
            fraArena = forutgåendeMedlemskap,
            behandlingId = kontekst.behandlingId,
            fom = kontekst.rettighetsperiode.fom,
            virkningstidspunkt = arenaMigreringService.hentVirkningstidspunkt(kontekst.behandlingId),
        )

        forutgåendeMedlemskapRepository.lagreVurderinger(kontekst.behandlingId, listOf(vurdering))
    }

    override val stegType = type()

    companion object : FlytSteg {
        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): VurderForutgåendeMedlemskapSteg {
            return VurderForutgåendeMedlemskapSteg(repositoryProvider, gatewayProvider)
        }

        override fun type(): StegType {
            return StegType.VURDER_MEDLEMSKAP
        }
    }
}