package no.nav.aap.behandlingsflyt.behandling.krav

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Klage
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.MigrertRettighetstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.TrukketSøknad
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.krav.KravOgAvslag11_27
import no.nav.aap.verdityper.dokument.JournalpostId
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class KravGrunnlagDto(
    val harTilgangTilÅSaksbehandle: Boolean,
    val nyeVurderinger: List<KravVurderingDto>,
    val vedtatteVurderinger: List<KravVurderingDto>,
    val gjeldendeVurderinger: List<KravVurderingDto>,
    val søknaderUtenKravvurdering: List<SøknadUtenKravDto>,
    val søknader: List<SøknadUtenKravDto>,
    /** Sann når saken har mer enn ett krav uten avslag etter § 11-27. Behandlingen stopper da i 11-27-steget. */
    val harFlereIkkeAvslåtteKrav: Boolean,
)

sealed interface KravVurderingDto {
    val referanse: UUID
    val type: KravType
    val journalpostId: JournalpostId?
    val vurdertAv: Bruker
    val begrunnelse: String
    val vurdertIBehandling: BehandlingId
    val opprettet: Instant
}

data class RelevantKravDto(
    override val referanse: UUID,
    override val journalpostId: JournalpostId,
    override val vurdertAv: Bruker,
    override val begrunnelse: String,
    override val vurdertIBehandling: BehandlingId,
    override val opprettet: Instant,

    val søknadsdato: Søknadsdato,
    val overstyrMuligRettFra: OverstyrMuligRettFra?,
    val muligRettFra: LocalDate,
    val harAvslag11_27: Boolean,
) : KravVurderingDto {
    override val type: KravType = KravType.RELEVANT_KRAV
}

data class TrukketSøknadDto(
    override val referanse: UUID,
    override val journalpostId: JournalpostId,
    override val vurdertAv: Bruker,
    override val begrunnelse: String,
    override val vurdertIBehandling: BehandlingId,
    override val opprettet: Instant,
) : KravVurderingDto {
    override val type: KravType = KravType.TRUKKET_SØKNAD
}

data class KlageDto(
    override val referanse: UUID,
    override val journalpostId: JournalpostId,
    override val vurdertAv: Bruker,
    override val begrunnelse: String,
    override val vurdertIBehandling: BehandlingId,
    override val opprettet: Instant,
) : KravVurderingDto {
    override val type: KravType = KravType.KLAGE

}

data class TilleggsopplysningDto(
    override val referanse: UUID,
    override val journalpostId: JournalpostId,
    override val vurdertAv: Bruker,
    override val begrunnelse: String,
    override val vurdertIBehandling: BehandlingId,
    override val opprettet: Instant,
) : KravVurderingDto {
    override val type: KravType = KravType.TILLEGGSOPPLYSNING
}

data class MigrertKravDto(
    override val referanse: UUID,
    override val vurdertAv: Bruker,
    override val begrunnelse: String,
    override val vurdertIBehandling: BehandlingId,
    override val opprettet: Instant,

    val virkningstidspunktArena: LocalDate,
    val muligRettFra: LocalDate,
    val arenaSaksnummer: String,
    val rettighetstype: MigrertRettighetstype,
    val resterendeKvoteOrdinær: Int,
) : KravVurderingDto {
    override val type: KravType = KravType.MIGRERT_KRAV
    override val journalpostId: JournalpostId? = null
}

fun KravVurdering.somDto(kravOgAvslag: KravOgAvslag11_27): KravVurderingDto = when (this) {
    is RelevantSøknadKrav -> RelevantKravDto(
        referanse = this.referanse.verdi,
        journalpostId = this.journalpostId,
        vurdertAv = this.vurdertAv,
        begrunnelse = this.begrunnelse,
        vurdertIBehandling = this.vurdertIBehandling,
        opprettet = this.opprettet,
        søknadsdato = this.søknadsdato,
        overstyrMuligRettFra = this.overstyrMuligRettFra,
        muligRettFra = this.muligRettFra,
        harAvslag11_27 = kravOgAvslag.harAvslag11_27(this),
    )

    is TrukketSøknad -> TrukketSøknadDto(
        referanse = this.referanse.verdi,
        journalpostId = this.journalpostId,
        vurdertAv = this.vurdertAv,
        begrunnelse = this.begrunnelse,
        vurdertIBehandling = this.vurdertIBehandling,
        opprettet = this.opprettet,
    )
    
    is Klage -> KlageDto(
        referanse = this.referanse.verdi,
        journalpostId = this.journalpostId,
        vurdertAv = this.vurdertAv,
        begrunnelse = this.begrunnelse,
        vurdertIBehandling = this.vurdertIBehandling,
        opprettet = this.opprettet,
    )

    is Tilleggsopplysning -> TilleggsopplysningDto(
        referanse = this.referanse.verdi,
        journalpostId = this.journalpostId,
        vurdertAv = this.vurdertAv,
        begrunnelse = this.begrunnelse,
        vurdertIBehandling = this.vurdertIBehandling,
        opprettet = this.opprettet,
    )

    is RelevantMigrertKrav -> MigrertKravDto(
        referanse = this.referanse.verdi,
        vurdertAv = this.vurdertAv,
        begrunnelse = this.begrunnelse,
        vurdertIBehandling = this.vurdertIBehandling,
        opprettet = this.opprettet,
        virkningstidspunktArena = this.virkningstidspunktArena,
        muligRettFra = this.muligRettFra,
        arenaSaksnummer = this.arenaSaksnummer,
        rettighetstype = this.rettighetstype,
        resterendeKvoteOrdinær = this.resterendeKvoteOrdinær,
    )
}