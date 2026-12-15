package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.ÅrsakTilSettPåVent
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.GradBehov
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.LocalDate
import java.time.LocalDateTime

data class Endring(
    val status: Status,
    val tidsstempel: LocalDateTime = LocalDateTime.now(),
    val begrunnelse: String,
    val grunn: ÅrsakTilSettPåVent? = null,
    val frist: LocalDate? = null,
    val endretAv: Bruker,
    val årsakTilRetur: List<ÅrsakTilRetur> = emptyList(),
    /**
     * Perioder som vurderingene minst må dekke
     */
    val perioderVedtaketBehøverVurdering: Set<Periode>? = null,
    /**
     * Perioder som mangler gyldige vurderinger; 
     * Enten fordi det ikke finnes en vurdering, 
     * eller fordi vurderingen av andre årsaker ikke er god nok
     */
    val perioderSomIkkeErTilstrekkeligVurdert: Set<Periode>? = null,
    /**
     * Perioder som det er mulig å vurdere.
     * Dette er periodene vilkåret kan påvirke utfallet av saken,
     * men som ikke nødvendigvis må vurderes i dette vedtaket
     */
    val perioderVilkåretErRelevant: Set<Periode>? = null,
    val gradBehov: GradBehov? = null,
    /**
     * Avtrykk av løsningen saksbehandler sendte inn; se [Løsningsavtrykk]. Er null for endringer som ikke er
     * en løsning, og for løsninger fra før avtrykket ble innført.
     */
    val løsningsavtrykk: String? = null
) : Comparable<Endring> {

    override fun compareTo(other: Endring): Int {
        return tidsstempel.compareTo(other.tidsstempel)
    }

    val frivilligePerioder: List<Periode>?
        get() = perioderVilkåretErRelevant?.subtract(perioderVedtaketBehøverVurdering ?: emptySet())?.sorted()
}
