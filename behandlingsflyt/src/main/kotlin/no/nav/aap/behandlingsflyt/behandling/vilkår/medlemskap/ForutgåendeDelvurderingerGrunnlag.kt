package no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.somTidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import java.time.LocalDate

/** Vurdering av forutgående medlemskap for vinduet [[relevantDato] - 5 år, [relevantDato]]. */
data class ForutgåendeDelvurderingerGrunnlag(
    val kanBehandlesAutomatisk: Boolean,
    val tilhørighetVurdering: List<TilhørighetVurdering>,
    val relevantDato: LocalDate,
    val vurdertIBehandling: BehandlingId,
) {
    fun vurdering(): KanBehandlesAutomatiskVurdering =
        KanBehandlesAutomatiskVurdering(kanBehandlesAutomatisk, tilhørighetVurdering)
}

/**
 * Vurderingen av vinduet [[dato] - 5 år, [dato]] gjelder fra og med sin relevante dato
 * og til neste delvurdering overtar. Den siste gjelder uten sluttdato.
 */
fun List<ForutgåendeDelvurderingerGrunnlag>.kanVurderesAutomatiskTidslinje(): Tidslinje<Boolean> =
    sortedBy { it.relevantDato }
        .somTidslinje { Periode(it.relevantDato, Tid.MAKS) }
        .mapValue { it.kanBehandlesAutomatisk }
