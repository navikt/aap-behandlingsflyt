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
     * Behandlingen endrer ingenting og sender ikke brev. Lagres ikke i grunnlaget. Begrunnelsen står bare på
     * avklaringsbehovet.
     */
    INGEN_ENDRING,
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
