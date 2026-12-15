package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav

import no.nav.aap.behandlingsflyt.behandling.underveis.KvoteService
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.krav.KravOgAvslag11_27
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Regler for manuell kravvurdering. Forkortelsene K1–K7 og A1–A2 brukes i KDoc, tester og kommentarer.
 *
 * | Regel | Innhold                                                                                      | Metode                                  |
 * |-------|----------------------------------------------------------------------------------------------|-----------------------------------------|
 * | K1    | Minst ett gjeldende relevant krav når saken har søknader                                     | [validerRelevanteKrav]                  |
 * | K2    | Søknaden med tidligst dato er et relevant krav, ikke en tilleggsopplysning                   | [validerTidligsteSøknadErRelevantKrav]  |
 * | K3    | To relevante krav kan ikke ha samme søknadsdato                                              | [validerUlikSøknadsdato]                |
 * | K4    | Krav krysser ikke hverandre: tidligere søknadsdato gir tidligere `muligRettFra`              | [validerKravKrysserIkke]                |
 * | K5    | `muligRettFra` er aldri senere enn søknadsdato                                               | [validerRelevantKrav]                   |
 * | K6    | Migrert krav og søknadskrav gjelder ikke samtidig                                            | [validerIkkeBådeMigrertKravOgSøknadKrav]|
 * | K7    | Endret søknadsdato (§ 22-13 femte ledd) er strengt før mottatt dato                          | [validerRelevantKrav]                   |
 * | A1    | Maks ett relevant krav uten avslag etter § 11-27                                             | [validerAvslag11_27MotKrav]             |
 * | A2    | Et slikt krav er kravet med senest søknadsdato                                               | [validerAvslag11_27MotKrav]             |
 *
 * K2–K4 gjelder ikke saker med migrert krav.
 * Kravløseren sjekker ikke antall ikke-avslåtte krav (A1–A2): det gjøres i steget for § 11-27.
 */
object KravValidering {
    fun erKravVurderingTilstrekkeligVurdert(
        søknaderIBehandling: Set<MottattDokument>,
        kravVurderinger: Set<KravVurdering>
    ): Boolean {
        val erAlleSøknaderIBehandlingVurdert =
            søknaderIBehandling.all { søknad -> kravVurderinger.any { it.forJournalpostId(søknad.referanse.asJournalpostId) } }

        return erAlleSøknaderIBehandlingVurdert
    }

    /**
     * K5: `muligRettFra` er aldri senere enn søknadsdato.
     * K7: Søknadsdato endret etter § 22-13 femte ledd er strengt før mottatt dato. Gjelder bare når søknaden finnes.
     * Sjekker også at søknadsdato stemmer med mottatt dato når årsaken er [SøknadsdatoÅrsak.SøknadMottatt].
     */
    fun validerRelevantKrav(
        vurdering: RelevantSøknadKrav,
        søknadForVurdering: MottattDokument?
    ) {
        if (søknadForVurdering != null) {
            val mottattDato = søknadForVurdering.mottattTidspunkt.toLocalDate()
            val søknadsdato = vurdering.søknadsdato
            when (søknadsdato.årsak) {
                SøknadsdatoÅrsak.SøknadMottatt -> if (mottattDato != søknadsdato.dato) {
                    throw UgyldigForespørselException("Datoen er ulik datoen søknaden ble mottatt.")
                }

                SøknadsdatoÅrsak.BrukerHarSøktTidligere, SøknadsdatoÅrsak.FeilregistrertSøknadsdato -> if (!søknadsdato.dato.isBefore(
                        mottattDato
                    )
                ) {
                    throw UgyldigForespørselException(
                        "Søknadsdatoen ved § 22-13 5. ledd må være før datoen journalposten ble mottatt (${mottattDato.norsk()})."
                    )
                }
            }
        }
        val overstyrMuligRettFra = vurdering.overstyrMuligRettFra
        if (overstyrMuligRettFra != null && overstyrMuligRettFra.dato > vurdering.søknadsdato.dato) {
            throw UgyldigForespørselException("Med rett fra annen dato enn søknadsdato må den nye rettighetsdatoen være tidligere enn søknadsdatoen.")
        }
    }

    fun validerMigrertKrav(vurdering: RelevantMigrertKrav) {
        if (vurdering.muligRettFra.isAfter(LocalDate.now())) {
            throw UgyldigForespørselException("migreringstidspunkt kan ikke være satt frem i tid.")
        }

        if (vurdering.muligRettFra.dayOfWeek != DayOfWeek.MONDAY) {
            throw UgyldigForespørselException("migreringstidspunkt for migrert krav må være en mandag.")
        }

        if (!vurdering.muligRettFra.isAfter(vurdering.virkningstidspunktArena)) {
            throw UgyldigForespørselException("migreringstidspunkt for migrert krav må være etter virkningstidspunktArena.")
        }

        val maksKvote = KvoteService.standardKvoter.ordinærkvote.asInt
        if (vurdering.resterendeKvoteOrdinær <= 0 || vurdering.resterendeKvoteOrdinær > maksKvote) {
            throw UgyldigForespørselException("resterende kvote for migrert krav må være høyere enn 0 og maks $maksKvote.")
        }

        // TODO: Midlertidig fordi vi kun støtter å migrere 1 type kvote enn så lenge
        if (vurdering.rettighetstype != MigrertRettighetstype.ORDINÆR) {
            throw UgyldigForespørselException("Kelvin støtter kun å migrere rettighetstype ORDINÆR.")
        }
    }

    /**
     * Regler for relevante krav som gjelder alle saker med manuell kravvurdering (K1–K4, se [KravValidering]).
     *
     * K1: Saken må ha minst ett relevant krav når den har søknader eller vurderinger.
     *
     * [gjeldendeVurderinger] er kravvurderingene slik de blir etter lagring, både nye og vedtatte.
     * [søknaderISak] er alle søknader i saken. K2–K4 gjelder ikke saker med migrert krav: der er alle søknader
     * tilleggsopplysninger til det migrerte kravet.
     */
    fun validerRelevanteKrav(søknaderISak: Set<MottattDokument>, gjeldendeVurderinger: Set<KravVurdering>) {
        val relevanteKrav = gjeldendeVurderinger.filterIsInstance<RelevantKrav>()
        if (relevanteKrav.isEmpty() && (søknaderISak.isNotEmpty() || gjeldendeVurderinger.isNotEmpty())) {
            throw UgyldigForespørselException("Saken må ha minst ett relevant krav.")
        }
        if (relevanteKrav.any { it is RelevantMigrertKrav }) {
            return
        }

        val søknadskrav = relevanteKrav.filterIsInstance<RelevantSøknadKrav>().sortedBy { it.søknadsdato.dato }
        validerTidligsteSøknadErRelevantKrav(søknaderISak, gjeldendeVurderinger)
        validerUlikSøknadsdato(søknadskrav)
        validerKravKrysserIkke(søknadskrav)
    }

    /**
     * K2: Søknaden med tidligst dato må være et relevant krav. Datoen er kravets søknadsdato for relevante krav,
     * slik at et krav med søknadsdato endret etter § 22-13 femte ledd kan ligge først, og mottatt dato ellers.
     * Et tidligere [RelevantKrav.muligRettFra] etter sjuende ledd endrer ikke rekkefølgen.
     */
    private fun validerTidligsteSøknadErRelevantKrav(
        søknaderISak: Set<MottattDokument>,
        gjeldendeVurderinger: Set<KravVurdering>,
    ) {
        val søknaderMedDato = søknaderISak.mapNotNull { søknad ->
            val vurdering = gjeldendeVurderinger
                .filter { it.forJournalpostId(søknad.referanse.asJournalpostId) }
                .maxByOrNull { it.opprettet }
                ?: return@mapNotNull null
            val dato = when (vurdering) {
                is RelevantSøknadKrav -> vurdering.søknadsdato.dato
                else -> søknad.mottattTidspunkt.toLocalDate()
            }
            vurdering to dato
        }
        val tidligsteDato = søknaderMedDato.minOfOrNull { (_, dato) -> dato } ?: return
        val tidligsteSøknader = søknaderMedDato.filter { (_, dato) -> dato == tidligsteDato }

        if (tidligsteSøknader.none { (vurdering, _) -> vurdering is RelevantSøknadKrav }) {
            throw UgyldigForespørselException("Søknaden med tidligst søknadsdato kan ikke være en tilleggsopplysning.")
        }
    }

    /** K3: To relevante krav kan ikke ha samme søknadsdato. */
    private fun validerUlikSøknadsdato(søknadskravSortert: List<RelevantSøknadKrav>) {
        søknadskravSortert.zipWithNext().forEach { (forrige, neste) ->
            if (forrige.søknadsdato.dato == neste.søknadsdato.dato) {
                throw UgyldigForespørselException(
                    "To relevante krav kan ikke ha samme søknadsdato (${forrige.søknadsdato.dato.norsk()})."
                )
            }
        }
    }

    /**
     * K4: Krav kan ikke krysse hverandre. Har A tidligere søknadsdato enn B, må A også ha tidligere mulig rett fra.
     * Det krever ikke lik vurdering etter § 22-13 sjuende ledd for alle krav, bare at et krav ikke legger seg foran
     * et krav med tidligere søknadsdato.
     */
    private fun validerKravKrysserIkke(søknadskravSortert: List<RelevantSøknadKrav>) {
        søknadskravSortert.zipWithNext().forEach { (forrige, neste) ->
            if (!neste.muligRettFra.isAfter(forrige.muligRettFra)) {
                throw UgyldigForespørselException(
                    "Rett fra-datoen for kravet med søknadsdato ${neste.søknadsdato.dato.norsk()} kan ikke være " +
                            "før eller lik rett fra-datoen for kravet med søknadsdato " +
                            "${forrige.søknadsdato.dato.norsk()}. Vurder sjuende ledd likt for begge kravene, " +
                            "eller ikke for noen av dem."
                )
            }
        }
    }

    /**
     * A1–A2: Saken kan ha høyst ett relevant krav uten avslag etter § 11-27, og det må være kravet med senest
     * søknadsdato. Kravsteget tillater flere ikke avslåtte krav, så regelen håndheves i steget for § 11-27.
     */
    fun validerAvslag11_27MotKrav(kravOgAvslag: KravOgAvslag11_27) {
        val kravSomMåAvslås = kravOgAvslag.kravSomMåAvslås()
        if (kravSomMåAvslås.isNotEmpty()) {
            val datoer = kravSomMåAvslås.joinToString(", ") { it.søknadsdato.dato.norsk() }
            throw UgyldigForespørselException(
                "Saken kan bare ha ett krav uten avslag etter § 11-27, og det må være kravet med senest " +
                        "søknadsdato. Krav med søknadsdato $datoer må avslås etter § 11-27."
            )
        }
    }

    /**
     * Har et avslag etter § 11-27 blitt foreldreløst fordi kravet er byttet ut, må det nye kravet vurderes. Ellers
     * forsvinner avslaget uten at noen har tatt stilling til det nye kravet.
     */
    fun validerNyeKravVurdertEtterEndredeKrav(
        før: KravOgAvslag11_27,
        etter: KravOgAvslag11_27,
        behandlingId: BehandlingId,
    ) {
        val kravSomMåVurderes = før.nyeKravSomMåVurderesFordiKravErByttetUt(behandlingId, etter)
        if (kravSomMåVurderes.isNotEmpty()) {
            val datoer = kravSomMåVurderes.joinToString(", ") { it.søknadsdato.dato.norsk() }
            throw UgyldigForespørselException(
                "Kravene er endret etter at § 11-27 ble vurdert. Krav med søknadsdato $datoer må vurderes etter " +
                        "§ 11-27."
            )
        }
    }

    private val norskDatoformat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private fun LocalDate.norsk(): String = format(norskDatoformat)

    /**
     * K6: Migrert krav og søknadskrav kan ikke gjelde samtidig.
     *
     * Vi kan ikke ha både et søknadskrav og et migrert krav som er gjeldende samtidig. Her må det nok gjøres noen
     * endringer på sikt når vi skal støtte flere krav, men noe validering gir nok fortsatt mening å ha. Fordi
     * normal-situasjonen vil da være at et krav overtar/erstatter det migrerte kravet. Eksempelvis fordi man har
     * gått 3 år på AAP og har søkt på nytt. Basert på 11-12 vurderingen kan man da ende med et nytt krav.
     *
     * Det er derfor viktig at vi passer på å oppdatere valideringen her for å støtte disse overgangene.
     */
    fun validerIkkeBådeMigrertKravOgSøknadKrav(gjeldendeRelevanteKrav: Collection<RelevantKrav>) {
        val harMigrertKrav = gjeldendeRelevanteKrav.any { it is RelevantMigrertKrav }
        val harSøknadKrav = gjeldendeRelevanteKrav.any { it is RelevantSøknadKrav }
        if (harMigrertKrav && harSøknadKrav) {
            throw UgyldigForespørselException(
                "En behandling kan ikke ha både migrert krav og relevant krav fra søknad. " +
                        "Søknader i en migrert sak skal vurderes som tilleggsopplysning."
            )
        }
    }
}