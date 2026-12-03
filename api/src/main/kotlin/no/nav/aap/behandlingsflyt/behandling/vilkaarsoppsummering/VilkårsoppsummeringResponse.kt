package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvResponse
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import java.time.LocalDate

data class VilkårsoppsummeringResponse(
    val kort: List<VilkårskortDto>
) {
    override fun toString() = "VilkårsoppsummeringResponse"
}

data class VilkårskortDto(
    val avklaringsbehovKode: AvklaringsbehovKode,
    val perioder: List<VilkårsperiodeDto>,
    /** Hvem som kvalitetssikret vilkåret. Gjelder hele avklaringsbehovet, ikke enkeltperioder. */
    val kvalitetssikretAv: VurdertAvResponse? = null,
    /** Hvem som tok totrinnsbeslutningen for vilkåret. Gjelder hele avklaringsbehovet, ikke enkeltperioder. */
    val besluttetAv: VurdertAvResponse? = null,
) {
    override fun toString() = "VilkårskortDto"
}

data class VilkårsperiodeDto(
    val fom: LocalDate?,
    val tom: LocalDate?,
    val status: VurderingStatus?,
    val innhold: VurderingInnhold,
    val erNy: Boolean,
    /** Hvem som skrev vurderingen for denne perioden. */
    val vurdertAv: VurdertAvResponse?,
    val tidligereVurderinger: List<TidligereVurderingDto>
) {
    override fun toString() = "VilkårsperiodeDto"
}

data class TidligereVurderingDto(
    val fom: LocalDate?,
    val tom: LocalDate?,
    val status: VurderingStatus?,
    val innhold: VurderingInnhold,
    val vurdertAv: VurdertAvResponse?
) {
    override fun toString() = "TidligereVurderingDto"
}
