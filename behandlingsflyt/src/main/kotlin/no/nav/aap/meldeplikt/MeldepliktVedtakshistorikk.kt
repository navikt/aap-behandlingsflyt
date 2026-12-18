package no.nav.aap.meldeplikt

import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.type.Periode
import java.time.LocalDateTime

/** Et fattet vedtak i saken, og periodene brukeren fikk rett i etter vedtaket. */
data class VedtakMedRett(
    val vedtakstidspunkt: LocalDateTime,
    val perioderMedRett: List<Periode>,
) {
    fun harRettI(periode: Periode): Boolean = perioderMedRett.any { it.overlapper(periode) }
}

/**
 * Brukeren melder seg for en meldeperiode ved å sende meldekortet for forrige meldeperiode i starten av perioden.
 * Det forutsetter at brukeren, da meldeperioden startet, hadde et vedtak med rett i både forrige og denne
 * meldeperioden. Hvilket vedtak som gjaldt, avhenger av perioden: et senere vedtak med tilbakevirkende kraft
 * endrer ikke hva brukeren kunne gjøre den gangen.
 *
 * Returnerer meldeperiodene brukeren ikke kunne melde seg for, med begrunnelse.
 */
object MeldepliktVedtakshistorikk {
    fun meldeperioderBrukerIkkeKunneMeldeSegFor(
        vedtakshistorikk: List<VedtakMedRett>,
        meldeperioder: List<Periode>,
    ): Tidslinje<MeldepliktVurdering> {
        val sorterteMeldeperioder = meldeperioder.distinct().sortedBy { it.fom }

        return sorterteMeldeperioder.mapIndexedNotNull { index, meldeperiode ->
            val forrigeMeldeperiode = sorterteMeldeperioder.getOrNull(index - 1)
                ?.takeIf { it.tom == meldeperiode.fom.minusDays(1) }
                ?: Periode(meldeperiode.fom.minusDays(14), meldeperiode.fom.minusDays(1))

            // Vedtak fattet samme dag som meldeperioden starter, regnes ikke med (som for vedtaksdato i dag).
            val vedtakDaPeriodenStartet = vedtakshistorikk
                .filter { it.vedtakstidspunkt.toLocalDate() < meldeperiode.fom }
                .maxByOrNull { it.vedtakstidspunkt }

            val vurdering = when {
                vedtakDaPeriodenStartet == null || !vedtakDaPeriodenStartet.harRettI(meldeperiode) ->
                    MeldepliktVurdering.FørVedtak

                !vedtakDaPeriodenStartet.harRettI(forrigeMeldeperiode) ->
                    MeldepliktVurdering.FørsteMeldeperiodeMedRett

                else -> null
            }
            vurdering?.let { Segment(meldeperiode, it) }
        }.let(::Tidslinje)
    }
}
