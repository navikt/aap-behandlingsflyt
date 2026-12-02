package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning

import no.nav.aap.behandlingsflyt.behandling.beregning.Beregning.Companion.treÅrForutFor
import java.time.LocalDate
import java.time.Year

data class BeregningGrunnlag(
    val tidspunktVurdering: BeregningstidspunktVurdering?,
    val yrkesskadeBeløpVurdering: BeregningYrkeskaderBeløpVurdering?
) {
    fun harFastsattNedsattArbeidsevneEllerStudieevneDato(): Boolean {
        val nedsattArbeidsevneDato = tidspunktVurdering?.nedsattArbeidsevneEllerStudieevneDato
        return nedsattArbeidsevneDato != null
    }

    fun utledRelevanteYtterligereNedsattÅr(): Set<Year>? {
        return tidspunktVurdering?.ytterligereNedsattArbeidsevneDato?.let(::treÅrForutFor)
    }

    /**
     * Returnerer en mengde av de tre foregående årene fra nedsettelsesdatoen og
     * dato for ytterligere nedsatt arbeidsevne.
     *
     * Dersom nedsettelsesdato ikke er satt, returneres en tom mengde.
     */
    fun utledAlleRelevanteÅr(): Set<Year> {
        val nedsettelsesDato =
            tidspunktVurdering?.nedsattArbeidsevneEllerStudieevneDato ?: return emptySet()
        val ytterligereNedsattArbeidsevneDato =
            tidspunktVurdering.ytterligereNedsattArbeidsevneDato

        return utledAlleRelevanteÅr(nedsettelsesDato, ytterligereNedsattArbeidsevneDato)
    }

    fun utledAlleRelevanteÅr(
        nedsettelsesDato: LocalDate,
        ytterligereNedsattArbeidsevneDato: LocalDate?
    ): Set<Year> {
        val datoerForInnhenting = setOfNotNull(nedsettelsesDato, ytterligereNedsattArbeidsevneDato)
        return datoerForInnhenting.flatMap(::treÅrForutFor).toSortedSet()
    }
}