package no.nav.aap.krav

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId

/**
 * Kobler relevante krav fra søknad med avslag etter § 11-27.
 *
 * En sak kan ha flere relevante krav, men bare ett *ikke avslått* krav. Det må være kravet med senest søknadsdato.
 * Kravet med avslag avsluttes av det neste kravet.
 *
 * Ikke avslått betyr uten avslag etter § 11-27. Det er det eneste avslaget som knyttes direkte til kravreferansen.
 * Avslag på andre vilkår gjelder perioden, ikke kravet.
 *
 * Migrerte krav er ikke med: § 11-27 vurderes bare for krav fra søknad (se [Avslag11_27Grunnlag]).
 */
@Suppress("ClassName")
class KravOgAvslag11_27(
    private val kravGrunnlag: KravGrunnlag,
    private val avslag11_27Grunnlag: Avslag11_27Grunnlag?,
) {
    private val referanserMedAvslag = avslag11_27Grunnlag
        ?.gjeldendeVurderinger()
        .orEmpty()
        .filter { it.skalAvslås1127 == true }
        .map { it.referanse }
        .toSet()

    /** Gjeldende relevante krav fra søknad, sortert etter søknadsdato. */
    fun relevanteSøknadskravSortert(): List<RelevantSøknadKrav> =
        kravGrunnlag.gjeldendeSøknadKrav().sortedBy { it.søknadsdato.dato }

    fun harAvslag11_27(krav: RelevantSøknadKrav): Boolean = krav.referanse in referanserMedAvslag

    /** Relevante krav fra søknad uten avslag etter § 11-27, sortert etter søknadsdato. */
    fun ikkeAvslåtteKrav(): List<RelevantSøknadKrav> =
        relevanteSøknadskravSortert().filterNot { harAvslag11_27(it) }

    /**
     * Ikke avslåtte krav som må få avslag etter § 11-27 før behandlingen kan gå videre: alle unntatt kravet med
     * senest søknadsdato. Tom liste betyr at saken har høyst ett ikke avslått krav, og at det i så fall er det siste.
     */
    fun kravSomMåAvslås(): List<RelevantSøknadKrav> {
        val sisteKrav = relevanteSøknadskravSortert().lastOrNull() ?: return emptyList()
        return ikkeAvslåtteKrav().filterNot { it.referanse == sisteKrav.referanse }
    }

    /**
     * Avslag etter § 11-27 lagt inn i [behandlingId] som peker på et krav som ikke lenger er relevant. Det skjer når
     * kravsteget regner ut kravene på nytt, for eksempel når en søknad mottatt før kravet med avslag blir nytt krav.
     * Vedtatte avslag fra tidligere behandlinger teller ikke med: saksbehandler kan ikke fjerne dem.
     */
    private fun avslagPåKravSomIkkeLengerErRelevant(behandlingId: BehandlingId): List<Avslag11_27Vurdering> {
        val relevanteReferanser = relevanteSøknadskravSortert().map { it.referanse }.toSet()
        return avslag11_27Grunnlag?.gjeldendeVurderinger().orEmpty()
            .filter { it.vurdertIBehandling == behandlingId && it.referanse !in relevanteReferanser }
    }

    /** Krav fra søknad som ble laget i [behandlingId], og som ikke har noen vurdering etter § 11-27. */
    private fun nyeKravUtenAvslagsvurdering(behandlingId: BehandlingId): List<RelevantSøknadKrav> {
        val vurderteReferanser = avslag11_27Grunnlag?.gjeldendeVurderinger().orEmpty().map { it.referanse }.toSet()
        return relevanteSøknadskravSortert()
            .filter { it.vurdertIBehandling == behandlingId && it.referanse !in vurderteReferanser }
    }

    /**
     * Nye krav fra [behandlingId] som saksbehandler må vurdere etter § 11-27, fordi kravsteget har byttet ut et krav
     * saksbehandler hadde vurdert i behandlingen. Uten vurdering av det nye kravet ville avslaget på det gamle
     * kravet forsvunnet uten at noen har tatt stilling til det nye.
     *
     * Reglen leser *denne* tilstanden for å finne ut om et krav er byttet ut, og [etter] for å se om de nye kravene er
     * vurdert. Steget bruker dagens tilstand for begge. Løseren bruker tilstanden før løsningen som «denne», og
     * tilstanden som skal lagres som [etter], slik at en løsning som vurderer det nye kravet slipper videre.
     */
    fun nyeKravSomMåVurderesFordiKravErByttetUt(
        behandlingId: BehandlingId,
        etter: KravOgAvslag11_27 = this,
    ): List<RelevantSøknadKrav> {
        if (avslagPåKravSomIkkeLengerErRelevant(behandlingId).isEmpty()) return emptyList()
        return etter.nyeKravUtenAvslagsvurdering(behandlingId)
    }
}
