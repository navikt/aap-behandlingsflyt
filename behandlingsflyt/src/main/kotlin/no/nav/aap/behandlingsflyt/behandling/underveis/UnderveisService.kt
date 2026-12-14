package no.nav.aap.behandlingsflyt.behandling.underveis

import no.nav.aap.behandlingsflyt.Klokke
import no.nav.aap.behandlingsflyt.behandling.institusjonsopphold.InstitusjonsoppholdUtlederService
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.VirkningstidspunktService
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.AapEtterRegel
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.FastsettGrenseverdiArbeidRegel
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.GraderingArbeidRegel
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager.Companion.plussEtÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.InstitusjonRegel
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.MapInstitusjonoppholdTilRegel
import no.nav.aap.meldeplikt.MeldepliktRegel
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.UnderveisInput
import no.nav.aap.meldeplikt.UtledMeldeperiodeRegel
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Vurdering
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.vedtak.VedtakService
import no.nav.aap.meldeplikt.MeldeperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.rettighetstype.RettighetstypeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.arbeid.MeldekortRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.perioderMedArbeidsopptrapping
import no.nav.aap.meldeplikt.MeldepliktGrunnlag
import no.nav.aap.meldeplikt.MeldepliktRepository
import no.nav.aap.meldeplikt.OverstyringMeldepliktGrunnlag
import no.nav.aap.meldeplikt.OverstyringMeldepliktRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.tidslinje.JoinStyle
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.orEmpty
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.lookup.repository.RepositoryProvider
import org.slf4j.LoggerFactory
import java.time.LocalDate
import kotlin.reflect.KClass

class UnderveisService(
    private val sakService: SakService,
    private val vilkårsresultatRepository: VilkårsresultatRepository,
    private val meldekortRepository: MeldekortRepository,
    private val underveisRepository: UnderveisRepository,
    private val institusjonsoppholdUtlederService: InstitusjonsoppholdUtlederService,
    private val arbeidsevneRepository: ArbeidsevneRepository,
    private val meldepliktRepository: MeldepliktRepository,
    private val overstyringMeldepliktRepository: OverstyringMeldepliktRepository,
    private val meldeperiodeRepository: MeldeperiodeRepository,
    private val arbeidsopptrappingRepository: ArbeidsopptrappingRepository,
    private val vedtakService: VedtakService,
    private val vedtakslengdeRepository: VedtakslengdeRepository,
    private val behandlingRepository: BehandlingRepository,
    private val rettighetstypeRepository: RettighetstypeRepository,
    private val virkningstidspunktService: VirkningstidspunktService,
    private val kvoteService: KvoteService,
    private val unleashGateway: UnleashGateway,
) {
    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        sakService = SakService(repositoryProvider, gatewayProvider),
        vilkårsresultatRepository = repositoryProvider.provide(),
        meldekortRepository = repositoryProvider.provide(),
        underveisRepository = repositoryProvider.provide(),
        institusjonsoppholdUtlederService = InstitusjonsoppholdUtlederService(repositoryProvider),
        arbeidsevneRepository = repositoryProvider.provide(),
        meldepliktRepository = repositoryProvider.provide(),
        meldeperiodeRepository = repositoryProvider.provide(),
        overstyringMeldepliktRepository = repositoryProvider.provide(),
        arbeidsopptrappingRepository = repositoryProvider.provide(),
        vedtakService = VedtakService(repositoryProvider, gatewayProvider),
        vedtakslengdeRepository = repositoryProvider.provide(),
        behandlingRepository = repositoryProvider.provide(),
        rettighetstypeRepository = repositoryProvider.provide(),
        virkningstidspunktService = VirkningstidspunktService(repositoryProvider, gatewayProvider),
        kvoteService = KvoteService(repositoryProvider, gatewayProvider),
        unleashGateway = gatewayProvider.provide(),
    )

    private val log = LoggerFactory.getLogger(javaClass)


    companion object {
        private val regelset = listOf(
            AapEtterRegel(),
            UtledMeldeperiodeRegel(),
            InstitusjonRegel(),
            MeldepliktRegel(),
            FastsettGrenseverdiArbeidRegel(),
            GraderingArbeidRegel(),
        )

        init {
            fun sjekkAvhengighet(forventetFør: KClass<*>, forventetEtter: KClass<*>) {
                val offset1 = regelset.indexOfFirst { it::class == forventetFør }
                val offset2 = regelset.indexOfFirst { it::class == forventetEtter }
                check(offset1 != -1) { "Regel ${forventetFør.qualifiedName} er ikke med" }
                check(offset2 != -1) { "Regel ${forventetEtter.qualifiedName} er ikke med" }
                check(offset1 < offset2) {
                    "Regel ${forventetFør.qualifiedName} må ha kjørt før ${forventetEtter.qualifiedName}, men er kjørt etter"
                }
            }

            sjekkAvhengighet(forventetFør = UtledMeldeperiodeRegel::class, forventetEtter = MeldepliktRegel::class)
            sjekkAvhengighet(forventetFør = UtledMeldeperiodeRegel::class, forventetEtter = GraderingArbeidRegel::class)
            sjekkAvhengighet(
                forventetFør = FastsettGrenseverdiArbeidRegel::class,
                forventetEtter = GraderingArbeidRegel::class
            )
        }

        internal fun tilUnderveisperioder(vurderRegler: Tidslinje<Vurdering>): List<Underveisperiode> =
            vurderRegler.segmenter()
                .map {
                    Underveisperiode(
                        periode = it.periode,
                        meldePeriode = it.verdi.meldeperiode(),
                        utfall = it.verdi.utfall(),
                        rettighetsType = it.verdi.endeligRettighetsType(),
                        avslagsårsak = it.verdi.avslagsårsak(),
                        grenseverdi = it.verdi.grenseverdi(),
                        arbeidsgradering = it.verdi.arbeidsgradering(),
                        trekk = if (it.verdi.skalReduseresDagsatser()) Dagsatser(1) else Dagsatser(0),
                        brukerAvKvoter = it.verdi.varighetVurdering?.brukerAvKvoter.orEmpty(),
                        institusjonsoppholdReduksjon = if (it.verdi.institusjonVurdering?.skalReduseres == true) Prosent.`50_PROSENT` else Prosent.`0_PROSENT`,
                        meldepliktStatus = it.verdi.meldepliktVurdering?.status,
                        meldedato = it.verdi.meldepliktVurdering?.meldedato,
                        meldepliktGradering = if (it.verdi.meldepliktVurdering?.utfall == Utfall.OPPFYLT)
                            Prosent.`0_PROSENT`
                        else
                            Prosent.`100_PROSENT`
                    )
                }

        internal fun vurderRegler(input: UnderveisInput): Tidslinje<Vurdering> {
            return regelset.fold(tidslinjeOf(input.periodeForVurdering to Vurdering())) { resultat, regel ->
                regel.vurder(input, resultat).begrensetTil(input.periodeForVurdering)
            }
        }
    }

    fun vurder(behandlingId: BehandlingId): Tidslinje<Vurdering> {
        val input = genererInput(behandlingId)

        val vurderRegler = vurderRegler(input)
        loggMeldeperioderEndretAvVedtakshistorikk(behandlingId, input, vurderRegler)
        underveisRepository.lagre(
            behandlingId,
            tilUnderveisperioder(vurderRegler),
            input
        )
        return vurderRegler
    }

    private fun loggMeldeperioderEndretAvVedtakshistorikk(
        behandlingId: BehandlingId,
        input: UnderveisInput,
        vurdering: Tidslinje<Vurdering>,
    ) {
        if (input.vedtakshistorikk == null) return
        val utenVedtakshistorikk = vurderRegler(input.copy(vedtakshistorikk = null))
        val antallEndrede = vurdering.kombiner(
            utenVedtakshistorikk,
            JoinStyle.INNER_JOIN { periode, ny, gammel ->
                val nyStatus = ny.verdi.meldepliktVurdering?.status
                val gammelStatus = gammel.verdi.meldepliktVurdering?.status
                if (nyStatus != gammelStatus) Segment(periode, ny.verdi.meldeperiode()) else null
            }
        )
            .segmenter()
            .map { it.verdi }
            .distinct()
            .size
        if (antallEndrede > 0) {
            log.info("Vedtakshistorikken endret meldepliktvurderingen i $antallEndrede meldeperioder for behandling $behandlingId")
        }
    }

    private fun genererInput(behandlingId: BehandlingId): UnderveisInput {
        val sak = sakService.hentSakFor(behandlingId)
        val meldepliktFraVedtakshistorikk =
            unleashGateway.isEnabled(BehandlingsflytFeature.MeldepliktFraVedtakshistorikk)
        val vilkårsresultat = vilkårsresultatRepository.hent(behandlingId)

        val meldekortGrunnlag = meldekortRepository.hentHvisEksisterer(behandlingId)
        val meldekort = meldekortGrunnlag?.meldekort().orEmpty()
        val innsendingsTidspunkt = meldekortGrunnlag?.innsendingsdatoPerMelding().orEmpty()
        val kvote = kvoteService.gjeldendeKvoter(behandlingId)
        val utlederResultat =
            institusjonsoppholdUtlederService.utled(behandlingId, begrensetTilRettighetsperiode = false)

        val institusjonsopphold = MapInstitusjonoppholdTilRegel.map(utlederResultat)

        val arbeidsevneGrunnlag = arbeidsevneRepository.hentHvisEksisterer(behandlingId)
            ?: ArbeidsevneGrunnlag(vurderinger = emptyList())

        val meldepliktGrunnlag = meldepliktRepository.hentHvisEksisterer(behandlingId)
            ?: MeldepliktGrunnlag(vurderinger = emptyList())

        val overstyringMeldepliktGrunnlag = overstyringMeldepliktRepository.hentHvisEksisterer(behandlingId)
            ?: OverstyringMeldepliktGrunnlag(vurderinger = emptyList())

        val arbeidsopptrappingPerioder =
            arbeidsopptrappingRepository.hentHvisEksisterer(behandlingId).perioderMedArbeidsopptrapping()

        val periodeForVurdering = utledPeriodeForUnderveisvurderinger(behandlingId, sak)
        val meldeperioder = meldeperiodeRepository.hentMeldeperioder(behandlingId, periodeForVurdering)

        val rettighetstypeGrunnlag = rettighetstypeRepository.hentHvisEksisterer(behandlingId)

        return UnderveisInput(
            periodeForVurdering = periodeForVurdering,
            vilkårsresultat = vilkårsresultat,
            opptrappingPerioder = arbeidsopptrappingPerioder,
            meldekort = meldekort,
            innsendingsTidspunkt = innsendingsTidspunkt,
            kvoter = kvote,
            institusjonsopphold = institusjonsopphold,
            arbeidsevneGrunnlag = arbeidsevneGrunnlag,
            meldepliktGrunnlag = meldepliktGrunnlag,
            overstyringMeldepliktGrunnlag = overstyringMeldepliktGrunnlag,
            meldeperioder = meldeperioder,
            vedtaksdatoFørstegangsbehandling = vedtakService.vedtakstidspunktFørsteInnvilgelse(sak)?.toLocalDate(),
            rettighetstypeGrunnlag = rettighetstypeGrunnlag,
            vedtakshistorikk = if (meldepliktFraVedtakshistorikk) {
                vedtakService.vedtakshistorikkForMeldeplikt(sak)
            } else {
                null
            },
            antattVedtaksdato = if (meldepliktFraVedtakshistorikk) LocalDate.now(Klokke.gjeldende) else null,
        )
    }

    private fun utledPeriodeForUnderveisvurderinger(
        behandlingId: BehandlingId,
        sak: Sak
    ): Periode {
        val vedtakslengdeGrunnlag = vedtakslengdeRepository.hentHvisEksisterer(behandlingId)
        val sluttdato = vedtakslengdeGrunnlag?.gjeldendeVurdering()?.sluttdato
        if (sluttdato != null) {
            return Periode(sak.rettighetsperiode.fom, sluttdato)
        }

        val startdatoForBehandlingen =
            virkningstidspunktService.finnVirkningstidspunkt(behandlingId)
                ?: sak.rettighetsperiode.fom

        /**
         * Obs: Denne var feil (262 dager).
         * For bakoverkompatibilitet må vi beholde de gamle som har fått en dag for mye til å være 262 dager
         * og sjekker derfor forrige behandling sin siste underveisperiode.
         */
        val kalkulertSluttdatoForBehandlingen = maxOf(sak.rettighetsperiode.fom, startdatoForBehandlingen)
            .plussEtÅrMedHverdager(ÅrMedHverdager.FØRSTE_ÅR)

        val sistVedtatteUnderveisperiode = sistVedtatteUnderveisperiode(behandlingId)
        val sluttDatoForBehandlingen =
            listOfNotNull(sistVedtatteUnderveisperiode, kalkulertSluttdatoForBehandlingen).max()

        /**
         * For behandlinger som har passert alle vilkår og vurderinger med kortere rettighetsperiode
         * enn "sluttdatoForBehandlingen" så vil det bli feil å vurdere underveis lenger enn faktisk rettighetsperiode.
         * For de som har fått en dag "for mye" i gammel underveis må vi opprettholde denne
         */
        val sluttdatoForBakoverkompabilitet = minOf(sak.rettighetsperiode.tom, sluttDatoForBehandlingen)

        log.info(
            "Behandling $behandlingId " +
                    "Utledet sluttdato: $sluttdatoForBakoverkompabilitet " +
                    "Sluttdato uten bakoverkompabilitet: $sluttDatoForBehandlingen " +
                    "Sist vedtatte underveisperiode: $sistVedtatteUnderveisperiode " +
                    "Kalkulert sluttdato: $kalkulertSluttdatoForBehandlingen " +
                    "Startdato: $startdatoForBehandlingen"
        )
        return Periode(sak.rettighetsperiode.fom, sluttdatoForBakoverkompabilitet)
    }

    private fun sistVedtatteUnderveisperiode(behandlingId: BehandlingId): LocalDate? {
        val vedtattUnderveis =
            behandlingRepository.hent(behandlingId).forrigeBehandlingId?.let { underveisRepository.hentHvisEksisterer(it) }
        return vedtattUnderveis?.perioder?.maxOfOrNull { it.periode.tom }
    }

    fun rettighetsType(behandlingId: BehandlingId): Tidslinje<RettighetsType> {
        return underveisRepository.hentHvisEksisterer(behandlingId)
            ?.rettighetstyper()
            .orEmpty()
    }

    fun harRett(behandlingId: BehandlingId): Boolean {
        return rettighetsType(behandlingId).isNotEmpty()
    }

    /** Henter harRett for mange behandlinger i ett DB-kall. */
    fun harRettForBehandlinger(behandlingIds: List<BehandlingId>): Map<BehandlingId, Boolean> {
        return underveisRepository.hentBulk(behandlingIds)
            .mapValues { (_, grunnlag) -> grunnlag.harRett() }
    }
}