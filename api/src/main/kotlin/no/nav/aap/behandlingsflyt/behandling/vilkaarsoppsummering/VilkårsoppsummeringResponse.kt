package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvResponse
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import java.time.LocalDate

data class VilkårsoppsummeringResponse(
    val avklaringsbehov: List<AvklaringsbehovVurderingerDto>
) {
    override fun toString() = "VilkårsoppsummeringResponse"
}

data class AvklaringsbehovVurderingerDto(
    val avklaringsbehovKode: AvklaringsbehovKode,
    val vurderinger: List<PeriodevurderingDto>,
    /** Hvem som kvalitetssikret vilkåret. Gjelder hele avklaringsbehovet, ikke enkeltperioder. */
    val kvalitetssikretAv: VurdertAvResponse? = null,
    /** Hvem som tok totrinnsbeslutningen for vilkåret. Gjelder hele avklaringsbehovet, ikke enkeltperioder. */
    val besluttetAv: VurdertAvResponse? = null,
) {
    override fun toString() = "AvklaringsbehovVurderingerDto"
}

data class PeriodevurderingDto(
    val fom: LocalDate?,
    val tom: LocalDate?,
    val status: VurderingStatus?,
    val innhold: VurderingInnhold,
    val vurdertIDenneBehandlingen: Boolean,
    /** Hvem som skrev vurderingen for denne perioden. */
    val vurdertAv: VurdertAvResponse?,
    val tidligereVurderinger: List<TidligerePeriodevurderingDto>
) {
    override fun toString() = "PeriodevurderingDto"
}

data class TidligerePeriodevurderingDto(
    val fom: LocalDate?,
    val tom: LocalDate?,
    val status: VurderingStatus?,
    val innhold: VurderingInnhold,
    val vurdertAv: VurdertAvResponse?
) {
    override fun toString() = "TidligerePeriodevurderingDto"
}
