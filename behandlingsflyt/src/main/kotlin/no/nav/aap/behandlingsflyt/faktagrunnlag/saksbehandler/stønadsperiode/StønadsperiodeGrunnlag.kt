package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode

import com.fasterxml.jackson.annotation.JsonTypeInfo
import com.fasterxml.jackson.annotation.JsonTypeName
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.vilkårstyper
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.VurderingForKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.VurderingForKravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.somTidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid
import java.time.Instant
import java.time.LocalDate

data class StønadsperiodeGrunnlag(
    override val vurderinger: Set<StønadsperiodeVurdering>
) : VurderingForKravGrunnlag<StønadsperiodeVurdering> {
    /**
     * Stønadsperiodene som en tidslinje. Vurderinger for krav som ikke finnes i [kravGrunnlag] ("orphans") droppes.
     *
     * [kravGrunnlag] må derfor høre til samme behandling og samme tidspunkt som dette grunnlaget. Skal du
     * sammenligne mot et tidligere tidspunkt eller en tidligere behandling, bruk [StønadsperiodeTidslinjeService]
     * i stedet for å sette sammen grunnlagene selv.
     */
    override fun tilTidslinje(kravGrunnlag: KravGrunnlag): Tidslinje<StønadsperiodeVurdering> {
        val gjeldendeKravreferanser = kravGrunnlag.gjeldendeRelevanteKravInkludertMigrerteKrav().map { it.referanse }

        return gjeldendeVurderinger()
            .filter { stønadsperiodeVurdering -> stønadsperiodeVurdering.referanse in gjeldendeKravreferanser }
            .sortedBy { it.startDato }
            .somTidslinje { Periode(it.startDato, Tid.MAKS) }
    }

    fun gjeldendeVurderingerForGjeldendeKrav(kravGrunnlag: KravGrunnlag) =
        this.tilTidslinje(kravGrunnlag).segmenter().map { it.verdi }

    /** Grunnlaget slik det så ut da [tidspunkt] var, med bare vurderinger opprettet til og med [tidspunkt]. */
    fun vedTidspunkt(tidspunkt: Instant): StønadsperiodeGrunnlag {
        return StønadsperiodeGrunnlag(vurderinger.filter { it.opprettet <= tidspunkt }.toSet())
    }
}

data class StønadsperiodeVurdering(
    override val referanse: Kravreferanse,
    override val opprettet: Instant,
    override val vurdertIBehandling: BehandlingId,
    override val vurdertAv: Bruker,

    val begrunnelse: String,
    val harHattOrdinærSiste52Uker: Boolean,
    val harGjenværendeKvote: Boolean,
    val relevantKravType: RelevantKravType,
    val startDato: LocalDate,
    /**
     * Utfallet av kant-i-kant-vurderingen. Null når Arena ikke er aktuelt: manuell vurdering, migrert sak
     * og vurderinger lagret før feltet fantes.
     */
    val kantIKant: KantIKantMedArena? = null,
) : VurderingForKrav {
    /**
     * Kravet dekker overgangen fra tilstøtende Arena-sak. Startdatoen er den seneste av dagen etter maksdato
     * og kravets mulig rett fra, slik at kant i kant ikke tilbakedaterer kravet. Se [KantIKantUtfall].
     */
    val erKantIKantMedArena: Boolean get() = kantIKant?.erKantIKant == true

    init {
        /// harGjenværendeKvote | harHattOrdinærSiste52Uker
        /// true                                | true                                              | GJENINNTREKDEN/GJENOPPTAK
        /// true                                | false                                             | NY_STØNADSPERIODE
        /// false                                | true                                             | NY_STØNADSPERIODE
        /// false                                | false                                             | NY_STØNADSPERIODE


        when (relevantKravType) {
            RelevantKravType.NY_STØNADSPERIODE -> require(
                !(harGjenværendeKvote && harHattOrdinærSiste52Uker)
            )

            is RelevantKravType.GJENOPPTAK_ETTER_STANS,
            RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR -> require(
                harGjenværendeKvote && harHattOrdinærSiste52Uker
            )

            RelevantKravType.MIGRERT_STØNADSPERIODE, RelevantKravType.AVSLAG -> {}
        }
    }
}

enum class RelevantKravTypeNavn {
    GJENOPPTAK_ETTER_STANS,
    GJENINNTREDEN_ETTER_OPPHØR,
    NY_STØNADSPERIODE,
    AVSLAG,
    MIGRERT_STØNADSPERIODE,
}

@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type",
    visible = true,
)
sealed interface RelevantKravType {
    val type: RelevantKravTypeNavn

    /**
     * Må en ikke-periodisert vurdering av [definisjon] gjøres på nytt når dette kravet kommer inn?
     *
     * Ny og migrert stønadsperiode krever det alltid. Gjeninntreden krever det, med unntak av definisjoner
     * som ikke må revurderes etter opphør ([Definisjon.måRevurderesEtterOpphør]). Gjenopptak krever det bare når
     * stansen var på vilkåret [definisjon] vurderer ([GJENOPPTAK_ETTER_STANS.stansetPå]).
     */
    fun kreverNyVurdering(definisjon: Definisjon): Boolean {
        return when (this) {
            NY_STØNADSPERIODE, MIGRERT_STØNADSPERIODE -> true
            GJENINNTREDEN_ETTER_OPPHØR -> definisjon.måRevurderesEtterOpphør
            is GJENOPPTAK_ETTER_STANS -> stansetPå(definisjon)
            AVSLAG -> throw NotImplementedError("AVSLAG er ikke i bruk som stønadsperiode ennå")
        }
    }

    @JsonTypeName("GJENOPPTAK_ETTER_STANS")
    data class GJENOPPTAK_ETTER_STANS(
        val gjennopptakEtter: List<Avslagsårsak>,
    ) : RelevantKravType {
        override val type = RelevantKravTypeNavn.GJENOPPTAK_ETTER_STANS

        /** Var det vilkåret [definisjon] vurderer som stanset ytelsen? Definisjoner uten vilkår gir alltid usann. */
        fun stansetPå(definisjon: Definisjon): Boolean {
            val stansensVilkår = gjennopptakEtter.flatMap { it.vilkårstyper }.map { it.kontraktversjon }.toSet()
            return definisjon.vurdererVilkår?.let { it in stansensVilkår } ?: false
        }
    }

    @JsonTypeName("GJENINNTREDEN_ETTER_OPPHØR")
    data object GJENINNTREDEN_ETTER_OPPHØR : RelevantKravType {
        override val type = RelevantKravTypeNavn.GJENINNTREDEN_ETTER_OPPHØR
    }

    @JsonTypeName("NY_STØNADSPERIODE")
    data object NY_STØNADSPERIODE : RelevantKravType {
        override val type = RelevantKravTypeNavn.NY_STØNADSPERIODE
    }

    @JsonTypeName("MIGRERT_STØNADSPERIODE")
    data object MIGRERT_STØNADSPERIODE : RelevantKravType {
        override val type = RelevantKravTypeNavn.MIGRERT_STØNADSPERIODE
    }

    @JsonTypeName("AVSLAG")
    data object AVSLAG : RelevantKravType {
        override val type = RelevantKravTypeNavn.AVSLAG
    }
}

