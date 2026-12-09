package no.nav.aap.krav

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav

/**
 * Kobler relevante krav fra søknad med avslag etter § 11-27.
 *
 * En sak kan ha flere relevante krav, men bare ett *åpent* krav, det vil si ett krav uten avslag etter § 11-27.
 * Det åpne kravet må være kravet med senest søknadsdato. Kravet med avslag avsluttes av det neste kravet.
 *
 * Migrerte krav er ikke med: § 11-27 vurderes bare for krav fra søknad (se [Avslag11_27Grunnlag]).
 */
@Suppress("ClassName")
class KravOgAvslag11_27(
    private val kravGrunnlag: KravGrunnlag,
    private val avslag11_27Grunnlag: Avslag11_27Grunnlag?,
) {
    private val referanserMedAvslag = avslag11_27Grunnlag
        ?.gjeldendeVurderinger()
        .orEmpty()
        .filter { it.skalAvslås1127 == true }
        .map { it.referanse }
        .toSet()

    /** Gjeldende relevante krav fra søknad, sortert etter søknadsdato. */
    fun relevanteSøknadskravSortert(): List<RelevantSøknadKrav> =
        kravGrunnlag.gjeldendeSøknadKrav().sortedBy { it.søknadsdato.dato }

    fun harAvslag11_27(krav: RelevantSøknadKrav): Boolean = krav.referanse in referanserMedAvslag

    /** Relevante krav fra søknad uten avslag etter § 11-27, sortert etter søknadsdato. */
    fun åpneKrav(): List<RelevantSøknadKrav> =
        relevanteSøknadskravSortert().filterNot { harAvslag11_27(it) }

    /**
     * Åpne krav som må få avslag etter § 11-27 før behandlingen kan gå videre: alle åpne krav unntatt kravet med
     * senest søknadsdato. Tom liste betyr at saken har høyst ett åpent krav, og at det i så fall er det siste.
     */
    fun kravSomMåAvslås(): List<RelevantSøknadKrav> {
        val sisteKrav = relevanteSøknadskravSortert().lastOrNull() ?: return emptyList()
        return åpneKrav().filterNot { it.referanse == sisteKrav.referanse }
    }
}
