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
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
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
    // Avklaringsbehov med flere spørsmål og svar har egen innholdstype. Uten den vises bare begrunnelsen.
    val innhold: VurderingInnhold? = null,
    // Bruker og tidspunkt gjelder hele grunnlaget og fornyes også for vurderinger som ikke er endret (barnetillegg).
    val felleSignatur: Boolean = false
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

@Suppress("DEPRECATION")
private val ikkeIOppsummering = setOf(Definisjon.EFFEKTUER_11_7, Definisjon.VURDER_KRAV)

class VilkårsoppsummeringService(
    private val repositoryProvider: RepositoryProvider,
    gatewayProvider: GatewayProvider,
) {
    private val unleashGateway = gatewayProvider.provide<UnleashGateway>()
    private val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
    private val avklaringsbehovRepository = repositoryProvider.provide<AvklaringsbehovRepository>()

    fun utled(behandling: Behandling): List<AvklaringsbehovVurderinger> {
        val behovene = avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        val kandidater = behovene.avklaringsbehovSomKreverToTrinn().filter { it.definisjon !in ikkeIOppsummering } +
                listOfNotNull(behovene.hentBehovForDefinisjon(Definisjon.SKRIV_SYKDOMSVURDERING_BREV))
                    .filter { behov -> behov.aktivHistorikk.any { it.status.erAvsluttet() } }
        if (kandidater.isEmpty()) return emptyList()

        val forrigeBehandling = behandling.forrigeBehandlingId?.let { behandlingRepository.hent(it) }
        val visVedtakslengdeBeslutninger = unleashGateway.isEnabled(BehandlingsflytFeature.VedtakslengdeBeslutninger)
        return kandidater.distinctBy { it.definisjon }
            .sortedWith(behandling.flyt().avklaringsbehovComparator)
            .mapNotNull { behov ->
                val mapper = Vilkårsvurderinger(repositoryProvider, behov.definisjon, visVedtakslengdeBeslutninger)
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
                            ?.tilVurdertAv(Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER),
                        besluttetAv = behovene.hentNyesteBeslutningGittDefinisjon(behov.definisjon)
                            ?.tilVurdertAv(Status.SENDT_TILBAKE_FRA_BESLUTTER),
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

/**
 * Alderen til en vurdering er posisjonen til opphavsbehandlingen. Vurderinger videreføres bare fra forgjengere,
 * så opphav som verken er forrige eller nåværende behandling er en eldre forgjenger som ikke lastes.
 */
private class Behandlingskjede(
    private val behandlingId: BehandlingId,
    private val forrigeBehandlingId: BehandlingId?,
    private val vurderingerFraForrigeBehandling: List<Oppsummeringsvurdering>
) {
    private val posisjonForrige = 0
    private val posisjonNåværende = 1
    private val posisjonEldre = -1

    // Innholdet kan være beriket med registerdata som er endret siden forrige behandling, uten at vurderingen er det.
    private val forrigeUtenInnhold = vurderingerFraForrigeBehandling.associateBy { it.videreføringsnøkkel() }

    val sortering: Comparator<Oppsummeringsvurdering> =
        compareBy<Oppsummeringsvurdering> { requireNotNull(posisjon(it.vurdertIBehandling)) }
            .thenBy { it.opprettet }
            .thenBy { it.periode?.fom }

    fun posisjon(id: BehandlingId?): Int? = when (id) {
        null -> null
        behandlingId -> posisjonNåværende
        forrigeBehandlingId -> posisjonForrige
        else -> posisjonEldre
    }

    // Eldre grunnlag mangler opphavsbehandling. Lik vurdering i forrige behandling er videreført.
    fun fyllInnOpphavsbehandling(
        vurdering: Oppsummeringsvurdering,
        lestFraBehandling: BehandlingId
    ): Oppsummeringsvurdering {
        if (vurdering.vurdertIBehandling != null) return vurdering
        val forrige = forrigeUtenInnhold[vurdering.videreføringsnøkkel()]
            ?.takeIf { forrigeBehandlingId != null && posisjonForrige <= requireNotNull(posisjon(lestFraBehandling)) }
            ?: return vurdering.copy(vurdertIBehandling = lestFraBehandling)
        // TODO: Felles signatur fornyes for hele grunnlaget ved hver lagring. Hvis bare barn 2 endres i B, får barn 1
        //  B-signaturen, og C viser den i stedet for signaturen fra siste reelle endring. Å gå bakover i kjeden gir mange
        //  oppslag ved lange kjeder. Bedre løsning: løserne for barnetillegg og soning beholder vurdertAv/opprettet
        //  per uendret vurdering, så signaturen ikke fornyes.
        val signatur = if (vurdering.felleSignatur) forrige else vurdering
        return vurdering.copy(
            vurdertIBehandling = forrigeBehandlingId,
            bruker = signatur.bruker,
            opprettet = signatur.opprettet
        )
    }

    // Det som gjaldt i forrige behandling, uansett hvilken behandling vurderingen opprinnelig ble gjort i.
    // Erstattede utkast i samme behandling er ikke med.
    fun vurderingerIForrigeBehandling(): List<Oppsummeringsvurdering> {
        val id = forrigeBehandlingId ?: return emptyList()
        return vurderingerFraForrigeBehandling.map { fyllInnOpphavsbehandling(it, id) }
            .filter { (posisjon(it.vurdertIBehandling) ?: Int.MAX_VALUE) <= posisjonForrige }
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

// Sluttdatoen er avledet av neste vurdering, så en forkortet periode er fortsatt samme vurdering.
private fun Oppsummeringsvurdering.videreføringsnøkkel() =
    if (felleSignatur) {
        copy(bruker = null, opprettet = null, periode = periode?.let { Periode(it.fom, Tid.MAKS) }, innhold = (innhold as? BarnetilleggInnhold)?.copy(ident = null, navn = null, fødselsdato = null, erFolkeregisterbarn = false))
    } else {
        copy(innhold = null)
    }
