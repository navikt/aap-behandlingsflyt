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
 * Delautomatisk vurdering av krav: søknader der svaret er åpenbart, vurderes automatisk. De andre står uten
 * vurdering, og saksbehandler vurderer dem i `VURDER_KRAV`.
 *
 * Steget har to moduser:
 *
 * - **Ingen manuell vurdering i behandlingen:** alle systemforslag regnes på nytt fra de vedtatte vurderingene ved
 *   hver kjøring. En søknad med tidligere dato kan da ta over et krav som systemet har foreslått.
 * - **Minst én manuell vurdering i behandlingen:** systemforslagene ligger fast, slik saksbehandler så dem. Bare
 *   nye søknader uten vurdering vurderes, og bare hvis alle er mottatt etter søknadene som allerede er vurdert i
 *   behandlingen. Ellers vurderes de nye søknadene manuelt.
 *
 * Vurderinger fra saksbehandler blir aldri endret. En søknad er bare åpenbar når forslaget ikke avhenger av hvordan
 * en uklar søknad blir vurdert.
 *
 * Regler (dato for søknad = mottatt dato, «etter» betyr strengt etter):
 *
 * | Situasjon                                       | Søknad                                    | Resultat                                      |
 * |-------------------------------------------------|-------------------------------------------|-----------------------------------------------|
 * | Ingen relevante krav                            | Tidligste                                 | Nytt krav                                     |
 * |                                                 | Øvrige                                    | Tilleggsopplysning                            |
 * | Ett ikke avslått krav K, ingen krav med avslag  | Før K (tidligste)                         | Tar over som krav, K blir tilleggsopplysning  |
 * |                                                 | Ellers                                    | Tilleggsopplysning                            |
 * | Bare krav med avslag                            | Alle etter siste avslåtte krav: tidligste | Nytt krav, øvrige tilleggsopplysning          |
 * |                                                 | Minst én på eller før siste avslåtte krav | Alle manuelle                                 |
 * | Krav med avslag og ett ikke avslått krav K      | Etter K                                   | Tilleggsopplysning                            |
 * |                                                 | På eller før K                            | Manuell                                       |
 * | Flere ikke avslåtte krav                        | Alle                                      | Manuell                                       |
 *
 * Et krav K saksbehandler har vurdert på nytt i behandlingen (for eksempel sjuende ledd på et vedtatt krav), tas
 * aldri over automatisk: søknader før K blir manuelle.
 */
class DelautomatiskKravvurdering(
    private val behandlingId: BehandlingId,
    private val vedtatteVurderinger: Set<KravVurdering>,
    private val vurderingerIBehandling: Set<KravVurdering>,
    private val avslag11_27Grunnlag: Avslag11_27Grunnlag?,
    private val tidspunkt: Instant,
) {
    data class Søknad(val journalpostId: JournalpostId, val mottattDato: LocalDate)

    data class UklarSøknad(val journalpostId: JournalpostId, val årsak: String)

    data class Resultat(
        /** Alle systemvurderinger behandlingen skal ha etter denne kjøringen. */
        val systemvurderinger: Set<KravVurdering>,
        val uklareSøknader: List<UklarSøknad>,
    )

    private val saksbehandlersVurderinger = vurderingerIBehandling.filterNot { it.erAutomatiskVurdert() }.toSet()
    private val tidligereSystemvurderinger = vurderingerIBehandling.filter { it.erAutomatiskVurdert() }.toSet()

    fun vurder(søknaderIBehandling: List<Søknad>): Resultat =
        if (saksbehandlersVurderinger.isEmpty()) {
            vurderPåNytt(søknaderIBehandling)
        } else {
            vurderMedFasteForslag(søknaderIBehandling)
        }

    /** Ingen manuell vurdering i behandlingen: regn alle systemforslag på nytt fra de vedtatte vurderingene. */
    private fun vurderPåNytt(søknaderIBehandling: List<Søknad>): Resultat {
        val vedtatte = KravGrunnlag(vedtatteVurderinger)
        val søknader = søknaderIBehandling.filterNot { vedtatte.harVurderingFor(it) }
        return vurderSøknader(søknader, KravOgAvslag11_27(vedtatte, avslag11_27Grunnlag))
    }

    /**
     * Minst én manuell vurdering i behandlingen: forslagene ligger fast. Nye søknader vurderes mot alt som er
     * vurdert, men bare hvis de er mottatt etter alle søknadene som allerede er vurdert i behandlingen.
     */
    private fun vurderMedFasteForslag(søknaderIBehandling: List<Søknad>): Resultat {
        val faste = KravGrunnlag(vedtatteVurderinger + vurderingerIBehandling)
        val (vurderte, nye) = søknaderIBehandling.partition { faste.harVurderingFor(it) }
        if (nye.isEmpty()) return Resultat(tidligereSystemvurderinger, emptyList())

        val senestVurderte = vurderte.maxOfOrNull { it.mottattDato }
        val resultat = if (senestVurderte != null && nye.any { !it.mottattDato.isAfter(senestVurderte) }) {
            alleUklare(nye, "søknad mottatt på eller før søknad som allerede er vurdert i behandlingen")
        } else {
            vurderSøknader(nye, KravOgAvslag11_27(faste, avslag11_27Grunnlag))
        }
        return resultat.copy(systemvurderinger = tidligereSystemvurderinger + resultat.systemvurderinger)
    }

    private fun KravGrunnlag.harVurderingFor(søknad: Søknad): Boolean =
        vurderinger.any { it.forJournalpostId(søknad.journalpostId) }

    private fun vurderSøknader(søknaderUtenVurdering: List<Søknad>, kravOgAvslag: KravOgAvslag11_27): Resultat {
        val søknader = søknaderUtenVurdering.sortedBy { it.mottattDato }
        if (søknader.isEmpty()) return Resultat(emptySet(), emptyList())

        val krav = kravOgAvslag.relevanteSøknadskravSortert()
        val ikkeAvslåtteKrav = kravOgAvslag.ikkeAvslåtteKrav()
        val avslåtteKrav = krav.filter { kravOgAvslag.harAvslag11_27(it) }

        return when {
            ikkeAvslåtteKrav.size > 1 ->
                alleUklare(søknader, "saken har flere krav uten avslag etter § 11-27")

            krav.isEmpty() ->
                nyttKravOgTilleggsopplysninger(søknader)

            ikkeAvslåtteKrav.size == 1 && avslåtteKrav.isEmpty() ->
                vurderMotIkkeAvslåttKrav(søknader, ikkeAvslåtteKrav.single())

            ikkeAvslåtteKrav.size == 1 ->
                vurderMotIkkeAvslåttKravEtterAvslag(søknader, ikkeAvslåtteKrav.single())

            else ->
                vurderEtterAvslag(søknader, avslåtteKrav.last())
        }
    }

    /** Ett ikke avslått krav K og ingen avslag: dagens regel. En søknad før K tar over, resten blir tilleggsopplysning. */
    private fun vurderMotIkkeAvslåttKrav(søknader: List<Søknad>, ikkeAvslåttKrav: RelevantSøknadKrav): Resultat {
        val førKrav = søknader.filter { it.mottattDato.isBefore(ikkeAvslåttKrav.søknadsdato.dato) }
        val etterKrav = søknader - førKrav.toSet()
        val tilleggsopplysninger = etterKrav.map(::tilleggsopplysning)

        if (førKrav.isEmpty()) {
            return Resultat(tilleggsopplysninger.toSet(), emptyList())
        }
        if (ikkeAvslåttKrav.vurdertIBehandling == behandlingId && !ikkeAvslåttKrav.erAutomatiskVurdert()) {
            return Resultat(
                tilleggsopplysninger.toSet(),
                førKrav.map { UklarSøknad(it.journalpostId, "søknad før krav saksbehandler har vurdert") }
            )
        }

        val overtar = førKrav.first()
        val nyttKrav = nyttKrav(overtar, overstyringSomKanFølgeMed(ikkeAvslåttKrav, overtar))
        val nedgradert = gjenbruk(
            Tilleggsopplysning(
                referanse = ikkeAvslåttKrav.referanse,
                journalpostId = ikkeAvslåttKrav.journalpostId,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = BEGRUNNELSE,
                vurdertIBehandling = behandlingId,
                opprettet = tidspunkt,
            )
        )
        val øvrige = førKrav.drop(1).map(::tilleggsopplysning)
        return Resultat((listOf(nyttKrav, nedgradert) + øvrige + tilleggsopplysninger).toSet(), emptyList())
    }

    /** Krav med avslag og ett ikke avslått krav K: søknader etter K er tilleggsopplysninger, de andre er uklare. */
    private fun vurderMotIkkeAvslåttKravEtterAvslag(søknader: List<Søknad>, ikkeAvslåttKrav: RelevantSøknadKrav): Resultat {
        val (etterKrav, påEllerFørKrav) = søknader.partition { it.mottattDato.isAfter(ikkeAvslåttKrav.søknadsdato.dato) }
        return Resultat(
            etterKrav.map(::tilleggsopplysning).toSet(),
            påEllerFørKrav.map { UklarSøknad(it.journalpostId, "søknad på eller før ikke avslått krav etter avslag 11-27") }
        )
    }

    /**
     * Bare krav med avslag: tidligste søknad blir nytt krav hvis alle søknader kommer etter siste avslåtte krav.
     * Kommer én søknad på eller før, avhenger alle forslagene av den, og alle blir uklare.
     */
    private fun vurderEtterAvslag(søknader: List<Søknad>, sisteAvslåtteKrav: RelevantSøknadKrav): Resultat {
        if (søknader.any { !it.mottattDato.isAfter(sisteAvslåtteKrav.søknadsdato.dato) }) {
            return alleUklare(søknader, "søknad på eller før krav med avslag 11-27")
        }
        return nyttKravOgTilleggsopplysninger(søknader)
    }

    private fun nyttKravOgTilleggsopplysninger(søknader: List<Søknad>): Resultat {
        val nyttKrav = nyttKrav(søknader.first(), overstyrMuligRettFra = null)
        val tilleggsopplysninger = søknader.drop(1).map(::tilleggsopplysning)
        return Resultat((listOf(nyttKrav) + tilleggsopplysninger).toSet(), emptyList())
    }

    private fun alleUklare(søknader: List<Søknad>, årsak: String) =
        Resultat(emptySet(), søknader.map { UklarSøknad(it.journalpostId, årsak) })

    /**
     * Overstyring etter § 22-13 sjuende ledd følger med til kravet som tar over, slik som i dag. Den følger bare
     * med hvis datoen er før søknadsdatoen til det nye kravet, ellers ville overstyringen gitt senere rett.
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

    /** Samme referanse som forrige systemvurdering av søknaden, så 11-27-vurderinger o.l. fortsatt peker riktig. */
    private fun referanseFor(journalpostId: JournalpostId): Kravreferanse =
        tidligereSystemvurderinger.firstOrNull { it.forJournalpostId(journalpostId) }?.referanse
            ?: Kravreferanse.ny()

    /** Gir forrige systemvurdering uendret hvis innholdet er det samme, slik at en ny kjøring ikke endrer noe. */
    private fun gjenbruk(ny: KravVurdering): KravVurdering =
        tidligereSystemvurderinger.firstOrNull { it.referanse == ny.referanse && it.utenTidspunkt() == ny.utenTidspunkt() }
            ?: ny

    private fun KravVurdering.utenTidspunkt(): KravVurdering = when (this) {
        is RelevantSøknadKrav -> copy(opprettet = Instant.EPOCH)
        is Tilleggsopplysning -> copy(opprettet = Instant.EPOCH)
        else -> this
    }

    companion object {
        const val BEGRUNNELSE = "Automatisk vurdert"
    }
}
