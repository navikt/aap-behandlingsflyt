package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav

import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument

/** En søknad som skal bli nytt [RelevantSøknadKrav], med eventuell overstyring av `muligRettFra` den arver. */
data class NyttKravFraSøknad(
    val søknad: MottattDokument,
    val overstyrMuligRettFra: OverstyrMuligRettFra?,
)

data class KravKlassifisering(
    val nyeKrav: List<NyttKravFraSøknad>,
    val tilleggsopplysninger: List<MottattDokument>,
    /** Vedtatte krav som overtas av en eldre søknad og skal nedgraderes til tilleggsopplysning. */
    val nedgraderteKrav: List<RelevantSøknadKrav>,
)

/**
 * Avgjør hvilke mottatte søknader som blir krav og hvilke som blir tilleggsopplysninger. Ren funksjon uten IO.
 *
 * `søknaderMottattIDenneBehandlingen` er søknadene som er mottatt i denne behandlingen, ikke alle på saken. Søknader
 * som ble klassifisert i tidligere behandlinger ligger i [vedtatteKrav]. Steget kjøres flere ganger, så søknadene kan
 * allerede være klassifisert tidligere i samme behandling (se [kravFraDenneBehandlingen]).
 *
 * ## Algoritme
 *
 * Et segment er tiden mellom to vedtatte krav, sett på søknadsdato. De vedtatte kravene, sortert på søknadsdato,
 * deler altså tiden i segmenter. Med vedtatte krav A og B er det tre:
 *
 * ```
 *   segment 0  |  A  |  segment 1  |  B  |  segment 2
 * ```
 *
 * Hver søknad havner i segmentet den er mottatt i, målt på mottaksdato. Reglene gjelder per segment, og bare for eldste søknad i
 * segmentet. Alle andre søknader blir tilleggsopplysning.
 *
 * Eldste søknad i segmentet kan bli nytt krav når kravet rett før segmentet ikke finnes (første segment) eller
 * er avslått på § 11-27 ([avslåtteKrav]). Ellers er det allerede et gjeldende krav, og søknaden er en opplysning
 * til det.
 *
 * Finnes det et krav rett etter segmentet, og eldste søknad er mottatt før det kravets søknadsdato, overtar søknaden
 * det kravet. Kravet nedgraderes da til tilleggsopplysning (1 | 3 | 2: søknad 3 overtar kravet for søknad 2).
 * Finnes det ikke noe krav etter segmentet, blir søknaden nytt krav uten å overta noe.
 *
 * Er [avslåtteKrav] tom, er resultatet det samme som før flere krav ble støttet.
 *
 * Guard: en søknad som ville nedgradert et krav som er avslått på § 11-27 (for eksempel en tilbakedatert søknad) gir
 * feil, uavhengig av segment. Juridisk er det ikke samme krav, og dagens regler gir ikke noe fornuftig resultat:
 * avslaget ville falt bort, og det avslåtte kravet ville blitt en tilleggsopplysning. Det må håndteres manuelt til
 * vi har støtte for manuell vurdering.
 */
object KravKlassifiserer {
    /**
     * Kravene i rekkefølgen de ble stilt: eldste søknadsdato først. Har to krav samme søknadsdato, kommer det med
     * tidligst `muligRettFra` først, slik at rekkefølgen alltid er entydig.
     */
    private val eldsteSøknadsdatoFørst: Comparator<RelevantSøknadKrav> =
        compareBy<RelevantSøknadKrav> { it.søknadsdato.dato }
            .thenBy { it.muligRettFra }

    /**
     * Tiden mellom to vedtatte krav, med søknadene som er mottatt i den. Mangler kravet før, er det første segment.
     * Mangler kravet etter, er det siste.
     */
    private data class SegmentMellomVedtatteKrav(
        val kravFør: RelevantSøknadKrav?,
        val kravEtter: RelevantSøknadKrav?,
        /** Sortert på mottakstidspunkt, eldste først. Aldri tom. */
        val søknader: List<MottattDokument>,
    )

    /** Søknaden som blir nytt krav (om noen) og vedtatt krav den overtar (om noen). */
    private data class KravISegment(val nyttKrav: MottattDokument?, val overtattKrav: RelevantSøknadKrav?)

    fun klassifiser(
        søknaderMottattIDenneBehandlingen: Collection<MottattDokument>,
        vedtatteKrav: Set<RelevantSøknadKrav>,
        kravFraDenneBehandlingen: Set<RelevantSøknadKrav>,
        avslåtteKrav: Set<Kravreferanse>,
    ): KravKlassifisering {
        check(kravFraDenneBehandlingen.size <= 1) {
            "Forventet høyst ett nytt krav i behandlingen, fant ${kravFraDenneBehandlingen.size}."
        }

        // Saksbehandlers overstyring gjelder det ene nye kravet i behandlingen, og går til det første nye kravet
        // vi oppretter.
        var overstyringFraDenneBehandlingen = kravFraDenneBehandlingen.singleOrNull()?.overstyrMuligRettFra

        val nyeKrav = mutableListOf<NyttKravFraSøknad>()
        val tilleggsopplysninger = mutableListOf<MottattDokument>()
        val nedgraderteKrav = mutableListOf<RelevantSøknadKrav>()

        finnSegmenter(søknaderMottattIDenneBehandlingen, vedtatteKrav).forEach { segment ->
            val (nyttKrav, overtattKrav) = finnKravISegment(segment, avslåtteKrav)

            if (nyttKrav != null && overtattKrav != null && overtattKrav.referanse in avslåtteKrav) {
                throw IllegalStateException(
                    "[Utviklerfeil] Søknad mottatt ${nyttKrav.mottattTidspunkt.toLocalDate()} ville nedgradert krav " +
                            "${overtattKrav.referanse.verdi} (søknadsdato ${overtattKrav.søknadsdato.dato}), som er " +
                            "avslått på § 11-27. Det støttes ikke ennå og må håndteres manuelt."
                )
            }

            if (nyttKrav != null) {
                val overstyring = overstyringFraDenneBehandlingen ?: overtattKrav?.overstyrMuligRettFra
                overstyringFraDenneBehandlingen = null
                nyeKrav += NyttKravFraSøknad(nyttKrav, overstyring)
            }
            overtattKrav?.let { nedgraderteKrav += it }
            tilleggsopplysninger += segment.søknader.filter { it != nyttKrav }
        }

        return KravKlassifisering(nyeKrav, tilleggsopplysninger, nedgraderteKrav)
    }

    /** Deler søknadene inn i segmentene mellom vedtatte krav, i tidsrekkefølge. Segmenter uten søknader utelates. */
    private fun finnSegmenter(
        søknader: Collection<MottattDokument>,
        vedtatteKrav: Set<RelevantSøknadKrav>,
    ): List<SegmentMellomVedtatteKrav> {
        val krav = vedtatteKrav.sortedWith(eldsteSøknadsdatoFørst)

        // Segment `n` ligger etter de `n` første kravene: søknaden er mottatt etter `n` krav.
        fun antallKravFørSøknaden(søknad: MottattDokument) = krav.count { it.søknadsdato.dato.isBefore(søknad.dato()) }

        return søknader
            .sortedBy { it.mottattTidspunkt }
            .groupBy(::antallKravFørSøknaden)
            .toSortedMap()
            .map { (antallKravFør, søknaderISegmentet) ->
                SegmentMellomVedtatteKrav(
                    kravFør = krav.getOrNull(antallKravFør - 1),
                    kravEtter = krav.getOrNull(antallKravFør),
                    søknader = søknaderISegmentet,
                )
            }
    }

    private fun finnKravISegment(segment: SegmentMellomVedtatteKrav, avslåtteKrav: Set<Kravreferanse>): KravISegment {
        val eldsteSøknad = segment.søknader.first()
        val kravFør = segment.kravFør
        val kravEtter = segment.kravEtter

        // Er det et gjeldende krav rett før segmentet, er søknadene bare opplysninger til det.
        val kanGiNyttKrav = kravFør == null || kravFør.referanse in avslåtteKrav
        if (!kanGiNyttKrav) return KravISegment(nyttKrav = null, overtattKrav = null)

        // Ingen krav etter segmentet: søknaden blir nytt krav uten å overta noe.
        if (kravEtter == null) return KravISegment(nyttKrav = eldsteSøknad, overtattKrav = null)

        // Er søknaden mottatt før søknadsdatoen til kravet etter, overtar den det kravet.
        val overtarKravEtter = eldsteSøknad.dato().isBefore(kravEtter.søknadsdato.dato)
        return if (overtarKravEtter) {
            KravISegment(nyttKrav = eldsteSøknad, overtattKrav = kravEtter)
        } else {
            KravISegment(nyttKrav = null, overtattKrav = null)
        }
    }

    private fun MottattDokument.dato() = mottattTidspunkt.toLocalDate()
}
