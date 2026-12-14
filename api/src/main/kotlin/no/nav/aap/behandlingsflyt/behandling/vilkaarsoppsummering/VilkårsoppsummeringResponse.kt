package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.grunnlag.samordning.SamordningYtelseDTO
import no.nav.aap.behandlingsflyt.behandling.tidligerevurderinger.TidligereVurderingerDto
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvResponse
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import no.nav.aap.komponenter.type.Periode
import java.time.LocalDate

data class VilkårsoppsummeringResponse(
    val avklaringsbehov: List<AvklaringsbehovVurderingerDto>
) {
    override fun toString() = "VilkårsoppsummeringResponse"
}

data class AvklaringsbehovVurderingerDto(
    val avklaringsbehovKode: AvklaringsbehovKode,
    val vurderinger: List<PeriodevurderingDto>,
    val kvalitetssikretAv: VurdertAvResponse? = null,
    val besluttetAv: VurdertAvResponse? = null,
    /** Foreløpig utfall. Kun satt for avklaringsbehovet «Individuell begrunnelse». */
    val foreløpigBehandlingsutfall: TidligereVurderingerDto? = null,
    /** Grunnlag fra søknad og register. Kun satt for avklaringsbehovet «Samordning gradering». */
    val samordningGrunnlag: SamordningGraderingOppsummeringGrunnlagDto? = null,
) {
    override fun toString() = "AvklaringsbehovVurderingerDto"
}

data class SamordningGraderingOppsummeringGrunnlagDto(
    val ytelser: List<SamordningYtelseDTO>,
    val mottarSykepenger: Boolean? = null,
    val feriePerioder: List<Periode> = emptyList(),
    val ferieDager: Int? = null,
) {
    override fun toString() = "SamordningGraderingOppsummeringGrunnlagDto"
}

data class PeriodevurderingDto(
    val fom: LocalDate?,
    val tom: LocalDate?,
    val status: VurderingStatus?,
    val innhold: VurderingInnhold,
    val vurdertIDenneBehandlingen: Boolean,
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
