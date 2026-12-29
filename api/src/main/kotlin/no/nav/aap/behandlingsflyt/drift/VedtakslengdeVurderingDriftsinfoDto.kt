package no.nav.aap.behandlingsflyt.drift

import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendring
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.Instant
import java.time.LocalDate

data class VedtakslengdeVurderingDriftsinfoDto(
    // TODO: Fjern fom og tom når aap-paw-patrol har tatt i bruk forrigeSluttdato
    val fom: LocalDate,
    val tom: LocalDate,
    val sluttdato: LocalDate,
    val forrigeSluttdato: LocalDate?,
    val utvidetMed: ÅrMedHverdager,
    val årsaker: List<VedtakslengdeÅrsak>,
    val vurdertAv: String,
    val opprettet: Instant,
    val manuellVurdering: Boolean,
    val erNy: Boolean
)

internal fun Vedtakslengdeendring.tilDriftsinfoDto(
    behandlingId: BehandlingId,
    startdato: LocalDate
) = VedtakslengdeVurderingDriftsinfoDto(
    fom = utvidelse(startdato)?.fom ?: vurdering.sluttdato,
    tom = vurdering.sluttdato,
    sluttdato = vurdering.sluttdato,
    forrigeSluttdato = forrigeSluttdato,
    utvidetMed = vurdering.utvidetMed,
    årsaker = vurdering.årsaker,
    vurdertAv = vurdering.vurdertAv.ident,
    opprettet = vurdering.opprettet,
    manuellVurdering = vurdering.vurdertManuelt,
    erNy = vurdering.vurdertIBehandling == behandlingId
)
