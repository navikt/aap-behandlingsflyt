package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarOvergangArbeidLøsning
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderingerImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.uføre.UføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.uføre.tilTidslinje
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.periodisering.FlytKontekstMedPeriodeService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekst
import no.nav.aap.behandlingsflyt.utils.toHumanReadable
import no.nav.aap.bistandsbehov.BistandRepository
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.orEmpty
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.overgangarbeid.OvergangArbeidGrunnlag
import no.nav.aap.overgangarbeid.OvergangArbeidRepository
import no.nav.aap.overgangarbeid.OvergangArbeidSteg.Companion.type
import no.nav.aap.overgangarbeid.OvergangArbeidValidering.nårVurderingErKonsistent
import no.nav.aap.overgangarbeid.OvergangArbeidVurdering

class AvklarOvergangArbeidLøser(
    private val behandlingRepository: BehandlingRepository,
    private val overgangArbeidRepository: OvergangArbeidRepository,
    private val tidligereVurderinger: TidligereVurderinger,
    private val sykdomRepository: SykdomRepository,
    private val bistandRepository: BistandRepository,
    private val uføreRepository: UføreRepository,
    private val vilkårsresultatRepository: VilkårsresultatRepository,
    private val flytKontekstMedPeriodeService: FlytKontekstMedPeriodeService
) : AvklaringsbehovsLøser<AvklarOvergangArbeidLøsning> {

    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        behandlingRepository = repositoryProvider.provide(),
        overgangArbeidRepository = repositoryProvider.provide(),
        tidligereVurderinger = TidligereVurderingerImpl(repositoryProvider, gatewayProvider),
        sykdomRepository = repositoryProvider.provide(),
        bistandRepository = repositoryProvider.provide(),
        uføreRepository = repositoryProvider.provide(),
        vilkårsresultatRepository = repositoryProvider.provide(),
        flytKontekstMedPeriodeService = FlytKontekstMedPeriodeService(repositoryProvider, gatewayProvider),
    )

    override fun løs(
        kontekst: AvklaringsbehovKontekst,
        løsning: AvklarOvergangArbeidLøsning
    ): LøsningsResultat {
        val behandling = behandlingRepository.hent(kontekst.kontekst.behandlingId)

        val nyeVurderinger = løsning.løsningerForPerioder
            .map { it.tilOvergangArbeidVurdering(kontekst.bruker, kontekst.behandlingId()) }

        val gamleVurderinger = behandling.forrigeBehandlingId
            ?.let { overgangArbeidRepository.hentHvisEksisterer(it) }
            ?.vurderinger
            ?: emptyList()

        validerVurdertePerioder(kontekst.kontekst, nyeVurderinger + gamleVurderinger)
        overgangArbeidRepository.lagre(
            behandlingId = behandling.id,
            overgangArbeidVurderinger = nyeVurderinger + gamleVurderinger
        )

        return LøsningsResultat(
            begrunnelse = nyeVurderinger.joinToString(separator = "\n\n") { it.begrunnelse }
        )
    }

    override fun forBehov(): Definisjon {
        return Definisjon.AVKLAR_OVERGANG_ARBEID
    }

    private fun validerVurdertePerioder(
        kontekst: FlytKontekst,
        vurderinger: List<OvergangArbeidVurdering>
    ) {
        val vurderingerTidslinje = OvergangArbeidGrunnlag(
            vurderinger = vurderinger
        ).gjeldendeVurderinger()

        val flytKontekstMedPerioder = flytKontekstMedPeriodeService.utled(kontekst, type())
        val utfall = tidligereVurderinger.behandlingsutfall(flytKontekstMedPerioder, type())

        val sykdomsvurderinger = sykdomRepository.hentHvisEksisterer(kontekst.behandlingId)
            ?.somSykdomsvurderingstidslinje()
            .orEmpty()

        val bistandsvurderinger = bistandRepository.hentHvisEksisterer(kontekst.behandlingId)
            ?.somBistandsvurderingstidslinje()
            .orEmpty()

        val uføreTidslinje =
            uføreRepository.hentHvisEksisterer(kontekst.behandlingId)?.vedtak?.tilTidslinje().orEmpty()

        val overgangUføreVilkårTidslinje = vilkårsresultatRepository.hent(kontekst.behandlingId)
            .tidslinjeFor(Vilkårtype.OVERGANGUFØREVILKÅRET)

        val relevantePerioder = nårVurderingErKonsistent(
            vurderingerTidslinje,
            sykdomsvurderinger,
            bistandsvurderinger,
            overgangUføreVilkårTidslinje,
            uføreTidslinje,
            utfall,
            flytKontekstMedPerioder.rettighetsperiode
        )

        val inkonsistentePerioder = Tidslinje.map2(
            vurderingerTidslinje,
            relevantePerioder
        ) { vurdering, vurderingRelevantForPeriode ->
            (vurdering == null || vurderingRelevantForPeriode != false)
        }.filter { !it.verdi }.komprimer().perioder().toSet()

        if (inkonsistentePerioder.isNotEmpty()) {
            throw UgyldigForespørselException("Vurderingene for ${inkonsistentePerioder.toHumanReadable()} stemmer ikke med periodene for andre vurderinger i sykdomssteget.")
        }
    }
}