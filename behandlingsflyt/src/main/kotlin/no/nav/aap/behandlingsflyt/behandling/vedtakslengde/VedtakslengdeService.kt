package no.nav.aap.behandlingsflyt.behandling.vedtakslengde

import no.nav.aap.behandlingsflyt.ARENA_MIGRERING_BRUKER
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.VirkningstidspunktService
import no.nav.aap.behandlingsflyt.behandling.underveis.RettighetstypeService
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager.Companion.plussEtÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.StansOpphørRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendringstype
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.miljo.Miljø.erProd
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.lookup.repository.RepositoryProvider
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class VedtakslengdeService(
    private val vedtakslengdeRepository: VedtakslengdeRepository,
    private val underveisRepository: UnderveisRepository,
    private val rettighetstypeService: RettighetstypeService,
    private val stansOpphørRepository: StansOpphørRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val virkningstidspunktService: VirkningstidspunktService,
    private val unleashGateway: UnleashGateway,
) {
    companion object {
        const val ANTALL_DAGER_FØR_UTVIDELSE = 28L
    }

    constructor(
        repositoryProvider: RepositoryProvider,
        gatewayProvider: GatewayProvider,
        clock: Clock = Clock.systemDefaultZone(),
    ) : this(
        vedtakslengdeRepository = repositoryProvider.provide(),
        underveisRepository = repositoryProvider.provide(),
        rettighetstypeService = RettighetstypeService(repositoryProvider, gatewayProvider),
        stansOpphørRepository = repositoryProvider.provide(),
        virkningstidspunktService = VirkningstidspunktService(repositoryProvider, gatewayProvider),
        unleashGateway = gatewayProvider.provide(),
        clock = clock,
    )

    private val log = LoggerFactory.getLogger(javaClass)

    fun hentVedtakslengdeGrunnlag(behandlingId: BehandlingId): VedtakslengdeGrunnlag? {
        return vedtakslengdeRepository.hentHvisEksisterer(behandlingId)
    }

    fun hentSakerAktuelleForUtvidelseAvVedtakslengde(datoForUtvidelse: LocalDate): Set<SakId> {
        return underveisRepository.hentSakerMedSisteUnderveisperiodeFørDato(datoForUtvidelse)
    }

    fun hentNesteVedtakslengdeUtvidelse(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?
    ): VedtakslengdeUtvidelse {
        val vedtakslengdeGrunnlag =
            forrigeBehandlingId?.let { vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId) }
        val vedtattSluttdato = requireNotNull(hentVedtattSluttdato(forrigeBehandlingId, vedtakslengdeGrunnlag)) {
            "Kan ikke utlede vedtatt sluttdato for behandling $forrigeBehandlingId, som trengs for å vurdere utvidelse av vedtakslengde for behandling $behandlingId"
        }

        if (unleashGateway.isEnabled(BehandlingsflytFeature.VedtakslengdeBeslutninger) &&
            vedtakslengdeGrunnlag != null && harValgtÅIkkeUtvide(vedtakslengdeGrunnlag)
        ) {
            return VedtakslengdeUtvidelse.SluttdatoBeholdt(vedtattSluttdato)
        }

        val nesteÅrligeUtvidelse = hentNesteÅrligeUtvidelse(vedtakslengdeGrunnlag?.gjeldendeVurdering())
        val vedtattSluttdatoUtvidetMedEttÅr = vedtattSluttdato.plussEtÅrMedHverdager(nesteÅrligeUtvidelse)
        val fremtidigBistandsbehovRettighetsperioder =
            hentPerioderMedBistandsbehovRettighet(vedtattSluttdato.plusDays(1), behandlingId)

        return when (fremtidigBistandsbehovRettighetsperioder) {
            // Ingen perioder å utvide for
            is BistandsbehovRettighetsperioder.IngenPerioder ->
                VedtakslengdeUtvidelse.IngenFremtidigBistandsbehovRettighet

            // Flere ikke-sammenhengende perioder eller en sammenhengende periode som starter senere enn forige vedtakSluttdato
            is BistandsbehovRettighetsperioder.FlereIkkeSammenhengendePerioder,
            is BistandsbehovRettighetsperioder.EnSammenhengendePeriodeFraSenereDato ->
                VedtakslengdeUtvidelse.Manuell(
                    forrigeSluttdato = vedtattSluttdato,
                    avslagsårsaker = emptySet(),
                )

            // En sammenhengende periode med bistandsbehovrettighet - kan vurderes for automatisk utvidelse
            is BistandsbehovRettighetsperioder.EnSammenhengendePeriodeFraAngittDato ->
                if (fremtidigBistandsbehovRettighetsperioder.periode.tom > vedtattSluttdatoUtvidetMedEttÅr) {
                    // Den vanlige varianten hvor vi utvider med et helt år
                    VedtakslengdeUtvidelse.Automatisk(
                        forrigeSluttdato = vedtattSluttdato,
                        nySluttdato = vedtattSluttdatoUtvidetMedEttÅr,
                    )
                } else {
                    // Har ett år eller mindre gjenstående med bistandsbehovrettighet - sjekker for årsaker
                    val stansEllerOpphørFom = fremtidigBistandsbehovRettighetsperioder.periode.tom.plusDays(1)
                    val avslagsårsaker = hentAvslagsårsakerVedStansEllerOpphør(behandlingId, stansEllerOpphørFom)

                    val kanBehandlesAutomatisk = gyldigForAutomatiskUtvidelseAvVedtakslengde(avslagsårsaker)

                    if (kanBehandlesAutomatisk) {
                        VedtakslengdeUtvidelse.Automatisk(
                            forrigeSluttdato = vedtattSluttdato,
                            nySluttdato = fremtidigBistandsbehovRettighetsperioder.periode.tom,
                            avslagsårsaker = avslagsårsaker,
                        )
                    } else {
                        VedtakslengdeUtvidelse.Manuell(
                            forrigeSluttdato = vedtattSluttdato,
                            avslagsårsaker = avslagsårsaker,
                        )
                    }
                }
        }
    }

    fun utvidVedtakslengde(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?,
        vedtakslengdeUtvidelse: VedtakslengdeUtvidelse.Automatisk,
    ) {
        val vedtattVedtakslengdeGrunnlag =
            forrigeBehandlingId?.let { vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId) }
        val nesteÅrligeUtvidelse = hentNesteÅrligeUtvidelse(vedtattVedtakslengdeGrunnlag?.gjeldendeVurdering())

        val vedtattVurderinger = vedtattVedtakslengdeGrunnlag?.vurderinger.orEmpty()
        val nyAutomatiskVurdering = VedtakslengdeVurdering(
            sluttdato = vedtakslengdeUtvidelse.nySluttdato,
            utvidetMed = nesteÅrligeUtvidelse,
            årsaker = vedtakslengdeUtvidelse.avslagsårsaker.mapNotNull { VedtakslengdeÅrsak.fraAvslagsårsak(it) },
            vurdertAv = SYSTEMBRUKER,
            vurdertIBehandling = behandlingId,
            opprettet = Instant.now(clock),
            begrunnelse = "Automatisk vurdert"
        )

        vedtakslengdeRepository.lagre(
            behandlingId, vedtattVurderinger + nyAutomatiskVurdering
        )
    }

    /**
     * Sjekker om siste rettighetstype har gått fra en unntaksrettighet i forrige behandling til bistandsbehov i
     * inneværende behandling. Bistandsbehov utvider ikke vedtakslengden automatisk ved revurdering, så dette må vurderes manuelt.
     */
    fun harOvergangFraUnntakTilBistandsbehov(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?,
    ): Boolean {
        if (forrigeBehandlingId == null) return false

        val forrigeSisteRettighet = rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(forrigeBehandlingId)
            .segmenter().lastOrNull()?.verdi
        val sisteRettighet = rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(behandlingId)
            .segmenter().lastOrNull()?.verdi

        val harOvergang = forrigeSisteRettighet in unntaksrettighetstyper() && sisteRettighet == RettighetsType.BISTANDSBEHOV
        log.info("Siste rettighetstype i forrige behandling $forrigeBehandlingId: $forrigeSisteRettighet, i behandling $behandlingId: $sisteRettighet. Overgang fra unntak til bistandsbehov: $harOvergang")

        return harOvergang
    }

    /**
     * Dersom det finnes en vedtatt sluttdato fra forrige behandling som har [ANTALL_DAGER_FØR_UTVIDELSE] dager
     * eller færre igjen, og rettighetstype i gjeldende behandling er lengre enn dette.
     */
    fun vedtakslengdeNærmerSegSluttOgRettighetGårLenger(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?,
    ): Boolean {
        if (forrigeBehandlingId == null) return false

        val vedtattSluttdato = hentVedtattSluttdato(
            forrigeBehandlingId,
            vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId)
        ) ?: return false

        val dagerIgjen = ChronoUnit.DAYS.between(LocalDate.now(clock), vedtattSluttdato)
        if (dagerIgjen > ANTALL_DAGER_FØR_UTVIDELSE) return false

        val sluttdatoGjeldendeRettighet = rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(behandlingId)
            .segmenter().lastOrNull()?.periode?.tom

        return sluttdatoGjeldendeRettighet != null && sluttdatoGjeldendeRettighet > vedtattSluttdato
    }

    fun hentAvslagsårsakerVedStansEllerOpphør(
        behandlingId: BehandlingId,
        stansEllerOpphørFom: LocalDate
    ): Set<Avslagsårsak> {
        val stansOpphørGrunnlag = stansOpphørRepository.hentHvisEksisterer(behandlingId)
        val gjeldendeStansEllerOpphør = stansOpphørGrunnlag?.gjeldendeStansOgOpphør()
        val avslagsårsakerFørsteDagUtenBistandsbehovRettighet = gjeldendeStansEllerOpphør.orEmpty()
            .filter { it.fom == stansEllerOpphørFom }
            .flatMap { it.vurdering.årsaker }
            .toSet()

        return avslagsårsakerFørsteDagUtenBistandsbehovRettighet
    }

    /** Erstatter en tidligere migrert vurdering ved re-kjøring, og bevarer alle andre vurderinger. */
    fun lagreMigrertVedtakslengde(behandlingId: BehandlingId, vurdering: VedtakslengdeVurdering) {
        val andreVurderinger = vedtakslengdeRepository.hentHvisEksisterer(behandlingId)?.vurderinger.orEmpty()
            .filterNot { it.vurdertAv == ARENA_MIGRERING_BRUKER }
        vedtakslengdeRepository.lagre(behandlingId, andreVurderinger + vurdering)
    }

    fun lagreAutomatiskVedtakslengde(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?,
        rettighetsperiode: Periode,
    ): LocalDate {
        // Automatisk beregning av sluttdato basert på vedtatte vurderinger og rettighetstype-tidslinje for inneværende behandling.
        val vedtattVedtakslengdeGrunnlag =
            forrigeBehandlingId?.let { vedtakslengdeRepository.hentHvisEksisterer(it) }
        val vedtakslengdeGrunnlag = vedtakslengdeRepository.hentHvisEksisterer(behandlingId)
        val vedtattSluttdato = hentVedtattSluttdato(forrigeBehandlingId, vedtattVedtakslengdeGrunnlag)
        val vedtattUtvidelse = vedtattVedtakslengdeGrunnlag?.gjeldendeVurdering()?.utvidetMed
        val sluttdato = utledSluttdato(behandlingId, rettighetsperiode, vedtattSluttdato)

        val vurderingerFraBehandlingen =
            vedtakslengdeGrunnlag?.vurderinger.orEmpty().filter { it.vurdertIBehandling == behandlingId }
        val automatiskVurderingFraBehandlingen = vurderingerFraBehandlingen
            .filter { it.vurdertAutomatisk }
            .maxByOrNull { it.opprettet }

        // Det kan kun være en ny manuell vurdering pr behandling
        val manuellVurderingFraBehandlingen = vurderingerFraBehandlingen.filter { it.vurdertManuelt }.also {
            require(it.size <= 1) { "Det skal kun være opp til én manuell vurdering per behandling, fant ${it.size} for behandling $behandlingId" }
        }
        val vedtatteVurderinger = vedtattVedtakslengdeGrunnlag?.vurderinger.orEmpty()

        if (sluttdato == vedtattSluttdato) {
            // Ingen utvidelse - fjerner eventuell automatisk vurdering lagret tidligere i behandlingen
            if (automatiskVurderingFraBehandlingen != null) {
                log.info("Fjerner automatisk vurdering av sluttdato ${automatiskVurderingFraBehandlingen.sluttdato} for behandling $behandlingId, sluttdato er uendret fra vedtatt $vedtattSluttdato")
                vedtakslengdeRepository.lagre(
                    behandlingId = behandlingId,
                    vurderinger = vedtatteVurderinger + manuellVurderingFraBehandlingen
                )
            }
        } else if (automatiskVurderingFraBehandlingen?.sluttdato != sluttdato) {
            log.info("Automatisk vurdering av sluttdato endret fra $vedtattSluttdato til $sluttdato for behandling $behandlingId")

            val nyAutomatiskVurdering = VedtakslengdeVurdering(
                sluttdato = sluttdato,
                utvidetMed = vedtattUtvidelse ?: ÅrMedHverdager.FØRSTE_ÅR,
                årsaker = listOf(VedtakslengdeÅrsak.AUTOMATISK),
                vurdertAv = SYSTEMBRUKER,
                vurdertIBehandling = behandlingId,
                opprettet = Instant.now(clock),
                begrunnelse = "Automatisk vurdert"
            )

            vedtakslengdeRepository.lagre(
                behandlingId = behandlingId,
                vurderinger = vedtatteVurderinger + manuellVurderingFraBehandlingen + nyAutomatiskVurdering
            )
        }
        return sluttdato
    }

    private fun utledSluttdato(
        behandlingId: BehandlingId,
        rettighetsperiode: Periode,
        vedtattSluttdato: LocalDate?,
    ): LocalDate {
        val rettighetstypeTidslinje = rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(behandlingId)
        val initiellSluttdato = utledInitiellSluttdato(behandlingId, rettighetsperiode).tom
        val gjeldendeSluttdato = vedtattSluttdato ?: utledInitiellSluttdato(behandlingId, rettighetsperiode).tom

        // Hvis ingen rettighetstyper brukes gjeldende sluttdato
        if (rettighetstypeTidslinje.isEmpty()) {
            log.info("Ingen rettighetstyper, bruker gjeldende sluttdato: $gjeldendeSluttdato")
            return gjeldendeSluttdato
        }

        val sluttdatoSisteUnntaksrettighet = rettighetstypeTidslinje.segmenter()
            .findLast { it.verdi in unntaksrettighetstyper() }
            ?.periode?.tom

        log.info("Sluttdato for siste unntaksrettighet: $sluttdatoSisteUnntaksrettighet")

        val sluttdatoSisteBistandsbehov = rettighetstypeTidslinje.segmenter()
            .findLast { it.verdi == RettighetsType.BISTANDSBEHOV }
            ?.periode?.tom

        log.info("Sluttdato for siste bistandsbehov: $sluttdatoSisteBistandsbehov")

        // Bistandsbehov gir kun sluttdato når det ikke finnes en vedtatt sluttdato (førstegangsbehandling).
        // Ved revurdering skal bistandsbehov ikke utvide vedtakslengden - det gjøres kun via UTVID_VEDTAKSLENGDE.
        val sluttdatoBistandsbehov = if (sluttdatoSisteBistandsbehov != null && vedtattSluttdato == null) {
            // Returnere til og med kvote-slutt dersom denne datoen kommer før utledet sluttdato
            listOfNotNull(sluttdatoSisteBistandsbehov, initiellSluttdato).min()
        } else null

        val kandidaterForSluttdato =
            listOfNotNull(sluttdatoSisteUnntaksrettighet, sluttdatoBistandsbehov, vedtattSluttdato)

        // Tillater ikke innskrenkelse av vedtakslengde da forrige vedtak kan ha sendt over perioder til utbetaling
        val sluttdatoForBehandlingen = kandidaterForSluttdato.max()

        log.info("Setter sluttdato: $sluttdatoForBehandlingen")
        return sluttdatoForBehandlingen
    }

    @Deprecated("Den første varianten - denne vil utvide med ett år uavhengig av rettighetstype")
    fun lagreGjeldendeSluttdatoHvisIkkeEksisterer(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?,
        rettighetsperiode: Periode,
    ) {
        val vedtakslengdeGrunnlag =
            forrigeBehandlingId?.let { vedtakslengdeRepository.hentHvisEksisterer(forrigeBehandlingId) }
        val vedtattSluttdato = hentVedtattSluttdato(forrigeBehandlingId, vedtakslengdeGrunnlag)

        if (vedtakslengdeGrunnlag == null) {
            val sluttdato = vedtattSluttdato ?: utledInitiellSluttdato(behandlingId, rettighetsperiode).tom

            // Skal lagre ned vedtakslengde for eksisterende behandlinger som mangler dette
            log.info("Lagrer VedtakslengdeVurdering med sluttdato=$sluttdato")

            vedtakslengdeRepository.lagre(
                behandlingId, listOf(
                    VedtakslengdeVurdering(
                        sluttdato = sluttdato,
                        utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
                        årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
                        vurdertAv = SYSTEMBRUKER,
                        vurdertIBehandling = behandlingId,
                        opprettet = Instant.now(clock),
                        begrunnelse = "Automatisk vurdert"
                    )
                )
            )
        }
    }

    /**
     * Henter siste vedtatte sluttdato. Bruker den største verdien da vi ikke ønsker å redusere vedtakslengden.
     */
    private fun hentVedtattSluttdato(
        forrigeBehandlingId: BehandlingId?,
        vedtakslengdeGrunnlag: VedtakslengdeGrunnlag?
    ): LocalDate? {
        val vedtattUnderveis = forrigeBehandlingId?.let { underveisRepository.hentHvisEksisterer(it) }
        val sluttdatoSisteVedtatteUnderveis = vedtattUnderveis?.perioder?.maxByOrNull { it.periode.tom }?.periode?.tom
        val sluttdatoSisteVedtatteVedtakslengdeVurdering = vedtakslengdeGrunnlag?.gjeldendeVurdering()?.sluttdato

        return listOfNotNull(sluttdatoSisteVedtatteUnderveis, sluttdatoSisteVedtatteVedtakslengdeVurdering).maxOrNull()
    }

    /**
     * Sann når saksbehandler beholdt sluttdatoen etter at saken var klar for utvidelse, altså de siste
     * [ANTALL_DAGER_FØR_UTVIDELSE] dagene før sluttdato eller senere.
     *
     * Det avgjørende er når vurderingen ble gjort, ikke når sjekken kjøres. En sluttdato som ble beholdt tidligere, er
     * ikke et svar på om vedtaket skal utvides. Valget gjelder bare denne sluttdatoen: får saken en ny sluttdato, er det
     * ikke lenger den siste vurderingen. Endres rettigheten, krever [vedtakslengdeNærmerSegSluttOgRettighetGårLenger] en
     * ny manuell vurdering i revurderingen.
     */
    private fun harValgtÅIkkeUtvide(vedtakslengdeGrunnlag: VedtakslengdeGrunnlag): Boolean {
        val sisteEndring = vedtakslengdeGrunnlag.historikk().lastOrNull() ?: return false
        val vurdering = sisteEndring.vurdering
        val vurdertDato = vurdering.opprettet.atZone(ZoneId.of("Europe/Oslo")).toLocalDate()

        return vurdering.vurdertManuelt &&
                sisteEndring.type == Vedtakslengdeendringstype.BEHOLDT &&
                vurdertDato >= vurdering.sluttdato.minusDays(ANTALL_DAGER_FØR_UTVIDELSE)
    }

    private fun hentNesteÅrligeUtvidelse(forrigeUtvidelse: VedtakslengdeVurdering?): ÅrMedHverdager =
        when (forrigeUtvidelse?.utvidetMed) {
            null, ÅrMedHverdager.FØRSTE_ÅR -> ÅrMedHverdager.ANDRE_ÅR // Antar at man skal utvide med andre år dersom grunnlag ikke finnes
            ÅrMedHverdager.ANDRE_ÅR -> ÅrMedHverdager.TREDJE_ÅR
            ÅrMedHverdager.TREDJE_ÅR, ÅrMedHverdager.ANNET -> ÅrMedHverdager.ANNET
        }

    private fun utledInitiellSluttdato(
        behandlingId: BehandlingId,
        rettighetsperiode: Periode,
    ): Periode {
        val startdatoForBehandlingen =
            virkningstidspunktService.finnVirkningstidspunkt(behandlingId)
                ?: rettighetsperiode.fom

        /**
         * Det første år inkluderes startdatoen, og en dag på slutten må trekkes ifra for at det skal bli 261 dager
         */
        val sluttdatoForBehandlingen = startdatoForBehandlingen
            .plussEtÅrMedHverdager(ÅrMedHverdager.FØRSTE_ÅR)

        /**
         * For behandlinger som har passert alle vilkår og vurderinger med kortere rettighetsperiode
         * enn "sluttdatoForBehandlingen" så vil det bli feil å vurdere underveis lenger enn faktisk rettighetsperiode.
         */
        val sluttdatoForBakoverkompabilitet = minOf(rettighetsperiode.tom, sluttdatoForBehandlingen)

        return Periode(rettighetsperiode.fom, sluttdatoForBakoverkompabilitet)
    }

    /**
     * Henter perioder med bistandsbehov rettighetstype fom fraDato og frem i tid
     */
    private fun hentPerioderMedBistandsbehovRettighet(
        fraDato: LocalDate,
        behandlingId: BehandlingId,
    ): BistandsbehovRettighetsperioder {
        val rettighetstypeTidslinje = rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(behandlingId)
        val periodeMedMuligBistandsbehovRettighet = Periode(fraDato, Tid.MAKS)

        val perioder = rettighetstypeTidslinje
            .begrensetTil(periodeMedMuligBistandsbehovRettighet)
            .filter { rettighetstype -> rettighetstype.verdi == RettighetsType.BISTANDSBEHOV }
            .komprimer()
            .segmenter()
            .map { it.periode }

        return when {
            perioder.isEmpty() -> BistandsbehovRettighetsperioder.IngenPerioder
            perioder.size == 1 && perioder.single().fom == fraDato ->
                BistandsbehovRettighetsperioder.EnSammenhengendePeriodeFraAngittDato(perioder.single())

            perioder.size == 1 && perioder.single().fom > fraDato ->
                BistandsbehovRettighetsperioder.EnSammenhengendePeriodeFraSenereDato(perioder.single())

            else -> BistandsbehovRettighetsperioder.FlereIkkeSammenhengendePerioder(perioder)
        }
    }

    private fun gyldigForAutomatiskUtvidelseAvVedtakslengde(avslagsårsaker: Set<Avslagsårsak>): Boolean {
        // Kun tillate automatisk behandling for årsakene som er slått på i prod så langt
        if (erProd()) {
            return avslagsårsaker.isNotEmpty() && gyldigeAvslagsårsakerForAutomatiskBehandlingProd().containsAll(
                avslagsårsaker
            )
        }
        return avslagsårsaker.isNotEmpty() && gyldigeAvslagsårsakerForAutomatiskBehandling().containsAll(avslagsårsaker)
    }

    private fun unntaksrettighetstyper() = setOf(
        RettighetsType.SYKEPENGEERSTATNING,
        RettighetsType.STUDENT,
        RettighetsType.VURDERES_FOR_UFØRETRYGD,
        RettighetsType.ARBEIDSSØKER
    )

    /**
     * Følgende avslagsårsaker er støttet ved automatisk behandling av vedtakslengde
     */
    private fun gyldigeAvslagsårsakerForAutomatiskBehandling() =
        setOf(
            Avslagsårsak.BRUKER_OVER_67,
            Avslagsårsak.IKKE_MEDLEM,
            Avslagsårsak.ORDINÆRKVOTE_BRUKT_OPP,
            Avslagsårsak.BRUDD_PÅ_OPPHOLDSKRAV_STANS,
            Avslagsårsak.IKKE_RETT_UNDER_STRAFFEGJENNOMFØRING,
            Avslagsårsak.ANNEN_FULL_YTELSE
        )

    private fun gyldigeAvslagsårsakerForAutomatiskBehandlingProd() =
        setOf(
            Avslagsårsak.BRUKER_OVER_67,
        )
}

private sealed interface BistandsbehovRettighetsperioder {
    data object IngenPerioder : BistandsbehovRettighetsperioder
    data class EnSammenhengendePeriodeFraAngittDato(val periode: Periode) : BistandsbehovRettighetsperioder
    data class EnSammenhengendePeriodeFraSenereDato(val periode: Periode) : BistandsbehovRettighetsperioder
    data class FlereIkkeSammenhengendePerioder(val perioder: List<Periode>) : BistandsbehovRettighetsperioder
}
