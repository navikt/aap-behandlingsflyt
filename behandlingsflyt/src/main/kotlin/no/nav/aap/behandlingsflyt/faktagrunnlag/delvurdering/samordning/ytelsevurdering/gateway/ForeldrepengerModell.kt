package no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.gateway

import no.nav.aap.komponenter.type.Periode
import java.time.LocalDate

data class ForeldrepengerRequest(
    val ident: Aktør,
    val periode: Periode,
)

data class ForeldrepengerResponse(
    val ytelser: List<Ytelse>
)

/**
 * Responsmodell for det eksterne v1-API-et i fp-abakus:
 * `POST /fpabakus/ekstern/api/ytelse/v1/hent-ytelse-vedtak`.
 *
 * [Kilde for denne](https://github.com/navikt/fp-abakus/blob/18b0ab803932e5c51071d843d412a94894aa127d/kontrakt-vedtak/src/main/java/no/nav/abakus/vedtak/ytelse/Ytelser.java#L3)
 * og [denne](https://github.com/navikt/fp-abakus/blob/18b0ab803932e5c51071d843d412a94894aa127d/kontrakt-vedtak/src/main/java/no/nav/abakus/vedtak/ytelse/v1/YtelseV1.java)
 *
 * @param ytelseStatus Mulige verdier: UNDER_BEHANDLING_LØPENDE,AVSLUTTET,UKJENT.
 * @param kildesystem Mulige verdier: FPSAK og K9SAK
 */
data class Ytelse(
    val ytelse: Ytelser,
    val saksnummer: String?,
    val kildesystem: String,
    val ytelseStatus: String,
    val vedtattTidspunkt: LocalDate,
    val anvist: List<Anvist>
)

data class Anvist(
    // V1-kontrakten i fp-abakus krever både fom og tom for hver anvisningsperiode.
    // Anvisning betyr her at en utbetaling er godkjent eller beordret for en bestemt periode.
    // Perioden gjelder anvisningen, ikke nødvendigvis hele ytelsen. Tom betyr ikke at ytelsen er avsluttet.
    // Kontrakten beskriver ikke om anvisningen bekrefter at pengene faktisk er utbetalt.
    val periode: Periode,
    val utbetalingsgrad: Utbetalingsgrad,
    val beløp: Number?
)

data class Utbetalingsgrad(
    val verdi: Number
)

data class Aktør(
    val verdi: String
)

// Kopiert herfra: https://github.com/navikt/fp-abakus/blob/18b0ab803932e5c51071d843d412a94894aa127d/kontrakt-vedtak/src/main/java/no/nav/abakus/vedtak/ytelse/Ytelser.java#L3
enum class Ytelser {
    /**
     * Folketrygdloven K9 ytelser.
     */
    PLEIEPENGER_SYKT_BARN,
    PLEIEPENGER_NÆRSTÅENDE,
    OMSORGSPENGER,
    OPPLÆRINGSPENGER,

    /**
     * Folketrygdloven K14 ytelser.
     */
    ENGANGSTØNAD,
    FORELDREPENGER,
    SVANGERSKAPSPENGER,

    // FRISINN er utelatt, da det bare var midlertidig under Covid-19 epidemien
}
