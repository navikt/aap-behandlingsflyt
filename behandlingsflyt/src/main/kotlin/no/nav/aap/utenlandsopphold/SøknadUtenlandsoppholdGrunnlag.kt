package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.LocalDate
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
enum class SøknadUtenlandsoppholdUtfall {
    GODKJENT,
    UNDERKJENT,

    /** Det eneste utfallet der søknaden har både godkjente og underkjente opphold. */
    DELVIS_GODKJENT,

    /**
     * Behandlingen retter vedtatte opphold. Krever minst én sletting. Nye opphold kan stå i begge listene.
     * Backend kan ikke skille en endring fra et nytt opphold, så saksbehandler er ansvarlig for at utfallet er riktig.
     */
    ENDRET,

    /**
     * Behandlingen endrer ingenting og sender ikke brev. Lagres ikke i grunnlaget. Begrunnelsen står bare på
     * avklaringsbehovet.
     */
    INGEN_ENDRING,
}

data class SøknadUtenlandsoppholdBegrunnelse(
    val utfall: SøknadUtenlandsoppholdUtfall,
    val begrunnelse: String,
    val vurdertAv: Bruker,
    val vurdertTidspunkt: LocalDateTime,
    val vurdertIBehandling: BehandlingId,
)

/**
 * Alle vurderte opphold på saken. Vedtatte opphold og begrunnelser følger med fra forrige behandling;
 * nye legges til med `vurdertIBehandling` lik denne behandlingen. Slettede vedtatte opphold er fjernet.
 */
data class SøknadUtenlandsoppholdGrunnlag(
    val godkjente: List<Opphold>,
    val underkjente: List<Opphold>,
    val begrunnelser: List<SøknadUtenlandsoppholdBegrunnelse>,
) {
    fun erVurdertI(behandlingId: BehandlingId): Boolean =
        begrunnelser.any { it.vurdertIBehandling == behandlingId }

    fun alleOpphold(): List<Opphold> = godkjente + underkjente

    companion object {
        /**
         * Bygger grunnlaget for denne behandlingen fra forrige behandlings grunnlag og innsendingen:
         * vedtatte opphold minus slettede, pluss nye. Vedtatte opphold som ikke slettes, beholder
         * `vurdertAv`. Alt som er vurdert tidligere i denne behandlingen, erstattes.
         */
        fun medNyVurdering(
            vedtatt: SøknadUtenlandsoppholdGrunnlag?,
            innsending: Innsending,
            utfall: SøknadUtenlandsoppholdUtfall,
            begrunnelse: String,
            vurdertAv: Bruker,
            vurdertTidspunkt: LocalDateTime,
            behandlingId: BehandlingId,
        ): SøknadUtenlandsoppholdGrunnlag {
            require(utfall != SøknadUtenlandsoppholdUtfall.INGEN_ENDRING) {
                "Ingen endring skal ikke lagres i grunnlaget"
            }
            val slettede = innsending.slettede.toSet()
            fun List<Opphold>.utenSlettede() = filterNot { it.periode.fom in slettede }
            fun List<NyttOpphold>.tilOpphold() = map {
                Opphold(it.land, it.periode, vurdertAv, vurdertTidspunkt, behandlingId)
            }

            return SøknadUtenlandsoppholdGrunnlag(
                godkjente = (vedtatt?.godkjente.orEmpty().utenSlettede() + innsending.nye.godkjente.tilOpphold())
                    .sortedBy { it.periode.fom },
                underkjente = (vedtatt?.underkjente.orEmpty().utenSlettede() + innsending.nye.underkjente.tilOpphold())
                    .sortedBy { it.periode.fom },
                begrunnelser = vedtatt?.begrunnelser.orEmpty() + SøknadUtenlandsoppholdBegrunnelse(
                    utfall = utfall,
                    begrunnelse = begrunnelse,
                    vurdertAv = vurdertAv,
                    vurdertTidspunkt = vurdertTidspunkt,
                    vurdertIBehandling = behandlingId,
                ),
            )
        }
    }
}

data class NyttOpphold(val land: String, val periode: Periode)

data class NyeOpphold(val godkjente: List<NyttOpphold>, val underkjente: List<NyttOpphold>) {
    fun alle(): List<NyttOpphold> = godkjente + underkjente
    fun erTom(): Boolean = godkjente.isEmpty() && underkjente.isEmpty()

    companion object {
        val INGEN = NyeOpphold(emptyList(), emptyList())
    }
}

/**
 * Det veileder sender inn i én behandling.
 *
 * @param nye opphold fra søknaden og erstatninger for slettede opphold. Utfallet bestemmer hvilke lister som kan
 *   fylles ut.
 * @param slettede `fom` på vedtatte opphold som fjernes. Vedtatte opphold overlapper ikke, så `fom` er unik.
 */
data class Innsending(
    val nye: NyeOpphold,
    val slettede: List<LocalDate> = emptyList(),
)
