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
 * De vedtatte kravene, sortert på søknadsdato, deler tiden i segmenter. En søknad hører til segment `i` når
 * nøyaktig `i` vedtatte krav har søknadsdato før søknadens mottaksdato. Eldste søknad i et segment kan bli krav:
 *
 * - Segment 0, uten vedtatte krav: eldste søknad blir krav.
 * - Segment 0, med vedtatte krav: eldste søknad som er mottatt før første krav overtar det kravet, som nedgraderes.
 * - Segment `i > 0`: bare hvis krav `i` er avslått på § 11-27 ([avslåtteKrav]). Da blir eldste søknad i segmentet
 *   nytt krav etter avslaget. Finnes det et krav `i + 1`, og søknaden er mottatt før det, overtar den det kravet
 *   (1 | 3 | 2: søknad 3 overtar kravet for søknad 2).
 * - Alle andre søknader blir tilleggsopplysning.
 *
 * Er [avslåtteKrav] tom, er resultatet det samme som før flere krav ble støttet.
 *
 * Guard: en søknad som ville nedgradert et krav som er avslått på § 11-27 (for eksempel en tilbakedatert søknad) gir
 * feil, uavhengig av segment. Juridisk er det ikke samme krav, og dagens regler gir ikke noe fornuftig resultat:
 * avslaget ville falt bort, og det avslåtte kravet ville blitt en tilleggsopplysning. Det må håndteres manuelt til
 * vi har støtte for manuell vurdering.
 */
object KravKlassifiserer {
    fun klassifiser(
        søknader: Collection<MottattDokument>,
        vedtatteKrav: Set<RelevantSøknadKrav>,
        kravFraDenneBehandlingen: Set<RelevantSøknadKrav>,
        avslåtteKrav: Set<Kravreferanse>,
    ): KravKlassifisering {
        val krav = vedtatteKrav.sortedWith(compareBy({ it.søknadsdato.dato }, { it.muligRettFra }))
        val søknaderPerSegment = søknader
            .sortedBy { it.mottattTidspunkt }
            .groupBy { søknad -> krav.count { it.søknadsdato.dato.isBefore(søknad.dato()) } }

        // Saksbehandlers overstyring i denne behandlingen gjelder det første nye kravet.
        val overstyringFraDenneBehandlingen = kravFraDenneBehandlingen.firstOrNull()?.overstyrMuligRettFra

        val nyeKrav = mutableListOf<NyttKravFraSøknad>()
        val tilleggsopplysninger = mutableListOf<MottattDokument>()
        val nedgraderteKrav = mutableListOf<RelevantSøknadKrav>()

        søknaderPerSegment.toSortedMap().forEach { (segment, søknaderISegmentet) ->
            val (nyttKrav, overtattKrav) = finnKravISegment(segment, søknaderISegmentet, krav, avslåtteKrav)

            if (nyttKrav != null && overtattKrav != null && overtattKrav.referanse in avslåtteKrav) {
                throw IllegalStateException(
                    "[Utviklerfeil] Søknad mottatt ${nyttKrav.mottattTidspunkt.toLocalDate()} ville nedgradert krav " +
                            "${overtattKrav.referanse.verdi} (søknadsdato ${overtattKrav.søknadsdato.dato}), som er " +
                            "avslått på § 11-27. Det støttes ikke ennå og må håndteres manuelt."
                )
            }

            if (nyttKrav != null) {
                val overstyring = overstyringFraDenneBehandlingen.takeIf { nyeKrav.isEmpty() }
                    ?: overtattKrav?.overstyrMuligRettFra
                nyeKrav += NyttKravFraSøknad(nyttKrav, overstyring)
            }
            overtattKrav?.let { nedgraderteKrav += it }
            tilleggsopplysninger += søknaderISegmentet.filter { it != nyttKrav }
        }

        return KravKlassifisering(nyeKrav, tilleggsopplysninger, nedgraderteKrav)
    }

    /** Returnerer søknaden som blir nytt krav (om noen) og vedtatt krav den overtar (om noen). */
    private fun finnKravISegment(
        segment: Int,
        søknader: List<MottattDokument>,
        krav: List<RelevantSøknadKrav>,
        avslåtteKrav: Set<Kravreferanse>,
    ): Pair<MottattDokument?, RelevantSøknadKrav?> {
        if (krav.isEmpty()) return søknader.first() to null

        val kravEtterSegmentet = krav.getOrNull(segment)
        val kanOvertaKravEtterSegmentet = segment == 0 || krav[segment - 1].referanse in avslåtteKrav
        if (!kanOvertaKravEtterSegmentet) return null to null

        if (kravEtterSegmentet == null) return søknader.first() to null

        val søknadSomOvertar = søknader.firstOrNull { it.dato().isBefore(kravEtterSegmentet.søknadsdato.dato) }
        return søknadSomOvertar to søknadSomOvertar?.let { kravEtterSegmentet }
    }

    private fun MottattDokument.dato() = mottattTidspunkt.toLocalDate()
}
