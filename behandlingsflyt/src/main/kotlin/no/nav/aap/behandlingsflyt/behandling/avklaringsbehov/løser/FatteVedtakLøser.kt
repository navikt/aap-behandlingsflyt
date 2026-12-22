package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehovene
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.FatteVedtakLøsning
import no.nav.aap.behandlingsflyt.exception.KanIkkeVurdereEgneVurderingerException
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.lookup.repository.RepositoryProvider

class FatteVedtakLøser(
    private val avklaringsbehovRepository: AvklaringsbehovRepository,
    private val unleashGateway: UnleashGateway
) : AvklaringsbehovsLøser<FatteVedtakLøsning> {

    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        avklaringsbehovRepository = repositoryProvider.provide(),
        gatewayProvider.provide()
    )

    override fun løs(
        kontekst: AvklaringsbehovKontekst,
        løsning: FatteVedtakLøsning
    ): LøsningsResultat {
        val avklaringsbehovene =
            avklaringsbehovRepository.hentAvklaringsbehovene(behandlingId = kontekst.kontekst.behandlingId)

        val relevanteVurderinger = løsning.vurderinger.filter { Definisjon.forKode(it.definisjon).kreverToTrinn }
        relevanteVurderinger.all { it.valider() }
        validerAvklaringsbehovOppMotBruker(avklaringsbehovene, kontekst.bruker)

        // Uten retur avsluttes FATTE_VEDTAK som fullført, så da må alle vurderingene være besvart
        val skalSendesTilbake = relevanteVurderinger.any { it.godkjent == false }
        if (!skalSendesTilbake && relevanteVurderinger.any { it.godkjent == null }) {
            throw UgyldigForespørselException(
                "Alle vurderinger må være godkjent eller underkjent når ingen sendes tilbake"
            )
        }

        // Godkjenninger lagres også ved retur, ellers står tidligere underkjente behov igjen som åpne.
        // Delvis innsending er lov ved retur: vurderinger uten godkjent-verdi hoppes over.
        relevanteVurderinger.filter { it.godkjent != null }.forEach { vurdering ->
            avklaringsbehovene.vurderTotrinn(
                definisjon = Definisjon.forKode(vurdering.definisjon),
                godkjent = vurdering.godkjent!!,
                begrunnelse = vurdering.begrunnelse(),
                årsakTilRetur = if (vurdering.godkjent == false) vurdering.grunner.orEmpty() else emptyList(),
                vurdertAv = kontekst.bruker
            )
        }
        val sammenstiltBegrunnelse = sammenstillBegrunnelse(løsning)

        return LøsningsResultat(sammenstiltBegrunnelse)
    }

    private fun validerAvklaringsbehovOppMotBruker(avklaringsbehovene: Avklaringsbehovene, bruker: Bruker) {
        if (!unleashGateway.isEnabled(BehandlingsflytFeature.IngenValidering, bruker)
            && bruker in avklaringsbehovene.brukereSomIkkeKanBeslutte()
        ) {
            throw KanIkkeVurdereEgneVurderingerException()
        }
    }

    private fun sammenstillBegrunnelse(løsning: FatteVedtakLøsning): String {
        return løsning.vurderinger.filter { it.godkjent != null }.joinToString("\\n") { it.begrunnelse() }
    }

    override fun forBehov(): Definisjon {
        return Definisjon.FATTE_VEDTAK
    }
}
