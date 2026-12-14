package no.nav.aap.krav

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.verdityper.dokument.JournalpostId
import java.time.Instant
import java.time.LocalDate

/**
 * Delautomatisk vurdering av krav. Søknader der svaret er åpenbart, vurderes automatisk. Søknader som ikke kan
 * vurderes automatisk, står uten vurdering, og saksbehandler vurderer dem i `VURDER_KRAV`.
 *
 * Steget har to moduser:
 *
 * - **Ingen manuell vurdering i behandlingen:** alle automatiske vurderinger regnes på nytt fra de vedtatte
 *   vurderingene ved hver kjøring. En søknad med tidligere dato kan da bli krav i stedet for et krav som
 *   systemet har vurdert tidligere.
 * - **Minst én manuell vurdering i behandlingen:** de automatiske vurderingene endres ikke, slik saksbehandler så
 *   dem. Bare nye søknader uten vurdering vurderes, og bare hvis alle er mottatt etter søknadene som allerede er
 *   vurdert i behandlingen. Ellers kan de nye søknadene ikke vurderes automatisk.
 *
 * Vurderinger fra saksbehandler blir aldri endret.
 *
 * En søknad kan bare vurderes automatisk når resultatet ikke avhenger av hvordan en søknad som ikke kan vurderes
 * automatisk, blir vurdert. Eksempel: søknad A er mottatt før et avslått krav og kan ikke vurderes automatisk. Da
 * vet vi ikke om søknad B, som kom senere, er krav eller tilleggsopplysning, og begge må vurderes manuelt.
 *
 * Regler («etter» betyr strengt etter). En søknad uten vurdering har dato = mottatt dato, et krav har dato =
 * søknadsdato. K er det ene kravet som ikke har avslag etter § 11-27 (ikke-avslått krav).
 *
 * | Situasjon                                       | Søknad                                    | Resultat                                  |
 * |-------------------------------------------------|-------------------------------------------|-------------------------------------------|
 * | Flere ikke-avslåtte krav                        | Alle                                      | Må vurderes manuelt                       |
 * | Ingen relevante krav                            | Tidligste søknad                          | Nytt krav                                 |
 * |                                                 | De andre søknadene                        | Tilleggsopplysning                        |
 * | Ett ikke-avslått krav K, ingen krav med avslag  | Før K (tidligste)                         | Blir krav, K blir tilleggsopplysning      |
 * |                                                 | Ellers                                    | Tilleggsopplysning                        |
 * | Krav med avslag og ett ikke-avslått krav K      | Etter K                                   | Tilleggsopplysning                        |
 * |                                                 | På eller før K                            | Må vurderes manuelt                       |
 * | Bare krav med avslag                            | Alle etter siste avslåtte krav: tidligste | Nytt krav, de andre tilleggsopplysning    |
 * |                                                 | Minst én på eller før siste avslåtte krav | Alle må vurderes manuelt                  |
 *
 * Unntak for raden «Ett ikke-avslått krav K, ingen krav med avslag»: har saksbehandler vurdert K på nytt i
 * behandlingen (for eksempel sjuende ledd på et vedtatt krav), blir K aldri erstattet automatisk. Se
 * [vurderNårKunEttIkkeAvslåttKrav].
 */
class DelautomatiskKravvurdering(
    private val behandlingId: BehandlingId,
    private val vedtatteVurderinger: Set<KravVurdering>,
    private val vurderingerIBehandling: Set<KravVurdering>,
    private val avslag11_27Grunnlag: Avslag11_27Grunnlag?,
    private val tidspunkt: Instant,
) {
    /**
     * En søknad i behandlingen. Vi bruker mottatt dato, ikke `søknadsdato`: søknadsdato finnes først på et krav, og
     * saksbehandler kan ha endret den etter § 22-13 femte ledd. Reglene under sammenligner mottatt dato for søknader
     * som ikke er vurdert, med søknadsdatoen til kravene som finnes.
     */
    data class Søknad(val journalpostId: JournalpostId, val mottattDato: LocalDate)

    data class SøknadTilManuellVurdering(val journalpostId: JournalpostId, val årsak: String)

    data class Resultat(
        /** Alle automatiske vurderinger behandlingen skal ha etter denne kjøringen. */
        val automatiskeVurderinger: Set<KravVurdering>,
        /**
         * Søknader som står uten vurdering etter denne kjøringen. Saksbehandler vurderer dem i `VURDER_KRAV`, og
         * `årsak` sier hvorfor de ikke kunne vurderes automatisk.
         */
        val søknaderTilManuellVurdering: List<SøknadTilManuellVurdering>,
    )

    // Vurderingene som ligger i denne behandlingen, delt etter hvem som har gjort dem.
    private val saksbehandlersVurderingerIBehandling =
        vurderingerIBehandling.filterNot { it.erAutomatiskVurdert() }.toSet()
    private val automatiskeVurderingerFraForrigeKjøring =
        vurderingerIBehandling.filter { it.erAutomatiskVurdert() }.toSet()

    /**
     * Vurderer søknadene i behandlingen. [søknaderIBehandling] er alle søknader behandlingen har mottatt, også de
     * som allerede er vurdert. Modusen avhenger av om saksbehandler har vurdert noe i behandlingen, se klassens KDoc.
     */
    fun vurder(søknaderIBehandling: List<Søknad>): Resultat =
        if (saksbehandlersVurderingerIBehandling.isEmpty()) {
            regnUtAutomatiskeVurderingerPåNytt(søknaderIBehandling)
        } else {
            vurderBareNyeSøknader(søknaderIBehandling)
        }

    /** Modus uten manuell vurdering: regn alle automatiske vurderinger på nytt fra de vedtatte vurderingene. */
    private fun regnUtAutomatiskeVurderingerPåNytt(søknaderIBehandling: List<Søknad>): Resultat {
        val vedtatte = KravGrunnlag(vedtatteVurderinger)
        val søknader = søknaderIBehandling.filterNot { vedtatte.harVurderingFor(it) }
        return vurderSøknaderMotEksisterendeKrav(søknader, KravOgAvslag11_27(vedtatte, avslag11_27Grunnlag))
    }

    /**
     * Modus med manuell vurdering: de automatiske vurderingene endres ikke. Nye søknader vurderes mot alt som er
     * vurdert, men bare hvis de er mottatt etter alle søknadene som allerede er vurdert i behandlingen.
     */
    private fun vurderBareNyeSøknader(søknaderIBehandling: List<Søknad>): Resultat {
        val alleVurderinger = KravGrunnlag(vedtatteVurderinger + vurderingerIBehandling)
        val (alleredeVurderteSøknader, søknaderUtenVurdering) =
            søknaderIBehandling.partition { alleVurderinger.harVurderingFor(it) }
        if (søknaderUtenVurdering.isEmpty()) return Resultat(
            automatiskeVurderinger = automatiskeVurderingerFraForrigeKjøring,
            søknaderTilManuellVurdering = emptyList()
        )

        val senesteMottattDatoBlantVurderte = alleredeVurderteSøknader.maxOfOrNull { it.mottattDato }
        val harSøknadPåEllerFørVurdert = senesteMottattDatoBlantVurderte != null &&
                søknaderUtenVurdering.any { !it.mottattDato.isAfter(senesteMottattDatoBlantVurderte) }

        val resultat = if (harSøknadPåEllerFørVurdert) {
            alleTilManuellVurdering(
                søknaderUtenVurdering,
                "søknad mottatt på eller før søknad som allerede er vurdert i behandlingen"
            )
        } else {
            vurderSøknaderMotEksisterendeKrav(
                søknaderUtenVurdering,
                KravOgAvslag11_27(alleVurderinger, avslag11_27Grunnlag)
            )
        }
        return resultat.copy(
            automatiskeVurderinger = automatiskeVurderingerFraForrigeKjøring + resultat.automatiskeVurderinger
        )
    }

    private fun KravGrunnlag.harVurderingFor(søknad: Søknad): Boolean =
        vurderinger.any { it.forJournalpostId(søknad.journalpostId) }

    private fun vurderSøknaderMotEksisterendeKrav(
        søknaderUtenVurdering: List<Søknad>,
        kravOgAvslag: KravOgAvslag11_27
    ): Resultat {
        val søknader = søknaderUtenVurdering.sortedBy { it.mottattDato }
        if (søknader.isEmpty()) return Resultat(
            automatiskeVurderinger = emptySet(), søknaderTilManuellVurdering = emptyList()
        )

        val eksisterendeKrav = kravOgAvslag.relevanteSøknadskravSortert()
        val ikkeAvslåtteKrav = kravOgAvslag.ikkeAvslåtteKrav()
        val avslåtteKrav = eksisterendeKrav.filter { kravOgAvslag.harAvslag11_27(it) }

        // Hver gren er en rad i tabellen i klassens KDoc. Siste gren er «Bare krav med avslag».
        return when {
            ikkeAvslåtteKrav.size > 1 ->
                alleTilManuellVurdering(søknader, "saken har flere ikke-avslåtte krav etter § 11-27")

            eksisterendeKrav.isEmpty() ->
                nyttKravOgTilleggsopplysninger(søknader)

            ikkeAvslåtteKrav.size == 1 && avslåtteKrav.isEmpty() ->
                vurderNårKunEttIkkeAvslåttKrav(søknader, ikkeAvslåtteKrav.single())

            ikkeAvslåtteKrav.size == 1 && avslåtteKrav.isNotEmpty() ->
                vurderNårAvslåtteKravOgEttIkkeAvslåttKrav(søknader, ikkeAvslåtteKrav.single())

            else ->
                vurderNårBareAvslåtteKrav(søknader, avslåtteKrav.last())
        }
    }

    /**
     * Saken har ett krav (K) og ingen avslag etter § 11-27. Den tidligste søknaden som er mottatt før K blir nytt
     * krav, og K blir tilleggsopplysning. Alle andre søknader blir tilleggsopplysninger.
     *
     * Unntak: har saksbehandler vurdert K i denne behandlingen, blir K stående, og søknader før K må vurderes
     * manuelt.
     */
    private fun vurderNårKunEttIkkeAvslåttKrav(søknader: List<Søknad>, ikkeAvslåttKrav: RelevantSøknadKrav): Resultat {
        val søknaderFørKrav = søknader.filter { it.mottattDato.isBefore(ikkeAvslåttKrav.søknadsdato.dato) }
        val søknaderEtterKrav = søknader - søknaderFørKrav.toSet()
        val tilleggsopplysningerEtterKrav = søknaderEtterKrav.map(::tilleggsopplysning)

        if (søknaderFørKrav.isEmpty()) {
            return Resultat(
                automatiskeVurderinger = tilleggsopplysningerEtterKrav.toSet(),
                søknaderTilManuellVurdering = emptyList()
            )
        }
        if (ikkeAvslåttKrav.vurdertIBehandling == behandlingId && !ikkeAvslåttKrav.erAutomatiskVurdert()) {
            return Resultat(
                automatiskeVurderinger = tilleggsopplysningerEtterKrav.toSet(),
                søknaderTilManuellVurdering = søknaderFørKrav.map {
                    SøknadTilManuellVurdering(it.journalpostId, "søknad før krav saksbehandler har vurdert")
                }
            )
        }

        // Den tidligste søknaden blir nytt krav, K blir tilleggsopplysning, og de andre søknadene før K likeså.
        val tidligsteSøknad = søknaderFørKrav.first()
        val nyttKravFraTidligsteSøknad =
            nyttKrav(tidligsteSøknad, overstyringSomKanFølgeMed(ikkeAvslåttKrav, tidligsteSøknad))
        val erstattetKravSomTilleggsopplysning = gjenbruk(
            Tilleggsopplysning(
                referanse = ikkeAvslåttKrav.referanse,
                journalpostId = ikkeAvslåttKrav.journalpostId,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = BEGRUNNELSE,
                vurdertIBehandling = behandlingId,
                opprettet = tidspunkt,
            )
        )
        val tilleggsopplysningerFørKrav = søknaderFørKrav.drop(1).map(::tilleggsopplysning)
        val automatiskeVurderinger =
            setOf(nyttKravFraTidligsteSøknad, erstattetKravSomTilleggsopplysning) +
                    tilleggsopplysningerFørKrav +
                    tilleggsopplysningerEtterKrav

        return Resultat(
            automatiskeVurderinger = automatiskeVurderinger,
            søknaderTilManuellVurdering = emptyList()
        )
    }

    /**
     * Krav med avslag og ett ikke-avslått krav K: søknader etter K er tilleggsopplysninger, de andre må vurderes
     * manuelt.
     */
    private fun vurderNårAvslåtteKravOgEttIkkeAvslåttKrav(
        søknader: List<Søknad>,
        ikkeAvslåttKrav: RelevantSøknadKrav
    ): Resultat {
        val (søknaderEtterKrav, søknaderPåEllerFørKrav) =
            søknader.partition { it.mottattDato.isAfter(ikkeAvslåttKrav.søknadsdato.dato) }
        return Resultat(
            automatiskeVurderinger = søknaderEtterKrav.map(::tilleggsopplysning).toSet(),
            søknaderTilManuellVurdering = søknaderPåEllerFørKrav.map {
                SøknadTilManuellVurdering(
                    it.journalpostId,
                    "søknad på eller før ikke-avslått krav, og saken har avslag etter § 11-27"
                )
            }
        )
    }

    /**
     * Bare krav med avslag: tidligste søknad blir nytt krav hvis alle søknader kommer etter siste avslåtte krav.
     * Kommer én søknad på eller før, avhenger alle de automatiske vurderingene av den, og alle må vurderes manuelt.
     */
    private fun vurderNårBareAvslåtteKrav(søknader: List<Søknad>, sisteAvslåtteKrav: RelevantSøknadKrav): Resultat {
        if (søknader.any { !it.mottattDato.isAfter(sisteAvslåtteKrav.søknadsdato.dato) }) {
            return alleTilManuellVurdering(søknader, "søknad på eller før krav med avslag etter § 11-27")
        }
        return nyttKravOgTilleggsopplysninger(søknader)
    }

    private fun nyttKravOgTilleggsopplysninger(søknader: List<Søknad>): Resultat {
        val kravFraTidligsteSøknad = nyttKrav(søknader.first(), overstyrMuligRettFra = null)
        val tilleggsopplysninger = søknader.drop(1).map(::tilleggsopplysning)
        val automatiskeVurderinger = setOf(kravFraTidligsteSøknad) + tilleggsopplysninger
        return Resultat(
            automatiskeVurderinger = automatiskeVurderinger,
            søknaderTilManuellVurdering = emptyList()
        )
    }

    private fun alleTilManuellVurdering(søknader: List<Søknad>, årsak: String) =
        Resultat(
            automatiskeVurderinger = emptySet(),
            søknaderTilManuellVurdering = søknader.map { SøknadTilManuellVurdering(it.journalpostId, årsak) })

    /**
     * Saksbehandler kan ha satt en tidligere dato for når retten starter (§ 22-13 sjuende ledd) på kravet som blir
     * erstattet. Den datoen flyttes til det nye kravet bare hvis den er før den nye søknadens mottatte dato. Ellers
     * gir den ingen tidligere rett, og vi lar den falle bort.
     *
     * Filteret sørger også for at `muligRettFra` på det nye kravet aldri blir senere enn søknadsdatoen (samme
     * regel som `KravValidering.validerRelevantKrav` håndhever for saksbehandlers egne vurderinger).
     */
    private fun overstyringSomKanFølgeMed(gammeltKrav: RelevantSøknadKrav, søknad: Søknad): OverstyrMuligRettFra? =
        gammeltKrav.overstyrMuligRettFra?.takeIf { it.dato.isBefore(søknad.mottattDato) }

    private fun nyttKrav(søknad: Søknad, overstyrMuligRettFra: OverstyrMuligRettFra?): KravVurdering =
        gjenbruk(
            RelevantSøknadKrav(
                referanse = referanseFor(søknad.journalpostId),
                journalpostId = søknad.journalpostId,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = BEGRUNNELSE,
                vurdertIBehandling = behandlingId,
                opprettet = tidspunkt,
                søknadsdato = Søknadsdato(søknad.mottattDato, SøknadsdatoÅrsak.SøknadMottatt, BEGRUNNELSE),
                overstyrMuligRettFra = overstyrMuligRettFra,
                muligRettFra = overstyrMuligRettFra?.dato ?: søknad.mottattDato,
            )
        )

    private fun tilleggsopplysning(søknad: Søknad): KravVurdering =
        gjenbruk(
            Tilleggsopplysning(
                referanse = referanseFor(søknad.journalpostId),
                journalpostId = søknad.journalpostId,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = BEGRUNNELSE,
                vurdertIBehandling = behandlingId,
                opprettet = tidspunkt,
            )
        )

    /**
     * Samme referanse som forrige automatiske vurdering av søknaden, så vurderinger etter § 11-27 fortsatt peker på
     * riktig krav.
     */
    private fun referanseFor(journalpostId: JournalpostId): Kravreferanse =
        automatiskeVurderingerFraForrigeKjøring.firstOrNull { it.forJournalpostId(journalpostId) }?.referanse
            ?: Kravreferanse.ny()

    /**
     * Gir forrige automatiske vurdering uendret hvis innholdet er det samme. Da får vi ikke en ny versjon av
     * vurderingen med nytt tidspunkt ved hver kjøring.
     */
    private fun gjenbruk(ny: KravVurdering): KravVurdering =
        automatiskeVurderingerFraForrigeKjøring.firstOrNull {
            it.referanse == ny.referanse && ny.medTidspunkt(it.opprettet) == it
        } ?: ny

    private fun KravVurdering.medTidspunkt(opprettet: Instant): KravVurdering = when (this) {
        is RelevantSøknadKrav -> copy(opprettet = opprettet)
        is Tilleggsopplysning -> copy(opprettet = opprettet)
        else -> this
    }

    companion object {
        const val BEGRUNNELSE = "Automatisk vurdert"
    }
}
