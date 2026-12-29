package no.nav.aap.behandlingsflyt.behandling.vedtakslengde

import no.nav.aap.behandlingsflyt.PeriodiserteVurderingerDto
import no.nav.aap.behandlingsflyt.VurderingDto
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurderingerMetaResponse
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvService
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendring
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.komponenter.type.Periode
import java.time.LocalDate

data class VedtakslengdeGrunnlagResponse(
    override val harTilgangTilÅSaksbehandle: Boolean,
    /** Sluttdatoen i forrige vedtak. Null hvis det ikke finnes et vedtak med vedtakslengde. */
    val vedtattSluttdato: LocalDate?,
    override val sisteVedtatteVurderinger: List<VedtakslengdeVurderingResponse>,
    override val nyeVurderinger: List<VedtakslengdeVurderingResponse>,
    override val kanVurderes: List<Periode>,
    override val behøverVurderinger: List<Periode>,
    override val ikkeRelevantePerioder: List<Periode>,
) : PeriodiserteVurderingerDto<VedtakslengdeVurderingResponse>

data class VedtakslengdeVurderingResponse(
    // TODO: Fjern fom og tom når frontend har tatt i bruk forrigeSluttdato
    override val fom: LocalDate,
    override val tom: LocalDate?,
    override val vurderingerMeta: VurderingerMetaResponse,
    val sluttdato: LocalDate,
    /** Sluttdatoen som gjaldt før vurderingen. Lik [sluttdato] når vurderingen beholder den, null for den første. */
    val forrigeSluttdato: LocalDate?,
    val utvidetMed: ÅrMedHverdager,
    val begrunnelse: String,
    val årsaker: List<VedtakslengdeÅrsak>,
    val manuellVurdering: Boolean
) : VurderingDto

fun Vedtakslengdeendring.toResponse(
    vurdertAvService: VurdertAvService,
    startdato: LocalDate,
) = VedtakslengdeVurderingResponse(
    fom = utvidelse(startdato)?.fom ?: vurdering.sluttdato,
    tom = vurdering.sluttdato,
    vurderingerMeta = vurdertAvService.byggVurderingerMeta(
        definisjon = Definisjon.AVKLAR_VEDTAKSLENGDE,
        behandlingId = vurdering.vurdertIBehandling,
        vurdertAv = vurdertAvService.medNavnOgEnhet(vurdering.vurdertAv, vurdering.opprettet),
    ),
    sluttdato = vurdering.sluttdato,
    forrigeSluttdato = forrigeSluttdato,
    utvidetMed = vurdering.utvidetMed,
    begrunnelse = vurdering.begrunnelse,
    årsaker = vurdering.årsaker,
    manuellVurdering = vurdering.vurdertManuelt
)