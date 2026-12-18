package no.nav.aap.behandlingsflyt.kontrakt.statistikk

import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.AvklaringsbehovHendelseDto
import no.nav.aap.verdityper.dokument.JournalpostId
import no.nav.aap.verdityper.dokument.Kanal
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.*
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status as BehandlingsFlytBehandlingStatus
import no.nav.aap.behandlingsflyt.kontrakt.sak.Status as SakStatus


/**
 * Hendelse til statistikk-appen.
 *
 * @param saksnummer Saksnummer.
 * @param behandlingReferanse Behandlingsreferanse.
 * @param relatertBehandling Hvis behandlingen har oppsått med bakgrunn i en annen, skal den foregående behandlingen refereres til her. Dette er tolket som forrige behandling på samme sak.
 * @param relatertFagsystem Stort sett Kelvin, men om behandlingen har oppstått f.eks fra en klagebehandling i Kabal, skal dette refereres her.
 * @param mottattTid Dato for første søknad mottatt for behandlingen.
 * @param behandlingStatus Behandlingstatus. Ikke det samme som sakstatus.
 * @param identerForSak Identer på sak. Brukes for å filtrere kode 6-personer.
 * @param tidspunktSisteEndring Brukes i statistikk-appen for å utlede avsluttet-tid for automatiske behandlinger.
 * @param hendelsesTidspunkt Når denne hendelsen ble opprettet i Behandlingsflyt.
 * @param avsluttetBehandling Hvis behandlingen er avsluttet, skal denne inneholde data om ytelsen.
 */
public data class StoppetBehandling(
    val saksnummer: String,
    val sakStatus: SakStatus,
    val behandlingReferanse: UUID,
    val relatertBehandling: UUID? = null,
    val relatertFagsystem: String? = "KELVIN",
    val behandlingOpprettetTidspunkt: LocalDateTime,
    val mottattTid: LocalDateTime,
    val tidspunktSisteEndring: LocalDateTime? = null,
    val behandlingStatus: BehandlingsFlytBehandlingStatus,
    val behandlingType: TypeBehandling,
    val soknadsFormat: Kanal = Kanal.DIGITAL,
    val ident: String,
    val versjon: String,
    val vurderingsbehov: List<Vurderingsbehov>,
    val årsakTilOpprettelse: ÅrsakTilOpprettelse,
    val avklaringsbehov: List<AvklaringsbehovHendelseDto>,
    val hendelsesTidspunkt: LocalDateTime,
    val avsluttetBehandling: AvsluttetBehandlingDTO? = null,
    val identerForSak: List<String> = emptyList(),
    val opprettetAv: String? = null,
    val nyeMeldekort: List<MeldekortDTO> = emptyList(),
    val søknadIder: List<JournalpostId> = emptyList(),
) {
    init {
        require(ident.isNotEmpty())
        require(behandlingStatus == Status.AVSLUTTET || avsluttetBehandling == null)
        { "Om behandling er avsluttet, legg ved data om avsluttet behandling. Status er $behandlingStatus" }
        require(behandlingStatus != Status.AVSLUTTET || avsluttetBehandling != null)
        { "Om behandling ikke er avsluttet, ikke legg ved data om avsluttet behandling. Status er $behandlingStatus" }
    }
}


/**
 * Vurderingsbehov som eksponeres i statistikk-kontrakten.
 */
public enum class Vurderingsbehov {
    SØKNAD,
    VURDER_KRAV,
    AKTIVITETSMELDING,
    MELDEKORT,
    LEGEERKLÆRING,
    AVVIST_LEGEERKLÆRING,
    DIALOGMELDING,
    G_REGULERING,
    BARNETILLEGG_SATS_REGULERING,
    REVURDER_MEDLEMSKAP,
    REVURDER_YRKESSKADE,
    REVURDER_BEREGNING,         // Beregningstidspunkt
    REVURDER_LOVVALG,

    // Ikke i bruk
    REVURDER_SAMORDNING,
    REVURDER_STUDENT,
    KLAGE,
    LOVVALG_OG_MEDLEMSKAP,
    FORUTGAENDE_MEDLEMSKAP,
    SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND,
    BRUKER_TILBAKE_I_ARBEID,
    REVURDER_SYKEPENGEERSTATNING,
    BARNETILLEGG,
    INSTITUSJONSOPPHOLD,
    INSTITUSJONSOPPHOLD_SONING,
    INSTITUSJONSOPPHOLD_HELSEINSTITUSJON,
    SAMORDNING_OG_AVREGNING,
    REVURDER_INNTEKTSBORTFALL, // 11-4 2. ledd - inntektsbortfall
    REVURDER_SAMORDNING_ANDRE_FOLKETRYGDYTELSER,
    FERIE_I_SYKEPENGEPERIODE,
    REVURDER_SAMORDNING_UFØRE,
    REVURDER_SAMORDNING_ANDRE_STATLIGE_YTELSER,
    REVURDER_SAMORDNING_ARBEIDSGIVER,
    REVURDER_SAMORDNING_BARNEPENSJON,
    REVURDER_SAMORDNING_TJENESTEPENSJON,
    REFUSJONSKRAV,
    UTENLANDSOPPHOLD_FOR_SOKNADSTIDSPUNKT, // Utenlandsopphold før søknadstidspunkt
    VURDER_RETTIGHETSPERIODE, // Må ta stilling til rettighetsperioden
    SØKNAD_TRUKKET,
    REVURDERING_AVBRUTT,

    /**
     * Opprettes av [OpprettBehandlingFritakMeldepliktJobbUtfører](https://github.com/navikt/aap-behandlingsflyt/blob/main/behandlingsflyt/src/main/kotlin/no/nav/aap/meldeplikt/OpprettBehandlingFritakMeldepliktJobbUtfører.kt).
     */
    FRITAK_MELDEPLIKT,

    /**
     * For trigging av saksbehandler i frontend.
     */
    VURDER_FRITAK_MELDEPLIKT,
    FASTSETT_ARBEIDSEVNE,
    KLAGE_TRUKKET,
    REVURDER_MANUELL_INNTEKT,
    INNHENT_NYTT_INNTEKTSGRUNNLAG,

    /**
     * Hendelser fra klage andreinstans
     */
    MOTTATT_KABAL_HENDELSE,
    OPPFØLGINGSOPPGAVE,
    HELHETLIG_VURDERING,
    REVURDER_MELDEPLIKT_RIMELIG_GRUNN,
    AKTIVITETSPLIKT_11_7,
    AKTIVITETSPLIKT_11_9,
    OVERGANG_UFORE,
    OVERGANG_UFORE_AUTOMATISK_STANS,
    OVERGANG_ARBEID,
    DØDSFALL_BRUKER,
    DØDSFALL_BARN,
    OPPHOLDSKRAV,
    AVVIST_SOKNAD_OM_AAP_UNDER_OPPHOLD_I_UTLANDET,
    EFFEKTUER_AKTIVITETSPLIKT,
    EFFEKTUER_AKTIVITETSPLIKT_11_9,
    UTVID_VEDTAKSLENGDE,
    VEDTAKSLENGDE_MANUELT,
    MIGRER_RETTIGHETSPERIODE,
    REVURDER_SYKESTIPEND,
    ETABLERING_EGEN_VIRKSOMHET,
    AKTIVITETSPLIKTBEHANDLING_AVBRUTT,
    VURDER_ARBEIDSOPPTRAPPING,
    VURDER_AVSLAG_11_27,
    MIGRERING_FRA_ARENA,
    SØKNAD_UTENLANDSOPPHOLD;
}

/**
 * Eksponert versjon av [RettighetsType](https://github.com/navikt/aap-behandlingsflyt/blob/main/behandlingsflyt/src/main/kotlin/no/nav/aap/behandlingsflyt/faktagrunnlag/delvurdering/vilkårsresultat/RettighetsType.kt).
 *
 * @param hjemmel Hvilken paragraf
 */
public enum class RettighetsType(public val hjemmel: String) {
    BISTANDSBEHOV(hjemmel = "§ 11-6"),
    SYKEPENGEERSTATNING(hjemmel = "§ 11-13"),
    STUDENT(hjemmel = "§ 11-14"),
    ARBEIDSSØKER(hjemmel = "§ 11-17"),
    VURDERES_FOR_UFØRETRYGD(hjemmel = "§ 11-18"),
}

public data class MeldekortDTO(
    public val journalpostId: String,
    public val arbeidIPeriode: List<ArbeidIPeriode>,
)

public data class ArbeidIPeriode(
    val periodeFom: LocalDate,
    val periodeTom: LocalDate,
    val timerArbeidet: BigDecimal
)
