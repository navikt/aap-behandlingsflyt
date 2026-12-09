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
 * Søknadene i behandlingen vurderes én om gangen i rekkefølge etter mottatt dato. Hver søknad vurderes mot det som
 * ligger før den i tid: vedtatte vurderinger og vurderingene av tidligere søknader i behandlingen, både
 * systemforslag og saksbehandlers vurderinger. Saksbehandlers vurdering av en søknad påvirker derfor bare forslag
 * for senere søknader. Vurderinger fra saksbehandler blir aldri endret.
 *
 * Er en søknad uklar, blir alle senere søknader uten vurdering fra saksbehandler også uklare, fordi forslagene
 * deres kan avhenge av den uklare søknaden.
 *
 * Regler for én søknad S (dato = mottatt dato, «etter» betyr strengt etter):
 *
 * | Situasjon før S                                 | S                              | Resultat                                     |
 * |-------------------------------------------------|--------------------------------|----------------------------------------------|
 * | Ingen relevante krav                            |                                | Nytt krav                                    |
 * | Ett ikke avslått krav K, ingen krav med avslag  | Før K                          | Tar over som krav, K blir tilleggsopplysning |
 * |                                                 | Ellers                         | Tilleggsopplysning                           |
 * | Bare krav med avslag                            | Etter siste avslåtte krav      | Nytt krav                                    |
 * |                                                 | Ellers                         | Manuell                                      |
 * | Krav med avslag og ett ikke avslått krav K      | Etter K                        | Tilleggsopplysning                           |
 * |                                                 | Ellers                         | Manuell                                      |
 * | Flere ikke avslåtte krav                        |                                | Manuell                                      |
 *
 * Et krav K saksbehandler har vurdert i behandlingen, tas aldri over automatisk: S før K blir manuell.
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

    private sealed interface Utfall {
        data class Vurdert(val vurderinger: List<KravVurdering>) : Utfall
        data class Uklar(val årsak: String) : Utfall
    }

    private val saksbehandlersVurderinger = vurderingerIBehandling.filterNot { it.erAutomatiskVurdert() }.toSet()
    private val tidligereSystemvurderinger = vurderingerIBehandling.filter { it.erAutomatiskVurdert() }

    fun vurder(søknaderIBehandling: List<Søknad>): Resultat {
        val søknader = søknaderIBehandling
            .filter { søknad -> vedtatteVurderinger.none { it.forJournalpostId(søknad.journalpostId) } }
            .sortedBy { it.mottattDato }

        // Saksbehandlers nye vurderinger av vedtatte krav (f.eks. sjuende ledd) gjelder fra start. Vurderinger av
        // søknader i behandlingen legges til når søknaden kommer i rekkefølgen.
        val vurderingAvSøknad = saksbehandlersVurderinger
            .filter { vurdering -> søknader.any { vurdering.forJournalpostId(it.journalpostId) } }
            .associateBy { it.journalpostId }
        var tilstand: Set<KravVurdering> = vedtatteVurderinger + (saksbehandlersVurderinger - vurderingAvSøknad.values.toSet())

        val systemvurderinger = mutableListOf<KravVurdering>()
        val uklare = mutableListOf<UklarSøknad>()

        for (søknad in søknader) {
            val manuell = vurderingAvSøknad[søknad.journalpostId]
            if (manuell != null) {
                tilstand = tilstand.erstattMed(listOf(manuell))
                continue
            }
            if (uklare.isNotEmpty()) {
                uklare += UklarSøknad(søknad.journalpostId, "søknad etter en uklar søknad")
                continue
            }
            when (val utfall = vurderEn(søknad, KravOgAvslag11_27(KravGrunnlag(tilstand), avslag11_27Grunnlag))) {
                is Utfall.Uklar -> uklare += UklarSøknad(søknad.journalpostId, utfall.årsak)
                is Utfall.Vurdert -> {
                    systemvurderinger += utfall.vurderinger
                    tilstand = tilstand.erstattMed(utfall.vurderinger)
                }
            }
        }
        return Resultat(systemvurderinger.toSet(), uklare)
    }

    /** Nye vurderinger erstatter tidligere vurderinger med samme referanse, f.eks. et krav som blir nedgradert. */
    private fun Set<KravVurdering>.erstattMed(nye: List<KravVurdering>): Set<KravVurdering> {
        val referanser = nye.map { it.referanse }.toSet()
        return filterNot { it.referanse in referanser }.toSet() + nye
    }

    private fun vurderEn(søknad: Søknad, kravOgAvslag: KravOgAvslag11_27): Utfall {
        val krav = kravOgAvslag.relevanteSøknadskravSortert()
        val ikkeAvslåtteKrav = kravOgAvslag.ikkeAvslåtteKrav()
        val avslåtteKrav = krav.filter { kravOgAvslag.harAvslag11_27(it) }

        return when {
            ikkeAvslåtteKrav.size > 1 ->
                Utfall.Uklar("saken har flere krav uten avslag etter § 11-27")

            krav.isEmpty() ->
                Utfall.Vurdert(listOf(nyttKrav(søknad, overstyrMuligRettFra = null)))

            ikkeAvslåtteKrav.size == 1 && avslåtteKrav.isEmpty() ->
                vurderMotIkkeAvslåttKrav(søknad, ikkeAvslåtteKrav.single())

            ikkeAvslåtteKrav.size == 1 ->
                if (søknad.mottattDato.isAfter(ikkeAvslåtteKrav.single().søknadsdato.dato)) {
                    Utfall.Vurdert(listOf(tilleggsopplysning(søknad)))
                } else {
                    Utfall.Uklar("søknad på eller før ikke avslått krav etter avslag 11-27")
                }

            else ->
                if (søknad.mottattDato.isAfter(avslåtteKrav.last().søknadsdato.dato)) {
                    Utfall.Vurdert(listOf(nyttKrav(søknad, overstyrMuligRettFra = null)))
                } else {
                    Utfall.Uklar("søknad på eller før krav med avslag 11-27")
                }
        }
    }

    /** Ett ikke avslått krav K og ingen avslag: dagens regel. En søknad før K tar over, ellers tilleggsopplysning. */
    private fun vurderMotIkkeAvslåttKrav(søknad: Søknad, ikkeAvslåttKrav: RelevantSøknadKrav): Utfall {
        if (!søknad.mottattDato.isBefore(ikkeAvslåttKrav.søknadsdato.dato)) {
            return Utfall.Vurdert(listOf(tilleggsopplysning(søknad)))
        }
        if (ikkeAvslåttKrav.vurdertIBehandling == behandlingId && !ikkeAvslåttKrav.erAutomatiskVurdert()) {
            return Utfall.Uklar("søknad før krav saksbehandler har vurdert")
        }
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
        return Utfall.Vurdert(listOf(nyttKrav(søknad, overstyringSomKanFølgeMed(ikkeAvslåttKrav, søknad)), nedgradert))
    }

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
