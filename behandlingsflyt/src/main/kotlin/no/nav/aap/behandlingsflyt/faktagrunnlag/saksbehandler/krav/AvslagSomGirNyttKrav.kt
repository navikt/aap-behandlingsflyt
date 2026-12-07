package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId

/**
 * Avgjør hvilke krav i en tidligere behandling som er avslått på en måte som gjør at søknader mottatt etter kravet
 * skal bli nytt krav. Kriteriet er samlet her så det er lett å bytte.
 */
fun interface AvslagSomGirNyttKrav {
    fun avslåtteKrav(forrigeBehandlingId: BehandlingId): Set<Kravreferanse>
}

/**
 * Avslag på § 11-27: krav som har en gjeldende [no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering]
 * med `skalAvslås1127 == true`. Avslaget gjelder kravets segment i kravtidslinjen, og vurderingen har prioritet over
 * samordning i vilkårsresultatet, så dette er det samme som `IKKE_OPPFYLT` med `ANNEN_FULL_YTELSE_AVSLAG`.
 * Sjekker ikke om § 11-27 er eneste avslagsgrunn.
 */
class Avslag11_27FraVurderinger(
    private val avslag11_27Repository: Avslag11_27Repository,
) : AvslagSomGirNyttKrav {
    override fun avslåtteKrav(forrigeBehandlingId: BehandlingId): Set<Kravreferanse> {
        return avslag11_27Repository.hentHvisEksisterer(forrigeBehandlingId)
            ?.gjeldendeVurderinger()
            .orEmpty()
            .filter { it.skalAvslås1127 == true }
            .map { it.referanse }
            .toSet()
    }
}
