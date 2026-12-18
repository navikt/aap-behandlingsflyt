package no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt

import no.nav.aap.behandlingsflyt.behandling.beregning.Månedsinntekt
import java.time.Year

data class InntektGrunnlag(
    val inntekter: Set<InntektPerÅr>,
    val inntektPerMåned: Set<Månedsinntekt>
) {
    fun årMedLignetInntekt(): Set<Year> {
        return inntekter.map { it.år }.toSet()
    }

    fun årMedRapportertMånedsinntekt(): Set<Year> {
        return inntektPerMåned.map { Year.of(it.årMåned.year) }.toSet()
    }
}