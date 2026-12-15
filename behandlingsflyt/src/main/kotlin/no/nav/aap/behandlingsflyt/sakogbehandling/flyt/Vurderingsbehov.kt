package no.nav.aap.behandlingsflyt.sakogbehandling.flyt

import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Vurderingsbehov as EksponertÅrsak

enum class Vurderingsbehov {
    MOTTATT_SØKNAD,
    VURDER_KRAV,
    HELHETLIG_VURDERING,
    MOTTATT_AKTIVITETSMELDING,
    MOTTATT_MELDEKORT,
    MOTTATT_LEGEERKLÆRING,
    MOTTATT_AVVIST_LEGEERKLÆRING,
    MOTTATT_DIALOGMELDING,
    MOTATT_KLAGE,
    SØKNAD_TRUKKET,
    REVURDERING_AVBRUTT,
    KLAGE_TRUKKET,
    REVURDER_MEDLEMSKAP,
    REVURDER_SAMORDNING,
    REVURDER_LOVVALG,           // Brukes ikke lenger, men kan ikke slettes. Bruk LOVVALG_OG_MEDLEMSKAP isteden.
    REVURDER_BEREGNING,         // Beregningstidspunkt
    REVURDER_YRKESSKADE,        // Yrkesskade
    REVURDER_STUDENT,
    REVURDER_INNTEKTSBORTFALL, // 11-4 2. ledd - inntektsbortfall
    REVURDER_MANUELL_INNTEKT,   // Manuell inntekt
    REVURDER_MELDEPLIKT_RIMELIG_GRUNN,
    REVURDER_SAMORDNING_ANDRE_FOLKETRYGDYTELSER,
    FERIE_I_SYKEPENGEPERIODE,
    REVURDER_SAMORDNING_UFØRE,
    REVURDER_SAMORDNING_ANDRE_STATLIGE_YTELSER,
    REVURDER_SAMORDNING_ARBEIDSGIVER,
    REVURDER_SAMORDNING_BARNEPENSJON,
    REVURDER_SAMORDNING_TJENESTEPENSJON,
    G_REGULERING,

    /**
     * Skal kjøre gjennom behandlinger uten å trigge avklaringsbehov og vilkårsvurderinger
     */
    UTVID_VEDTAKSLENGDE,
    VEDTAKSLENGDE_MANUELT,

    /**
     * Skal kjøre gjennom behandlinger uten å trigge avklaringsbehov
     */
    MIGRER_RETTIGHETSPERIODE,
    LOVVALG_OG_MEDLEMSKAP,
    FORUTGAENDE_MEDLEMSKAP,
    OPPHOLDSKRAV,
    AVVIST_SOKNAD_OM_AAP_UNDER_OPPHOLD_I_UTLANDET,
    SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND,
    BRUKER_TILBAKE_I_ARBEID,
    REVURDER_SYKEPENGEERSTATNING, // Sykdomstegene, men de som ligger på på NAY og ikke kontor
    BARNETILLEGG,
    INSTITUSJONSOPPHOLD,
    INSTITUSJONSOPPHOLD_HELSEINSTITUSJON,
    INSTITUSJONSOPPHOLD_SONING,
    SAMORDNING_OG_AVREGNING,
    REFUSJONSKRAV,
    UTENLANDSOPPHOLD_FOR_SOKNADSTIDSPUNKT,
    FASTSATT_PERIODE_PASSERT,

    /**
     * Blir trigget av [no.nav.aap.meldeplikt.OpprettBehandlingFritakMeldepliktJobbUtfører].
     */
    FRITAK_MELDEPLIKT,

    /**
     * For trigging av saksbehandler i frontend.
     */
    VURDER_FRITAK_MELDEPLIKT,
    FASTSETT_ARBEIDSEVNE,
    VURDER_RETTIGHETSPERIODE,
    MOTTATT_KABAL_HENDELSE,
    OPPFØLGINGSOPPGAVE,
    AKTIVITETSPLIKT_11_7,
    AKTIVITETSPLIKT_11_9,
    EFFEKTUER_AKTIVITETSPLIKT,
    EFFEKTUER_AKTIVITETSPLIKT_11_9,
    OVERGANG_UFORE,
    OVERGANG_UFORE_AUTOMATISK_STANS,
    OVERGANG_ARBEID,
    DØDSFALL_BRUKER,
    DØDSFALL_BARN,
    BARNETILLEGG_SATS_REGULERING,
    REVURDER_SYKESTIPEND,
    ETABLERING_EGEN_VIRKSOMHET,
    AKTIVITETSPLIKTBEHANDLING_AVBRUTT,
    VURDER_AVSLAG_11_27,
    VURDER_ARBEIDSOPPTRAPPING,
    MIGRERING_FRA_ARENA,
    SØKNAD_UTENLANDSOPPHOLD,
    INNHENT_NYTT_INNTEKTSGRUNNLAG,
    ;

    companion object {
        /**
         * Alle med funksjonell verdi, G-regulering holdes utenfor
         */
        fun alle(): List<Vurderingsbehov> {
            return Vurderingsbehov.entries.filter { it != G_REGULERING }.toList()
        }

        /**
         * Alle med funksjonell verdi
         */
        fun alleInklusivGRegulering(): List<Vurderingsbehov> {
            return Vurderingsbehov.entries.toList()
        }

        /**
         * Alle med funksjonell verdi - unntatt migrering
         */
        fun alleInklusivGReguleringUnntattMigrering(): List<Vurderingsbehov> {
            return Vurderingsbehov.entries.filter { it != MIGRERING_FRA_ARENA }.toList()
        }

        fun forAktivitetspliktbehandling(): List<Vurderingsbehov> {
            return listOf(
                AKTIVITETSPLIKT_11_7,
                AKTIVITETSPLIKT_11_9,
            )
        }
    }
}

fun EksponertÅrsak.tilVurderingsbehov() =
    when (this) {
        EksponertÅrsak.SØKNAD -> Vurderingsbehov.MOTTATT_SØKNAD
        EksponertÅrsak.AKTIVITETSMELDING -> Vurderingsbehov.MOTTATT_AKTIVITETSMELDING
        EksponertÅrsak.MELDEKORT -> Vurderingsbehov.MOTTATT_MELDEKORT
        EksponertÅrsak.LEGEERKLÆRING -> Vurderingsbehov.MOTTATT_LEGEERKLÆRING
        EksponertÅrsak.AVVIST_LEGEERKLÆRING -> Vurderingsbehov.MOTTATT_AVVIST_LEGEERKLÆRING
        EksponertÅrsak.DIALOGMELDING -> Vurderingsbehov.MOTTATT_DIALOGMELDING
        EksponertÅrsak.G_REGULERING -> Vurderingsbehov.G_REGULERING
        EksponertÅrsak.REVURDER_MEDLEMSKAP -> Vurderingsbehov.REVURDER_MEDLEMSKAP
        EksponertÅrsak.REVURDER_YRKESSKADE -> Vurderingsbehov.REVURDER_YRKESSKADE
        EksponertÅrsak.REVURDER_BEREGNING -> Vurderingsbehov.REVURDER_BEREGNING
        EksponertÅrsak.REVURDER_LOVVALG -> Vurderingsbehov.REVURDER_LOVVALG
        EksponertÅrsak.REVURDER_INNTEKTSBORTFALL -> Vurderingsbehov.REVURDER_INNTEKTSBORTFALL
        EksponertÅrsak.REVURDER_SAMORDNING -> Vurderingsbehov.REVURDER_SAMORDNING
        EksponertÅrsak.REVURDER_SAMORDNING_ANDRE_FOLKETRYGDYTELSER -> Vurderingsbehov.REVURDER_SAMORDNING_ANDRE_FOLKETRYGDYTELSER
        EksponertÅrsak.REVURDER_SAMORDNING_UFØRE -> Vurderingsbehov.REVURDER_SAMORDNING_UFØRE
        EksponertÅrsak.REVURDER_SAMORDNING_ANDRE_STATLIGE_YTELSER -> Vurderingsbehov.REVURDER_SAMORDNING_ANDRE_STATLIGE_YTELSER
        EksponertÅrsak.REVURDER_SAMORDNING_ARBEIDSGIVER -> Vurderingsbehov.REVURDER_SAMORDNING_ARBEIDSGIVER
        EksponertÅrsak.REVURDER_SAMORDNING_BARNEPENSJON -> Vurderingsbehov.REVURDER_SAMORDNING_BARNEPENSJON
        EksponertÅrsak.REVURDER_SAMORDNING_TJENESTEPENSJON -> Vurderingsbehov.REVURDER_SAMORDNING_TJENESTEPENSJON
        EksponertÅrsak.REVURDER_STUDENT -> Vurderingsbehov.REVURDER_STUDENT
        EksponertÅrsak.KLAGE -> Vurderingsbehov.MOTATT_KLAGE
        EksponertÅrsak.LOVVALG_OG_MEDLEMSKAP -> Vurderingsbehov.LOVVALG_OG_MEDLEMSKAP
        EksponertÅrsak.FORUTGAENDE_MEDLEMSKAP -> Vurderingsbehov.FORUTGAENDE_MEDLEMSKAP
        EksponertÅrsak.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND -> Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND
        EksponertÅrsak.REVURDER_SYKEPENGEERSTATNING -> Vurderingsbehov.REVURDER_SYKEPENGEERSTATNING
        EksponertÅrsak.BARNETILLEGG -> Vurderingsbehov.BARNETILLEGG
        EksponertÅrsak.INSTITUSJONSOPPHOLD -> Vurderingsbehov.INSTITUSJONSOPPHOLD
        EksponertÅrsak.SAMORDNING_OG_AVREGNING -> Vurderingsbehov.SAMORDNING_OG_AVREGNING
        EksponertÅrsak.REFUSJONSKRAV -> Vurderingsbehov.REFUSJONSKRAV
        EksponertÅrsak.UTENLANDSOPPHOLD_FOR_SOKNADSTIDSPUNKT -> Vurderingsbehov.UTENLANDSOPPHOLD_FOR_SOKNADSTIDSPUNKT
        EksponertÅrsak.VURDER_RETTIGHETSPERIODE -> Vurderingsbehov.VURDER_RETTIGHETSPERIODE
        EksponertÅrsak.SØKNAD_TRUKKET -> Vurderingsbehov.SØKNAD_TRUKKET
        EksponertÅrsak.REVURDERING_AVBRUTT -> Vurderingsbehov.REVURDERING_AVBRUTT
        EksponertÅrsak.FRITAK_MELDEPLIKT -> Vurderingsbehov.FRITAK_MELDEPLIKT
        EksponertÅrsak.VURDER_FRITAK_MELDEPLIKT -> Vurderingsbehov.VURDER_FRITAK_MELDEPLIKT
        EksponertÅrsak.KLAGE_TRUKKET -> Vurderingsbehov.KLAGE_TRUKKET
        EksponertÅrsak.REVURDER_MANUELL_INNTEKT -> Vurderingsbehov.REVURDER_MANUELL_INNTEKT
        EksponertÅrsak.MOTTATT_KABAL_HENDELSE -> Vurderingsbehov.MOTTATT_KABAL_HENDELSE
        EksponertÅrsak.OPPFØLGINGSOPPGAVE -> Vurderingsbehov.OPPFØLGINGSOPPGAVE
        EksponertÅrsak.HELHETLIG_VURDERING -> Vurderingsbehov.HELHETLIG_VURDERING
        EksponertÅrsak.REVURDER_MELDEPLIKT_RIMELIG_GRUNN -> Vurderingsbehov.REVURDER_MELDEPLIKT_RIMELIG_GRUNN
        EksponertÅrsak.AKTIVITETSPLIKT_11_7 -> Vurderingsbehov.AKTIVITETSPLIKT_11_7
        EksponertÅrsak.AKTIVITETSPLIKT_11_9 -> Vurderingsbehov.AKTIVITETSPLIKT_11_9
        EksponertÅrsak.EFFEKTUER_AKTIVITETSPLIKT -> Vurderingsbehov.EFFEKTUER_AKTIVITETSPLIKT
        EksponertÅrsak.EFFEKTUER_AKTIVITETSPLIKT_11_9 -> Vurderingsbehov.EFFEKTUER_AKTIVITETSPLIKT_11_9
        EksponertÅrsak.OPPHOLDSKRAV -> Vurderingsbehov.OPPHOLDSKRAV
        EksponertÅrsak.AVVIST_SOKNAD_OM_AAP_UNDER_OPPHOLD_I_UTLANDET -> Vurderingsbehov.AVVIST_SOKNAD_OM_AAP_UNDER_OPPHOLD_I_UTLANDET
        EksponertÅrsak.OVERGANG_UFORE -> Vurderingsbehov.OVERGANG_UFORE
        EksponertÅrsak.OVERGANG_UFORE_AUTOMATISK_STANS -> Vurderingsbehov.OVERGANG_UFORE_AUTOMATISK_STANS
        EksponertÅrsak.OVERGANG_ARBEID -> Vurderingsbehov.OVERGANG_ARBEID
        EksponertÅrsak.DØDSFALL_BRUKER -> Vurderingsbehov.DØDSFALL_BRUKER
        EksponertÅrsak.DØDSFALL_BARN -> Vurderingsbehov.DØDSFALL_BARN
        EksponertÅrsak.UTVID_VEDTAKSLENGDE -> Vurderingsbehov.UTVID_VEDTAKSLENGDE
        EksponertÅrsak.VEDTAKSLENGDE_MANUELT -> Vurderingsbehov.VEDTAKSLENGDE_MANUELT
        EksponertÅrsak.MIGRER_RETTIGHETSPERIODE -> Vurderingsbehov.MIGRER_RETTIGHETSPERIODE
        EksponertÅrsak.BARNETILLEGG_SATS_REGULERING -> Vurderingsbehov.BARNETILLEGG_SATS_REGULERING
        EksponertÅrsak.REVURDER_SYKESTIPEND -> Vurderingsbehov.REVURDER_SYKESTIPEND
        EksponertÅrsak.ETABLERING_EGEN_VIRKSOMHET -> Vurderingsbehov.ETABLERING_EGEN_VIRKSOMHET
        EksponertÅrsak.AKTIVITETSPLIKTBEHANDLING_AVBRUTT -> Vurderingsbehov.AKTIVITETSPLIKTBEHANDLING_AVBRUTT
        EksponertÅrsak.VURDER_KRAV -> Vurderingsbehov.VURDER_KRAV
        EksponertÅrsak.VURDER_AVSLAG_11_27 -> Vurderingsbehov.VURDER_AVSLAG_11_27
        EksponertÅrsak.FASTSETT_ARBEIDSEVNE -> Vurderingsbehov.FASTSETT_ARBEIDSEVNE
        EksponertÅrsak.VURDER_ARBEIDSOPPTRAPPING -> Vurderingsbehov.VURDER_ARBEIDSOPPTRAPPING
        EksponertÅrsak.INSTITUSJONSOPPHOLD_SONING -> Vurderingsbehov.INSTITUSJONSOPPHOLD_SONING
        EksponertÅrsak.BRUKER_TILBAKE_I_ARBEID -> Vurderingsbehov.BRUKER_TILBAKE_I_ARBEID
        EksponertÅrsak.INSTITUSJONSOPPHOLD_HELSEINSTITUSJON -> Vurderingsbehov.INSTITUSJONSOPPHOLD_HELSEINSTITUSJON
        EksponertÅrsak.FERIE_I_SYKEPENGEPERIODE -> Vurderingsbehov.FERIE_I_SYKEPENGEPERIODE
        EksponertÅrsak.MIGRERING_FRA_ARENA -> Vurderingsbehov.MIGRERING_FRA_ARENA
        EksponertÅrsak.SØKNAD_UTENLANDSOPPHOLD -> Vurderingsbehov.SØKNAD_UTENLANDSOPPHOLD
        EksponertÅrsak.INNHENT_NYTT_INNTEKTSGRUNNLAG -> Vurderingsbehov.INNHENT_NYTT_INNTEKTSGRUNNLAG
    }
