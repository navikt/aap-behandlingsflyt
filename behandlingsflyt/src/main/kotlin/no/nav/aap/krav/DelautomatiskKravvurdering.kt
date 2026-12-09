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
 * Systemvurderingene regnes på nytt ved hver kjøring ut fra vedtatte vurderinger og vurderinger saksbehandler har
 * gjort i behandlingen. Vurderinger fra saksbehandler blir aldri endret.
 *
 * En søknad er bare åpenbar når forslaget ikke avhenger av hvordan en uklar søknad blir vurdert. Derfor endres ikke
 * et systemforslag når saksbehandler vurderer de uklare søknadene.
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
 * Et krav K saksbehandler har vurdert i behandlingen, tas aldri over automatisk: søknader før K blir manuelle.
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
    private val tidligereSystemvurderinger = vurderingerIBehandling.filter { it.erAutomatiskVurdert() }

    /** Vurderingene systemet ikke kan endre: vedtatte og saksbehandlers vurderinger i behandlingen. */
    private val fasteVurderinger = KravGrunnlag(vedtatteVurderinger + saksbehandlersVurderinger)
    private val kravOgAvslag = KravOgAvslag11_27(fasteVurderinger, avslag11_27Grunnlag)

    fun vurder(søknaderIBehandling: List<Søknad>): Resultat {
        val søknader = søknaderIBehandling
            .filter { søknad -> fasteVurderinger.vurderinger.none { it.forJournalpostId(søknad.journalpostId) } }
            .sortedBy { it.mottattDato }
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
