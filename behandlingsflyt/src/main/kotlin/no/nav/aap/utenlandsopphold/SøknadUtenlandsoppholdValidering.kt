package no.nav.aap.utenlandsopphold

import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import java.time.format.DateTimeFormatter
import java.util.Locale

object SøknadUtenlandsoppholdValidering {
    private val gyldigeLandkoder: Set<String> = Locale.getISOCountries(Locale.IsoCountryCode.PART1_ALPHA3)
    private val datoformat = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /**
     * Etter innsendingen kan ingen opphold overlappe, uansett om de er godkjent eller underkjent.
     * Slettede vedtatte opphold regnes ikke med, så et vedtatt opphold kan endres ved å slette det og sende inn
     * en ny versjon blant de nye.
     * Utfallet bestemmer hvilke lister av nye opphold som kan fylles ut. Vedtatte opphold kan bare slettes ved
     * endring, og endring er bare lov i manuelt opprettede behandlinger. Backend kan ikke skille en endring fra et
     * nytt opphold, og stoler på saksbehandlers utfall.
     */
    fun valider(
        innsending: Innsending,
        utfall: SøknadUtenlandsoppholdUtfall,
        begrunnelse: String,
        vedtatt: SøknadUtenlandsoppholdGrunnlag?,
        kanEndreVedtatte: Boolean,
    ) {
        if (begrunnelse.isBlank()) {
            throw UgyldigForespørselException("Begrunnelse må fylles ut.")
        }
        if (utfall == SøknadUtenlandsoppholdUtfall.ENDRET && !kanEndreVedtatte) {
            throw UgyldigForespørselException(
                "Vedtatte opphold kan bare endres i en manuelt opprettet behandling."
            )
        }
        validerUtfall(innsending, utfall)
        validerSlettede(innsending, vedtatt)

        val innsendte = innsending.nye.alle()
        innsendte.firstOrNull { it.land !in gyldigeLandkoder }?.let {
            throw UgyldigForespørselException("Ugyldig landkode '${it.land}'. Land må oppgis med ISO 3166-1 alfa-3.")
        }

        val slettede = innsending.slettede.toSet()
        val gjenværendeVedtattePerioder = vedtatt?.alleOpphold().orEmpty()
            .map { it.periode }
            .filterNot { it.fom in slettede }
        finnOverlapp(innsendte.map { it.periode } + gjenværendeVedtattePerioder)?.let { (første, andre) ->
            val gjelderVedtatt = første in gjenværendeVedtattePerioder || andre in gjenværendeVedtattePerioder
            val råd = when {
                !gjelderVedtatt -> ""
                kanEndreVedtatte -> " Endre eller slett det vedtatte oppholdet."
                else -> " Vedtatte opphold må endres i en egen, manuelt opprettet behandling."
            }
            throw UgyldigForespørselException("Oppholdene ${første.vis()} og ${andre.vis()} overlapper.$råd")
        }
    }

    private fun validerUtfall(innsending: Innsending, utfall: SøknadUtenlandsoppholdUtfall) {
        val nye = innsending.nye
        val harSlettede = innsending.slettede.isNotEmpty()
        if (harSlettede && utfall != SøknadUtenlandsoppholdUtfall.ENDRET) {
            throw UgyldigForespørselException("Vedtatte opphold kan bare slettes ved endring.")
        }
        val feil = when (utfall) {
            SøknadUtenlandsoppholdUtfall.GODKJENT -> when {
                nye.underkjente.isNotEmpty() ->
                    "Underkjente opphold kan bare fylles ut ved underkjenning eller delvis godkjenning."
                nye.godkjente.isEmpty() -> "Godkjenning krever minst ett godkjent opphold."
                else -> null
            }

            SøknadUtenlandsoppholdUtfall.UNDERKJENT -> when {
                nye.godkjente.isNotEmpty() ->
                    "Godkjente opphold kan bare fylles ut ved godkjenning eller delvis godkjenning."
                nye.underkjente.isEmpty() -> "Underkjenning krever minst ett underkjent opphold."
                else -> null
            }

            SøknadUtenlandsoppholdUtfall.DELVIS_GODKJENT ->
                "Delvis godkjenning krever minst ett godkjent og ett underkjent opphold."
                    .takeIf { nye.godkjente.isEmpty() || nye.underkjente.isEmpty() }

            SøknadUtenlandsoppholdUtfall.ENDRET ->
                "Endring krever at minst ett vedtatt opphold slettes.".takeIf { !harSlettede }

            SøknadUtenlandsoppholdUtfall.INGEN_ENDRING ->
                "Ved ingen endring kan det ikke registreres opphold.".takeIf { !nye.erTom() }
        }
        feil?.let { throw UgyldigForespørselException(it) }
    }

    private fun validerSlettede(innsending: Innsending, vedtatt: SøknadUtenlandsoppholdGrunnlag?) {
        innsending.slettede.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.let {
            throw UgyldigForespørselException(
                "Opphold med fra og med-dato ${it.key.format(datoformat)} er slettet flere ganger."
            )
        }
        val vedtatteFom = vedtatt?.alleOpphold().orEmpty().map { it.periode.fom }.toSet()
        innsending.slettede.firstOrNull { it !in vedtatteFom }?.let {
            throw UgyldigForespørselException(
                "Finner ikke vedtatt opphold med fra og med-dato ${it.format(datoformat)}."
            )
        }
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
