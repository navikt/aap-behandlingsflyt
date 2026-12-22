package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.LocalDateTime

/**
 * Et opphold i utlandet som veileder har vurdert. Delvis godkjenning gjøres ved å dele oppholdet i to:
 * én delperiode blant de godkjente og én blant de underkjente.
 *
 * @param land landkode etter ISO 3166-1 alfa-3
 */
data class Opphold(
    val land: String,
    val periode: Periode,
    val vurdertAv: Bruker,
    val vurdertTidspunkt: LocalDateTime,
    val vurdertIBehandling: BehandlingId,
)

/** Saksbehandlers samlede utfall for søknaden i én behandling. */
enum class SøknadOmUtenlandsoppholdUtfall {
    GODKJENT,
    UNDERKJENT,
    DELVIS_GODKJENT,

    /**
     * Behandlingen retter vedtatte opphold.
     */
    ENDRET,

    /**
     * Ikke relevant å vurdere
     */
    SKAL_IKKE_VURDERES,
}

data class SøknadOmUtenlandsoppholdBegrunnelse(
    val utfall: SøknadOmUtenlandsoppholdUtfall,
    val begrunnelse: String,
    val vurdertAv: Bruker,
    val vurdertTidspunkt: LocalDateTime,
    val vurdertIBehandling: BehandlingId,
)

data class SøknadOmUtenlandsoppholdGrunnlag(
    val godkjente: List<Opphold>,
    val underkjente: List<Opphold>,
    val begrunnelser: List<SøknadOmUtenlandsoppholdBegrunnelse>,
) {
    fun erVurdertI(behandlingId: BehandlingId): Boolean =
        begrunnelser.any { it.vurdertIBehandling == behandlingId }

    fun alleOpphold(): List<Opphold> = godkjente + underkjente

    companion object {
        /**
         * Bygger grunnlaget for denne behandlingen fra forrige behandlingsgrunnlag og innsendingen:
         * vedtatte opphold minus slettede, pluss nye. Vedtatte opphold som ikke slettes, beholder
         * `vurdertAv`. Alt som er vurdert tidligere i denne behandlingen, erstattes.
         */
        fun medNyVurdering(
            vedtatt: SøknadOmUtenlandsoppholdGrunnlag?,
            innsending: InnsendteUtenlandsoppholdVurderinger,
            utfall: SøknadOmUtenlandsoppholdUtfall,
            begrunnelse: String,
            vurdertAv: Bruker,
            vurdertTidspunkt: LocalDateTime,
            behandlingId: BehandlingId,
        ): SøknadOmUtenlandsoppholdGrunnlag {
            val slettede = innsending.slettede.toSet()
            fun List<Opphold>.utenSlettede(godkjent: Boolean) =
                filterNot { OppholdNøkkel(godkjent, it.land, it.periode) in slettede }
            fun List<NyttOpphold>.tilOpphold() = map {
                Opphold(it.land, it.periode, vurdertAv, vurdertTidspunkt, behandlingId)
            }

            return SøknadOmUtenlandsoppholdGrunnlag(
                godkjente = (vedtatt?.godkjente.orEmpty().utenSlettede(godkjent = true) + innsending.nye.godkjente.tilOpphold())
                    .sortedBy { it.periode.fom },
                underkjente = (vedtatt?.underkjente.orEmpty().utenSlettede(godkjent = false) + innsending.nye.underkjente.tilOpphold())
                    .sortedBy { it.periode.fom },
                begrunnelser = vedtatt?.begrunnelser.orEmpty() + SøknadOmUtenlandsoppholdBegrunnelse(
                    utfall = utfall,
                    begrunnelse = begrunnelse,
                    vurdertAv = vurdertAv,
                    vurdertTidspunkt = vurdertTidspunkt,
                    vurdertIBehandling = behandlingId,
                ),
            )
        }
    }

    /**
     * Sann når innholdet er det samme. Rekkefølgen på oppholdene og `vurdertTidspunkt` teller ikke, så en ny
     * innsending av samme vurdering gir ikke en ny grunnlagsversjon.
     */
    fun erSammeVurderingSom(annet: SøknadOmUtenlandsoppholdGrunnlag?): Boolean =
        annet != null &&
            godkjente.utenTidspunkt() == annet.godkjente.utenTidspunkt() &&
            underkjente.utenTidspunkt() == annet.underkjente.utenTidspunkt() &&
            begrunnelser.map { it.copy(vurdertTidspunkt = LocalDateTime.MIN) } ==
            annet.begrunnelser.map { it.copy(vurdertTidspunkt = LocalDateTime.MIN) }

    private fun List<Opphold>.utenTidspunkt() = map { it.copy(vurdertTidspunkt = LocalDateTime.MIN) }.toSet()
}

/** Identifiserer et vedtatt opphold ved alle feltene som beskriver det. */
data class OppholdNøkkel(val godkjent: Boolean, val land: String, val periode: Periode)

data class NyttOpphold(val land: String, val periode: Periode)

data class NyeOpphold(val godkjente: List<NyttOpphold>, val underkjente: List<NyttOpphold>) {
    fun alle(): List<NyttOpphold> = godkjente + underkjente
    fun erTom(): Boolean = godkjente.isEmpty() && underkjente.isEmpty()

    companion object {
        val INGEN = NyeOpphold(emptyList(), emptyList())
    }
}

/**
 * Det veileder sender inn i én løsning.
 *
 * @param nye opphold fra søknaden og erstatninger for slettede opphold. Utfallet bestemmer hvilke lister som kan
 *   fylles ut.
 * @param slettede vedtatte opphold som fjernes. Et opphold med samme nøkkel i grunnlaget fjernes.
 */
data class InnsendteUtenlandsoppholdVurderinger(
    val nye: NyeOpphold,
    val slettede: List<OppholdNøkkel> = emptyList(),
)
