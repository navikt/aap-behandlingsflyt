package no.nav.aap.utenlandsopphold

import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import java.time.format.DateTimeFormatter
import java.util.Locale

object SøknadOmUtenlandsoppholdValidering {
    private val gyldigeLandkoder: Set<String> = Locale.getISOCountries(Locale.IsoCountryCode.PART1_ALPHA3)
    private val datoformat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    
    fun valider(
        innsending: InnsendteUtenlandsoppholdVurderinger,
        utfall: SøknadOmUtenlandsoppholdUtfall,
        begrunnelse: String,
        vedtatt: SøknadOmUtenlandsoppholdGrunnlag?,
        kanEndreVedtatte: Boolean,
    ) {
        if (begrunnelse.isBlank()) {
            throw UgyldigForespørselException("Begrunnelse må fylles ut.")
        }
        if (utfall == SøknadOmUtenlandsoppholdUtfall.ENDRET && !kanEndreVedtatte) {
            throw UgyldigForespørselException(
                "Vedtatte opphold kan bare endres i en manuelt opprettet behandling."
            )
        }
        validerUtfall(innsending, utfall)
        validerSlettede(innsending, vedtatt)

        innsending.nye.alle().firstOrNull { it.land !in gyldigeLandkoder }?.let {
            throw UgyldigForespørselException("Ugyldig landkode '${it.land}'")
        }

        // Underkjente opphold kan overlappe alt. Bare godkjente opphold kan ikke overlappe hverandre.
        val slettede = innsending.slettede.toSet()
        val gjenværendeVedtattePerioder = vedtatt?.godkjente.orEmpty()
            .filterNot { OppholdNøkkel(godkjent = true, it.land, it.periode) in slettede }
            .map { it.periode }

        finnOverlapp(innsending.nye.godkjente.map { it.periode } + gjenværendeVedtattePerioder)?.let { (første, andre) ->
            val gjelderVedtatt = første in gjenværendeVedtattePerioder || andre in gjenværendeVedtattePerioder
            val råd = when {
                !gjelderVedtatt -> ""
                kanEndreVedtatte -> " Endre eller slett det vedtatte oppholdet."
                else -> " Vedtatte opphold må endres i en egen, manuelt opprettet behandling."
            }
            throw UgyldigForespørselException("Oppholdene ${første.vis()} og ${andre.vis()} overlapper.$råd")
        }
    }

    private fun validerUtfall(innsending: InnsendteUtenlandsoppholdVurderinger, utfall: SøknadOmUtenlandsoppholdUtfall) {
        val nye = innsending.nye
        val harSlettede = innsending.slettede.isNotEmpty()
        if (harSlettede && utfall != SøknadOmUtenlandsoppholdUtfall.ENDRET) {
            throw UgyldigForespørselException("Vedtatte opphold kan bare slettes ved endring.")
        }
        val feil = when (utfall) {
            SøknadOmUtenlandsoppholdUtfall.GODKJENT -> when {
                nye.underkjente.isNotEmpty() ->
                    "Underkjente opphold kan bare fylles ut ved underkjenning eller delvis godkjenning."
                nye.godkjente.isEmpty() -> "Godkjenning krever minst ett godkjent opphold."
                else -> null
            }

            SøknadOmUtenlandsoppholdUtfall.UNDERKJENT -> when {
                nye.godkjente.isNotEmpty() ->
                    "Godkjente opphold kan bare fylles ut ved godkjenning eller delvis godkjenning."
                nye.underkjente.isEmpty() -> "Underkjenning krever minst ett underkjent opphold."
                else -> null
            }

            SøknadOmUtenlandsoppholdUtfall.DELVIS_GODKJENT ->
                "Delvis godkjenning krever minst ett godkjent og ett underkjent opphold."
                    .takeIf { nye.godkjente.isEmpty() || nye.underkjente.isEmpty() }

            SøknadOmUtenlandsoppholdUtfall.ENDRET ->
                "Endring krever at minst ett vedtatt opphold slettes.".takeIf { !harSlettede }

            SøknadOmUtenlandsoppholdUtfall.SKAL_IKKE_VURDERES ->
                "Ved ingen endring kan det ikke registreres opphold.".takeIf { !nye.erTom() }
        }
        feil?.let { throw UgyldigForespørselException(it) }
    }

    private fun validerSlettede(innsending: InnsendteUtenlandsoppholdVurderinger, vedtatt: SøknadOmUtenlandsoppholdGrunnlag?) {
        val vedtatteNøkler = vedtatt?.godkjente.orEmpty().map { OppholdNøkkel(godkjent = true, it.land, it.periode) }.toSet() +
            vedtatt?.underkjente.orEmpty().map { OppholdNøkkel(godkjent = false, it.land, it.periode) }
        innsending.slettede.firstOrNull { it !in vedtatteNøkler }?.let {
            throw UgyldigForespørselException(
                "Finner ikke vedtatt opphold i ${it.land} fra ${it.periode.fom.format(datoformat)} " +
                    "til ${it.periode.tom.format(datoformat)}."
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
            .firstOrNull { (forrige, neste) -> forrige.overlapper(neste) }

    private fun Periode.vis() = "${fom.format(datoformat)}–${tom.format(datoformat)}"
}
