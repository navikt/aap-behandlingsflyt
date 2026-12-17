package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler

import java.time.Instant

/**
 * Når en ikke-periodisert vurdering ble gjort, brukt til å avgjøre om krav har endret seg siden.
 *
 * @param tidspunkt Når vurderingen ble opprettet. Må settes fra kode (ikke database-default), slik at den
 * er sammenlignbar med `opprettet` på krav og stønadsperiode.
 * @param erVedtatt Sann når vurderingen er den samme som i forrige behandling, altså kopiert og ikke gjort i denne
 * behandlingen. Rekkefølgen mellom behandlinger følger `forrigeBehandlingId`, aldri opprettet-tidspunkt,
 * fordi faststrack-behandlinger kan avsluttes før en åpen behandling som er opprettet tidligere.
 */
data class VurderingsPunkt(
    val tidspunkt: Instant,
    val erVedtatt: Boolean,
)
