package no.nav.aap.behandlingsflyt.behandling.vedtakslengde

import no.nav.aap.behandlingsflyt.PeriodiserteVurderingerDto
import no.nav.aap.behandlingsflyt.VurderingDto
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurderingerMetaResponse
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvService
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendring
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendringstype
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.komponenter.type.Periode
import java.time.LocalDate

data class VedtakslengdeGrunnlagResponse(
    override val harTilgangTilÅSaksbehandle: Boolean,
    override val sisteVedtatteVurderinger: List<VedtakslengdeVurderingResponse>,
    override val nyeVurderinger: List<VedtakslengdeVurderingResponse>,
    override val kanVurderes: List<Periode>,
    override val behøverVurderinger: List<Periode>,
    override val ikkeRelevantePerioder: List<Periode>,
    /** Null når toggelen VedtakslengdeBeslutninger er av. Skal erstatte de periodiserte vurderingene over. */
    val beslutninger: VedtakslengdeBeslutningerResponse?,
) : PeriodiserteVurderingerDto<VedtakslengdeVurderingResponse>

data class VedtakslengdeBeslutningerResponse(
    /** Sluttdatoen i forrige vedtak. Null hvis det ikke finnes et vedtak med vedtakslengde. */
    val vedtattSluttdato: LocalDate?,
    /** Eldste først. */
    val vedtatte: List<VedtakslengdeBeslutningResponse>,
    /** Kan ha én automatisk og én manuell. Finnes begge, gjelder den manuelle. */
    val nye: List<VedtakslengdeBeslutningResponse>,
)

data class VedtakslengdeBeslutningResponse(
    val endring: Vedtakslengdeendringstype,
    val sluttdato: LocalDate,
    /** Sluttdatoen som gjaldt før beslutningen. Null for den første. */
    val forrigeSluttdato: LocalDate?,
    val begrunnelse: String,
    val årsaker: List<VedtakslengdeÅrsak>,
    val manuellVurdering: Boolean,
    val vurderingerMeta: VurderingerMetaResponse,
)

internal fun utledBeslutninger(
    vedtattGrunnlag: VedtakslengdeGrunnlag?,
    nyeVurderinger: List<VedtakslengdeVurdering>,
    vurdertAvService: VurdertAvService,
): VedtakslengdeBeslutningerResponse {
    // Samme sluttdato som AvklarVedtakslengdeLøser validerer mot
    val vedtattSluttdato = vedtattGrunnlag?.gjeldendeVurdering()?.sluttdato
    return VedtakslengdeBeslutningerResponse(
        vedtattSluttdato = vedtattSluttdato,
        vedtatte = vedtattGrunnlag?.historikk().orEmpty().map { it.tilBeslutningResponse(vurdertAvService) },
        nye = nyeVurderinger.map {
            Vedtakslengdeendring(it, vedtattSluttdato).tilBeslutningResponse(vurdertAvService)
        },
    )
}

private fun Vedtakslengdeendring.tilBeslutningResponse(vurdertAvService: VurdertAvService) =
    VedtakslengdeBeslutningResponse(
        endring = type,
        sluttdato = vurdering.sluttdato,
        forrigeSluttdato = forrigeSluttdato,
        begrunnelse = vurdering.begrunnelse,
        årsaker = vurdering.årsaker,
        manuellVurdering = vurdering.vurdertManuelt,
        vurderingerMeta = vurdertAvService.byggVurderingerMeta(
            definisjon = Definisjon.AVKLAR_VEDTAKSLENGDE,
            behandlingId = vurdering.vurdertIBehandling,
            vurdertAv = vurdertAvService.medNavnOgEnhet(vurdering.vurdertAv, vurdering.opprettet),
        ),
    )

data class VedtakslengdeVurderingResponse(
    override val fom: LocalDate,
    override val tom: LocalDate?,
    override val vurderingerMeta: VurderingerMetaResponse,
    val sluttdato: LocalDate,
    val utvidetMed: ÅrMedHverdager,
    val begrunnelse: String,
    val årsaker: List<VedtakslengdeÅrsak>,
    val manuellVurdering: Boolean
) : VurderingDto

fun VedtakslengdeVurdering.toResponse(
    vurdertAvService: VurdertAvService,
    periode: Periode,
) = VedtakslengdeVurderingResponse(
    fom = periode.fom,
    tom = periode.tom,
    vurderingerMeta = vurdertAvService.byggVurderingerMeta(
        definisjon = Definisjon.AVKLAR_VEDTAKSLENGDE,
        behandlingId = vurdertIBehandling,
        vurdertAv = vurdertAvService.medNavnOgEnhet(vurdertAv, opprettet),
    ),
    sluttdato = sluttdato,
    utvidetMed = utvidetMed,
    begrunnelse = begrunnelse,
    årsaker = årsaker,
    manuellVurdering = vurdertManuelt
)