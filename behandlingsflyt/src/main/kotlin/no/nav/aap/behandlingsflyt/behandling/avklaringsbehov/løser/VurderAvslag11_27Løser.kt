package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.VurderAvslag11_27Løsning
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.avslag11_27.flate.Avslag11_27VurderingDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravValidering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.krav.KravOgAvslag11_27
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.Instant
import java.util.*

class VurderAvslag11_27Løser(
    private val behandlingRepository: BehandlingRepository,
    private val avslag11_27repository: Avslag11_27Repository,
    private val kravRepository: KravRepository,
    private val unleashGateway: UnleashGateway,
) : AvklaringsbehovsLøser<VurderAvslag11_27Løsning> {

    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        behandlingRepository = repositoryProvider.provide(),
        avslag11_27repository = repositoryProvider.provide(),
        kravRepository = repositoryProvider.provide(),
        unleashGateway = gatewayProvider.provide(),
    )

    override fun løs(
        kontekst: AvklaringsbehovKontekst,
        løsning: VurderAvslag11_27Løsning
    ): LøsningsResultat {
        // KravManuellVurdering erstatter Avslag11_27. Togglen skal ikke skrus av igjen etter at den har vært på:
        // saker kan da ha flere krav, som helautomatikken ikke håndterer.
        check(unleashGateway.isEnabled(BehandlingsflytFeature.KravManuellVurdering)) {
            "KravManuellVurdering er avskrudd, men løsningen ble kalt. Behandling: ${kontekst.behandlingId()}"
        }

        val vurdertAv = kontekst.bruker.ident
        val forrigeBehandlingId = behandlingRepository.hent(kontekst.kontekst.behandlingId).forrigeBehandlingId
        val vurderinger = tilAvslag11_27Vurderinger(
            løsning.avslag11_27Vurdering.vurderinger,
            vurdertAv,
            kontekst.behandlingId()
        )

        val gjeldendeVedtatte =
            forrigeBehandlingId?.let { avslag11_27repository.hentHvisEksisterer(it) }?.vurderinger.orEmpty()

        val alleVurderinger = vurderinger + gjeldendeVedtatte

        // Hindrer også at et avslag fjernes slik at saken får flere krav uten avslag etter § 11-27.
        kravRepository.hentHvisEksisterer(kontekst.behandlingId())?.let { kravGrunnlag ->
            val etter = KravOgAvslag11_27(kravGrunnlag, Avslag11_27Grunnlag(alleVurderinger))
            KravValidering.validerAvslag11_27MotKrav(etter)
            KravValidering.validerNyeKravVurdertEtterEndredeKrav(
                før = KravOgAvslag11_27(
                    kravGrunnlag,
                    avslag11_27repository.hentHvisEksisterer(kontekst.behandlingId())
                ),
                etter = etter,
                behandlingId = kontekst.behandlingId(),
            )
        }

        avslag11_27repository.lagre(kontekst.behandlingId(), alleVurderinger)

        return LøsningsResultat(løsning.avslag11_27Vurdering.vurderinger.joinToString(" ") { it.begrunnelse })
    }

    override fun forBehov(): Definisjon {
        return Definisjon.VURDER_AVSLAG_11_27
    }

    private fun tilAvslag11_27Vurderinger(
        nyeVurderinger: List<Avslag11_27VurderingDto>,
        vurdertAv: String,
        behandlingId: BehandlingId
    ): Set<Avslag11_27Vurdering> = nyeVurderinger.map { vurdering ->
        Avslag11_27Vurdering(
            referanse = Kravreferanse(UUID.fromString(vurdering.referanse)),
            skalAvslås1127 = vurdering.skalAvslås1127,
            brukersYtelse = vurdering.brukersYtelse,
            brukersYtelseTom = vurdering.brukersYtelseTom,
            harSykepengegrunnlagOver2G = vurdering.harSykepengegrunnlagOver2G,
            harArbeidsgiverSykepengerUtbetaling = vurdering.harArbeidsgiverSykepengerUtbetaling,
            harAnnenFullYtelse = vurdering.harAnnenFullYtelse,
            begrunnelse = vurdering.begrunnelse,
            vurdertIBehandling = behandlingId,
            vurdertAv = Bruker(vurdertAv),
            opprettet = Instant.now(),
        )
    }.toSet()
}
