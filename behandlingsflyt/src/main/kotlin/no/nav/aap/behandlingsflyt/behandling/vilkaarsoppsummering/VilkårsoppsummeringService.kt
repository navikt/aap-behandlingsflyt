package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Endring
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.komponenter.repository.RepositoryProvider
import no.nav.aap.komponenter.tidslinje.somTidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class VurdertAvIdent(val bruker: Bruker, val dato: LocalDate, val erRetur: Boolean? = null) {
    override fun toString() = "VurdertAvIdent"
}

data class TidligerePeriodevurdering(
    val fom: LocalDate?,
    val tom: LocalDate?,
    val status: VurderingStatus?,
    val innhold: VurderingInnhold,
    val vurdertAv: VurdertAvIdent?
) {
    override fun toString() = "TidligerePeriodevurdering"
}

data class Periodevurdering(
    val fom: LocalDate?,
    val tom: LocalDate?,
    val status: VurderingStatus?,
    val innhold: VurderingInnhold,
    val vurdertIDenneBehandlingen: Boolean,
    val vurdertAv: VurdertAvIdent?,
    val tidligereVurderinger: List<TidligerePeriodevurdering>
) {
    override fun toString() = "Periodevurdering"
}

data class AvklaringsbehovVurderinger(
    val avklaringsbehovKode: AvklaringsbehovKode,
    val vurderinger: List<Periodevurdering>,
    val kvalitetssikretAv: VurdertAvIdent? = null,
    val besluttetAv: VurdertAvIdent? = null,
)

internal data class Oppsummeringsvurdering(
    val periode: Periode?,
    val status: VurderingStatus?,
    val begrunnelse: String,
    val bruker: Bruker?,
    val opprettet: Instant?,
    val vurdertIBehandling: BehandlingId? = null,
    // Flere barn, ytelser og krav kan vurderes uavhengig i samme avklaringsbehov.
    val gruppe: Any = Unit,
    // Kort med flere spørsmål og svar har egen innholdstype. Uten den vises bare begrunnelsen.
    val innhold: VurderingInnhold? = null
) {
    fun innholdEllerTekst(): VurderingInnhold = innhold ?: TekstInnhold(begrunnelse)

    fun vurdertAv(): VurdertAvIdent? = bruker?.let { bruker ->
        opprettet?.let { VurdertAvIdent(bruker, it.atZone(oslo).toLocalDate()) }
    }

    override fun toString() = "Oppsummeringsvurdering"
}

private fun Endring.tilVurdertAv(returstatus: Status) =
    VurdertAvIdent(endretAv, tidsstempel.atZone(oslo).toLocalDate(), status == returstatus)

internal val oslo: ZoneId = ZoneId.of("Europe/Oslo")
internal fun LocalDateTime.tilInstant(): Instant = atZone(oslo).toInstant()
internal fun oppfylt(oppfylt: Boolean): VurderingStatus =
    if (oppfylt) VurderingStatus.OPPFYLT else VurderingStatus.IKKE_OPPFYLT

internal fun slåSammen(vararg tekster: String?): String =
    tekster.filterNotNull().filter { it.isNotBlank() }.joinToString("\n\n")

/** Aktivitetsplikt hører til egne behandlinger uten Foreslå vedtak. Krav og klage vises ikke i oppsummeringen. */
private val ikkeIOppsummering = setOf(
    Definisjon.VURDER_BRUDD_11_7, Definisjon.EFFEKTUER_11_7, Definisjon.VURDER_BRUDD_11_9,
    Definisjon.VURDER_KRAV, Definisjon.VURDER_FORMKRAV, Definisjon.VURDER_KLAGE_KONTOR, Definisjon.VURDER_KLAGE_NAY,
)

class VilkårsoppsummeringService(private val repositoryProvider: RepositoryProvider) {
    private val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
    private val avklaringsbehovRepository = repositoryProvider.provide<AvklaringsbehovRepository>()

    fun utled(behandling: Behandling): List<AvklaringsbehovVurderinger> {
        val behovene = avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        val kandidater = behovene.avklaringsbehovSomKreverToTrinn().filter { it.definisjon !in ikkeIOppsummering } +
                listOfNotNull(behovene.hentBehovForDefinisjon(Definisjon.SKRIV_SYKDOMSVURDERING_BREV))
                    .filter { behov -> behov.aktivHistorikk.any { it.status.erAvsluttet() } }
        if (kandidater.isEmpty()) return emptyList()

        val forrigeBehandling = behandling.forrigeBehandlingId?.let { behandlingRepository.hent(it) }
        return kandidater.distinctBy { it.definisjon }
            .sortedWith(behandling.flyt().avklaringsbehovComparator)
            .mapNotNull { behov ->
                val mapper = Vilkårsvurderinger(repositoryProvider, behov.definisjon)
                val gjeldende = mapper.hent(behandling)
                if (gjeldende.isEmpty()) return@mapNotNull null
                val vurderingerFraForrigeBehandling = forrigeBehandling?.let { mapper.hent(it) }.orEmpty()
                val perioder = byggPeriodevurderinger(
                    behandling.id, gjeldende, forrigeBehandling?.id, vurderingerFraForrigeBehandling
                )
                perioder.takeIf { it.isNotEmpty() }?.let {
                    AvklaringsbehovVurderinger(
                        behov.definisjon.kode,
                        it,
                        kvalitetssikretAv = behovene.hentNyesteKvalitetssikringGittDefinisjon(behov.definisjon)
                            ?.let { endring -> endring.tilVurdertAv(Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER) },
                        besluttetAv = behovene.hentNyesteBeslutningGittDefinisjon(behov.definisjon)
                            ?.let { endring -> endring.tilVurdertAv(Status.SENDT_TILBAKE_FRA_BESLUTTER) },
                    )
                }
            }
    }
}

internal fun byggPeriodevurderinger(
    behandlingId: BehandlingId,
    vurderinger: List<Oppsummeringsvurdering>,
    forrigeBehandlingId: BehandlingId?,
    vurderingerFraForrigeBehandling: List<Oppsummeringsvurdering>
): List<Periodevurdering> {
    val kjede = Behandlingskjede(behandlingId, forrigeBehandlingId, vurderingerFraForrigeBehandling)
    val gjeldende = vurderinger.map { kjede.fyllInnOpphavsbehandling(it, behandlingId) }
        .filter { kjede.posisjon(it.vurdertIBehandling) != null }
        .distinct()
    val vurderingerIForrigeBehandling = kjede.vurderingerIForrigeBehandling()

    fun tilPeriode(vurdering: Oppsummeringsvurdering, periode: Periode?): Periodevurdering {
        val historiske = kjede.historiskeVurderinger(vurderingerIForrigeBehandling, vurdering, periode)
        return vurdering.tilPeriodevurdering(periode, behandlingId, historiske)
    }

    return gjeldende.groupBy { it.gruppe }.values.flatMap { gruppe ->
        val utenPerioder = gruppe.filter { it.periode == null }
        val periodiserte = gruppe.filter { it.periode != null }
        val periodeløs = utenPerioder.maxWithOrNull(kjede.sortering)
            ?.takeUnless { it.bruker == SYSTEMBRUKER }
            ?.let { tilPeriode(it, null) }
        val perioder = periodiserte.sortedWith(kjede.sortering).somTidslinje { requireNotNull(it.periode) }
            .segmenter()
            .filter { it.verdi.bruker != SYSTEMBRUKER }
            .map { tilPeriode(it.verdi, it.periode) }
        listOfNotNull(periodeløs) + perioder
    }.sortedWith(compareBy<Periodevurdering> { it.fom }.thenBy { it.tom })
}

/** Behandlingene vi laster vurderinger fra: forrige og denne, i rekkefølge. */
private class Behandlingskjede(
    private val behandlingId: BehandlingId,
    private val forrigeBehandlingId: BehandlingId?,
    private val vurderingerFraForrigeBehandling: List<Oppsummeringsvurdering>
) {
    private val rekkefølge = listOfNotNull(forrigeBehandlingId, behandlingId)
    private val posisjonIKjeden = rekkefølge.withIndex().associate { it.value to it.index }
    private val eldsteLastedeBehandling = rekkefølge.minOf { it.id }

    val sortering: Comparator<Oppsummeringsvurdering> =
        compareBy<Oppsummeringsvurdering> { requireNotNull(posisjon(it.vurdertIBehandling)) }
            .thenBy { it.opprettet }
            .thenBy { it.periode?.fom }

    // Behandlinger eldre enn forrige behandling lastes ikke, men vurderinger videreført derfra gjelder fortsatt.
    fun posisjon(id: BehandlingId?): Int? = id?.let {
        posisjonIKjeden[it] ?: (-1).takeIf { _ -> it.id < eldsteLastedeBehandling }
    }

    // Eldre grunnlag mangler opphavsbehandling. Lik vurdering i forrige behandling er videreført.
    fun fyllInnOpphavsbehandling(
        vurdering: Oppsummeringsvurdering,
        lestFraBehandling: BehandlingId
    ): Oppsummeringsvurdering {
        if (vurdering.vurdertIBehandling != null) return vurdering
        val erVidereført = forrigeBehandlingId != null &&
                posisjonIKjeden.getValue(forrigeBehandlingId) <= posisjonIKjeden.getValue(lestFraBehandling) &&
                vurdering in vurderingerFraForrigeBehandling
        val opphav = if (erVidereført) forrigeBehandlingId else lestFraBehandling
        return vurdering.copy(vurdertIBehandling = opphav)
    }

    // Det som gjaldt i forrige behandling, uansett hvilken behandling vurderingen opprinnelig ble gjort i.
    // Erstattede utkast i samme behandling er ikke med.
    fun vurderingerIForrigeBehandling(): List<Oppsummeringsvurdering> {
        val id = forrigeBehandlingId ?: return emptyList()
        return vurderingerFraForrigeBehandling.map { fyllInnOpphavsbehandling(it, id) }
            .filter { (posisjon(it.vurdertIBehandling) ?: Int.MAX_VALUE) <= posisjonIKjeden.getValue(id) }
            .groupBy { it.gruppe }.values.flatMap { gjeldendePerioder(it, sortering) }
            .filter { it.bruker != SYSTEMBRUKER }
            .distinct()
    }

    fun historiskeVurderinger(
        vurderingerIForrigeBehandling: List<Oppsummeringsvurdering>,
        vurdering: Oppsummeringsvurdering,
        periode: Periode?
    ): List<TidligerePeriodevurdering> =
        vurderingerIForrigeBehandling.filter { gammel ->
            gammel.gruppe == vurdering.gruppe &&
                    requireNotNull(posisjon(gammel.vurdertIBehandling)) <
                    requireNotNull(posisjon(vurdering.vurdertIBehandling)) &&
                    (periode == null || gammel.periode == null || gammel.periode.overlapper(periode))
        }.sortedWith(sortering.reversed()).map { it.tilTidligerePeriodevurdering() }
}

private fun gjeldendePerioder(
    gruppe: List<Oppsummeringsvurdering>,
    sortering: Comparator<Oppsummeringsvurdering>
): List<Oppsummeringsvurdering> =
    listOfNotNull(gruppe.filter { it.periode == null }.maxWithOrNull(sortering)) +
            gruppe.filter { it.periode != null }.sortedWith(sortering)
                .somTidslinje { requireNotNull(it.periode) }.segmenter()
                .map { it.verdi.copy(periode = it.periode) }

private fun Oppsummeringsvurdering.tilTidligerePeriodevurdering() = TidligerePeriodevurdering(
    periode?.fom,
    periode?.tom?.takeUnless { it == Tid.MAKS },
    status,
    innholdEllerTekst(),
    vurdertAv()
)

private fun Oppsummeringsvurdering.tilPeriodevurdering(
    periode: Periode?,
    behandlingId: BehandlingId,
    historiske: List<TidligerePeriodevurdering>
) = Periodevurdering(
    periode?.fom,
    periode?.tom?.takeUnless { it == Tid.MAKS },
    status,
    innholdEllerTekst(),
    vurdertIBehandling == behandlingId,
    vurdertAv(),
    historiske
)
