package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.PeriodisertAvklaringsbehovLøsning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.PeriodisertVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.VurderingsPunkt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.gjeldendeVurderinger
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeTidslinjeService
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekst
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.behandlingsflyt.utils.tilNorskFormat
import no.nav.aap.behandlingsflyt.utils.toHumanReadable
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.tidslinje.StandardSammenslåere
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.orEmpty
import no.nav.aap.komponenter.tidslinje.somTidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.lookup.repository.RepositoryProvider

class AvklaringsbehovValidering(
    private val repositoryProvider: RepositoryProvider,
    private val gatewayProvider: GatewayProvider
) {
    private val unleashGateway: UnleashGateway = gatewayProvider.provide()
    private val sakRepository: SakRepository = repositoryProvider.provide()
    private val kravRepository: KravRepository = repositoryProvider.provide()
    private val stønadsperiodeRepository: StønadsperiodeRepository = repositoryProvider.provide()
    private val stønadsperiodeTidslinjeService = StønadsperiodeTidslinjeService(repositoryProvider)

    /**
     * Ikke-periodisert motstykke til [nårKravHarLøsning]: der dagens stønadsperiodetidslinje har en ny stønadsperiode
     * som krever ny vurdering av [definisjon] siden [vurdering] ble gjort.
     */
    fun nårNyStønadsperiodeSidenVurdering(
        definisjon: Definisjon,
        vurdering: VurderingsPunkt,
        kontekst: FlytKontekst,
    ): Tidslinje<Boolean> {
        return stønadsperiodeTidslinjeService.nårNyStønadsperiodeSidenVurdering(
            behandlingId = kontekst.behandlingId,
            forrigeBehandlingId = kontekst.forrigeBehandlingId,
            vurdering = vurdering,
            definisjon = definisjon,
        )
    }
    fun validerPerioder(
        bruker: Bruker,
        avklaringsbehovene: Avklaringsbehovene,
        løsning: PeriodisertAvklaringsbehovLøsning<*>,
        kontekst: FlytKontekst,
    ) {
        if (løsning.definisjon().erFrivillig()
            && løsning.løsningerForPerioder.isEmpty()
        ) {
            return
        }

        validerMotKravPerioder(bruker, kontekst, løsning)
        validerMotPerioderVedtakBehøverVurdering(kontekst, løsning, avklaringsbehovene)
    }

    private fun validerMotKravPerioder(
        bruker: Bruker,
        kontekst: FlytKontekst,
        løsning: PeriodisertAvklaringsbehovLøsning<*>
    ) {
        val vedtatteVurderinger = kontekst.forrigeBehandlingId?.let {
            løsning.hentVurderinger(
                kontekst.forrigeBehandlingId,
                repositoryProvider
            )
        }.orEmpty()
        val nye = løsning.somVurderinger(bruker, kontekst.behandlingId) + vedtatteVurderinger
        val kravMedUgyldigLøsning =
            nårKravHarLøsning(løsning.definisjon(), nye.gjeldendeVurderinger(), kontekst)
                .segmenter()
                .filter { !it.verdi }
        if (kravMedUgyldigLøsning.isNotEmpty()) {
            throw UgyldigForespørselException(
                "Mangler vurderinger på eller etter dato ${
                    kravMedUgyldigLøsning.joinToString(",") { it.periode.fom.tilNorskFormat() }
                } på grunn av krav"
            )
        }
    }

    private fun validerMotPerioderVedtakBehøverVurdering(
        kontekst: FlytKontekst,
        løsning: PeriodisertAvklaringsbehovLøsning<*>,
        avklaringsbehovene: Avklaringsbehovene
    ) {
        val behovForDefinisjon = avklaringsbehovene.hentBehovForDefinisjon(løsning.definisjon())
        if (behovForDefinisjon != null) {

            val perioderDekketAvLøsning = løsning.løsningerForPerioder.sortedBy { it.fom }
                .somTidslinje { Periode(fom = it.fom, tom = it.tom ?: Tid.MAKS) }
                .map { true }.komprimer()

            val perioderDekketAvVedtatteVurderinger = kontekst.forrigeBehandlingId?.let {
                løsning.hentLagredeLøstePerioder(it, repositoryProvider, gatewayProvider)
            }.orEmpty().map { true }.komprimer()

            val perioderDekket = perioderDekketAvVedtatteVurderinger.kombiner(
                perioderDekketAvLøsning,
                StandardSammenslåere.prioriterHøyreSideCrossJoin()
            ).komprimer()

            val perioderSomSkalLøses =
                behovForDefinisjon.perioderVedtaketBehøverVurdering().orEmpty().somTidslinje { it }

            val perioderSomManglerLøsning =
                perioderSomSkalLøses.leftJoin(perioderDekket) { _, periodeILøsning ->
                    periodeILøsning != null
                }.filter { !it.verdi }.perioder().toSet()

            if (perioderSomManglerLøsning.isNotEmpty()) {
                throw UgyldigForespørselException("Du mangler vurdering for ${perioderSomManglerLøsning.toHumanReadable()}")
            }
        }
    }

    fun nårKravHarLøsning(
        definisjon: Definisjon,
        gjeldendeVurderinger: Tidslinje<out PeriodisertVurdering>? = null,
        kontekst: FlytKontekst,
    ): Tidslinje<Boolean> {
        if (gjeldendeVurderinger == null) {
            /**
             * TODO: Fjern nullable gjeldendeVurderinger når alle steg er oppdatert
             * Dette er caset der vi ikke har oppdatert steget til å sende inn gjeldende vurderinger inn i avklaringsbehovservice.
             * Dette skal på sikt gjøres for alle periodiserte steg, og da skal denne casen fjernes.
             */
            return Tidslinje.empty()
        }

        if (!unleashGateway.erPåskruddForSak(
                BehandlingsflytFeature.NyttKravPeriodiserteAvklaringsbehov,
                "saksnumre"
            ) { sakRepository.hent(kontekst.sakId).saksnummer }
        ) {
            return Tidslinje.empty()
        }

        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId) ?: return Tidslinje.empty()
        return stønadsperiodeRepository.hentHvisEksisterer(kontekst.behandlingId)?.tilTidslinje(kravGrunnlag).orEmpty()
            .map { segmentPeriode, stønadsperiodeVurdering ->
                erKravDekketAvLøsning(
                    segmentPeriode,
                    stønadsperiodeVurdering,
                    definisjon,
                    gjeldendeVurderinger
                )
            }
    }

    private fun erKravDekketAvLøsning(
        kravPeriode: Periode,
        stønadsperiodeVurdering: StønadsperiodeVurdering,
        definisjon: Definisjon, gjeldendeVurderinger: Tidslinje<out PeriodisertVurdering>
    ): Boolean {
        return when (stønadsperiodeVurdering.relevantKravType) {
            RelevantKravType.NY_STØNADSPERIODE, RelevantKravType.MIGRERT_STØNADSPERIODE -> harVurderingForKrav(gjeldendeVurderinger, kravPeriode)

            is RelevantKravType.GJENOPPTAK_ETTER_STANS ->
                !stønadsperiodeVurdering.relevantKravType.stansetPå(definisjon)

            RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR -> !definisjon.måRevurderesEtterOpphør || harVurderingForKrav(
                gjeldendeVurderinger,
                kravPeriode
            )

            RelevantKravType.AVSLAG -> throw NotImplementedError()
        }
    }

    private fun harVurderingForKrav(
        gjeldendeVurderinger: Tidslinje<out PeriodisertVurdering>,
        kravPeriode: Periode
    ): Boolean = gjeldendeVurderinger.segmenter().any { (vurderingPeriode, _) ->
        kravPeriode.inneholder(vurderingPeriode.fom)
    }
}
