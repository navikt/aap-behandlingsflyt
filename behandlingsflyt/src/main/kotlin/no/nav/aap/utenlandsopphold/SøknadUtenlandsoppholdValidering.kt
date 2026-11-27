package no.nav.aap.utenlandsopphold

import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import java.time.format.DateTimeFormatter
import java.util.Locale

object SøknadUtenlandsoppholdValidering {
    private val gyldigeLandkoder: Set<String> = Locale.getISOCountries(Locale.IsoCountryCode.PART1_ALPHA3)
    private val datoformat = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /**
     * Nye opphold kan ikke overlappe hverandre eller vedtatte opphold, uansett om de er godkjent eller underkjent.
     * Vedtatte opphold kan ikke endres i denne versjonen.
     * Utfallet bestemmer hvilke lister som kan fylles ut. Bare delvis godkjenning har opphold i begge listene.
     */
    fun valider(
        nye: NyeOpphold,
        utfall: SøknadUtenlandsoppholdUtfall,
        begrunnelse: String,
        vedtatt: SøknadUtenlandsoppholdGrunnlag?,
    ) {
        if (begrunnelse.isBlank()) {
            throw UgyldigForespørselException("Begrunnelse må fylles ut.")
        }
        validerUtfall(nye, utfall)

        val alleNye = nye.godkjente + nye.underkjente
        alleNye.firstOrNull { it.land !in gyldigeLandkoder }?.let {
            throw UgyldigForespørselException("Ugyldig landkode '${it.land}'. Land må oppgis med ISO 3166-1 alfa-3.")
        }

        val vedtattePerioder = vedtatt?.alleOpphold().orEmpty().map { it.periode }
        finnOverlapp(alleNye.map { it.periode } + vedtattePerioder)?.let { (første, andre) ->
            val gjelderVedtatt = første in vedtattePerioder || andre in vedtattePerioder
            throw UgyldigForespørselException(
                "Oppholdene ${første.vis()} og ${andre.vis()} overlapper." +
                    if (gjelderVedtatt) " Vedtatte opphold kan ikke endres." else ""
            )
        }
    }

    private fun validerUtfall(nye: NyeOpphold, utfall: SøknadUtenlandsoppholdUtfall) {
        val feil = when (utfall) {
            SøknadUtenlandsoppholdUtfall.GODKJENT ->
                "Underkjente opphold kan bare fylles ut ved underkjenning eller delvis godkjenning."
                    .takeIf { nye.underkjente.isNotEmpty() }

            SøknadUtenlandsoppholdUtfall.UNDERKJENT ->
                "Godkjente opphold kan bare fylles ut ved godkjenning eller delvis godkjenning."
                    .takeIf { nye.godkjente.isNotEmpty() }

            SøknadUtenlandsoppholdUtfall.DELVIS_GODKJENT ->
                "Delvis godkjenning krever minst ett godkjent og ett underkjent opphold."
                    .takeIf { nye.godkjente.isEmpty() || nye.underkjente.isEmpty() }
        }
        feil?.let { throw UgyldigForespørselException(it) }
    }

    /**
     * Returnerer to perioder som overlapper, eller null. Perioder som ligger kant i kant, overlapper ikke.
     * Sortert på fom holder det å sjekke naboer: er A og B disjunkte, starter alle senere perioder etter A.tom.
     */
    fun finnOverlapp(perioder: List<Periode>): Pair<Periode, Periode>? =
        perioder.sortedBy { it.fom }
            .zipWithNext()
            .firstOrNull { (forrige, neste) -> !neste.fom.isAfter(forrige.tom) }

    private fun Periode.vis() = "${fom.format(datoformat)}–${tom.format(datoformat)}"
}
