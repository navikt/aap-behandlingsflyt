package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde

import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.erSystembruker
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.Instant
import java.time.LocalDate

data class VedtakslengdeGrunnlag(
    val vurderinger: List<VedtakslengdeVurdering>
) {
    fun gjeldendeVurdering(): VedtakslengdeVurdering? = historikk().lastOrNull()?.vurdering

    /**
     * Beslutningene om sluttdato, eldste først. Hver behandling bidrar med én vurdering, og manuell går foran automatisk.
     *
     * Dette er en liste og ikke en tidslinje, fordi en vurdering kan beholde sluttdatoen. Den legger ikke til noen dager,
     * men er likevel en beslutning som skal vises.
     */
    fun historikk(): List<Vedtakslengdeendring> {
        val gjeldendePerBehandling = vurderinger
            .groupBy { it.vurdertIBehandling }
            .values
            .sortedBy { iBehandlingen -> iBehandlingen.maxOf { it.opprettet } }
            .map { iBehandlingen ->
                iBehandlingen.filter { it.vurdertManuelt }.maxByOrNull { it.opprettet }
                    ?: iBehandlingen.maxBy { it.opprettet }
            }

        return gjeldendePerBehandling.mapIndexed { index, vurdering ->
            Vedtakslengdeendring(
                vurdering = vurdering,
                forrigeSluttdato = gjeldendePerBehandling.getOrNull(index - 1)?.sluttdato
            )
        }
    }
}

/** En vurdering og sluttdatoen som gjaldt før den. [forrigeSluttdato] er null for den første vurderingen. */
data class Vedtakslengdeendring(
    val vurdering: VedtakslengdeVurdering,
    val forrigeSluttdato: LocalDate?,
) {
    val beholderSluttdato: Boolean get() = vurdering.sluttdato == forrigeSluttdato

    /** Dagene vurderingen la til, eller null hvis den ikke la til noen. Første vurdering gjelder fra [startdato]. */
    fun utvidelse(startdato: LocalDate): Periode? =
        Periode.orNull(forrigeSluttdato?.plusDays(1) ?: startdato, vurdering.sluttdato)
}

data class VedtakslengdeVurdering(
    val sluttdato: LocalDate,
    val utvidetMed: ÅrMedHverdager,
    val årsaker: List<VedtakslengdeÅrsak>,
    val vurdertAv: Bruker,
    val vurdertIBehandling: BehandlingId,
    val opprettet: Instant,
    val begrunnelse: String,
) {
    val vurdertManuelt: Boolean get() = !vurdertAutomatisk
    val vurdertAutomatisk: Boolean get() = vurdertAv.erSystembruker()
}

enum class VedtakslengdeÅrsak {
    AUTOMATISK, // TODO: Endre til faktisk årsak. Vanskelig å utlede denne slik steget er skrevet nå
    MAKS_ETT_ÅR,
    BRUKER_OVER_67,
    IKKE_MEDLEM,
    ORDINÆRKVOTE_BRUKT_OPP,
    BRUDD_PÅ_OPPHOLDSKRAV_STANS,
    IKKE_RETT_UNDER_STRAFFEGJENNOMFØRING,
    ANNEN_FULL_YTELSE;

    companion object {
        fun fraAvslagsårsak(avslagsårsak: Avslagsårsak): VedtakslengdeÅrsak? {
            return when (avslagsårsak) {
                Avslagsårsak.BRUKER_OVER_67 -> BRUKER_OVER_67
                Avslagsårsak.IKKE_MEDLEM -> IKKE_MEDLEM
                Avslagsårsak.ORDINÆRKVOTE_BRUKT_OPP -> ORDINÆRKVOTE_BRUKT_OPP
                Avslagsårsak.BRUDD_PÅ_OPPHOLDSKRAV_STANS -> BRUDD_PÅ_OPPHOLDSKRAV_STANS
                Avslagsårsak.IKKE_RETT_UNDER_STRAFFEGJENNOMFØRING -> IKKE_RETT_UNDER_STRAFFEGJENNOMFØRING
                Avslagsårsak.ANNEN_FULL_YTELSE -> ANNEN_FULL_YTELSE
                else -> null
            }
        }
    }
}