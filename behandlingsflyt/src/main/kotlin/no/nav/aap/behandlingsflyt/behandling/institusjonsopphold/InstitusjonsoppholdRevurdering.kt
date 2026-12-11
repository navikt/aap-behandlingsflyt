package no.nav.aap.behandlingsflyt.behandling.institusjonsopphold

import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjon
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid

fun berørteInstitusjonsperioder(
    tidligere: List<Segment<Institusjon>>,
    nye: List<Segment<Institusjon>>,
    rettighetsperiode: Periode
): List<Periode> {
    val før = grupperSammenhengendeOppholdSegmenter(finnRelevanteOppholdSegmenter(tidligere, rettighetsperiode)).toSet()
    val etter = grupperSammenhengendeOppholdSegmenter(finnRelevanteOppholdSegmenter(nye, rettighetsperiode)).toSet()
    val endret = (før - etter) + (etter - før)
    if (endret.isEmpty()) return emptyList()

    // Endret reduksjon i én kjede kan påvirke reduksjon ved et nytt opphold innen tre måneder.
    val berørte = endret.toMutableSet()
    for (kjede in (før + etter).sortedBy { it.periode.fom }) {
        if (berørte.any {
                it.periode.fom < kjede.periode.fom &&
                    !kjede.periode.fom.isAfter(minOf(it.periode.tom, Tid.MAKS.minusMonths(3)).plusMonths(3))
            }) {
            berørte.add(kjede)
        }
    }

    return berørte.map { Periode(maxOf(it.periode.fom, rettighetsperiode.fom), minOf(it.periode.tom, rettighetsperiode.tom)) }
}
