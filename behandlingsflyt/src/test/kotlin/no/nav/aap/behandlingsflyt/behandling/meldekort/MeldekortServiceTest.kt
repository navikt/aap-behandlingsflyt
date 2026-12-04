package no.nav.aap.behandlingsflyt.behandling.meldekort

import no.nav.aap.behandlingsflyt.behandling.underveis.Kvoter
import no.nav.aap.behandlingsflyt.behandling.underveis.UnderveisService
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.tomUnderveisInput
import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.meldeplikt.MeldepliktStatus
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.ArbeidsGradering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.arbeid.ArbeidIPeriode
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.arbeid.Meldekort
import no.nav.aap.behandlingsflyt.help.genererVilkårsresultat
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.FakeAnsattInfoGateway
import no.nav.aap.behandlingsflyt.test.FakeDokarkivGateway
import no.nav.aap.behandlingsflyt.test.FakeEnhetGateway
import no.nav.aap.behandlingsflyt.test.FakePdfGeneratorGateway
import no.nav.aap.behandlingsflyt.test.april
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryMeldekortRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryUnderveisRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVedtakRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.minimalGatewayProvider
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`0_PROSENT`
import no.nav.aap.komponenter.verdityper.TimerArbeid
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class MeldekortServiceTest {

    private val fixedClock = Clock.fixed(Instant.parse("2025-04-01T00:00:00Z"), ZoneId.systemDefault())

    private val meldeperiode = Periode(6 januar 2025, 19 januar 2025)

    private fun service() = MeldekortService(inMemoryRepositoryProvider, minimalGatewayProvider {
        register<FakeDokarkivGateway>()
        register<FakePdfGeneratorGateway>()
        register<FakeAnsattInfoGateway>()
        register<FakeEnhetGateway>()
    }, fixedClock)

    @Test
    fun `henter meldedato når sen innsending deler opp underveisperioden`() {
        val (sak, behandling) = settOpp()

        val rettighetsperiode = Periode(6 januar 2025, 2 februar 2025)
        val meldeperiode = Periode(20 januar 2025, 2 februar 2025)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vilkårsresultat = genererVilkårsresultat(rettighetsperiode),
            kvoter = Kvoter.create(ordinærkvote = 30, sykepengeerstatningkvote = 0),
            innsendingsTidspunkt = mapOf(30 januar 2025 to JournalpostId("sen-innsending"))
        )
        val underveisperioder = UnderveisService.tilUnderveisperioder(UnderveisService.vurderRegler(input))

        lagreUnderveis(behandling, underveisperioder)

        assertThat(underveisperioder.filter { it.meldePeriode == meldeperiode }.map { it.periode })
            .containsExactly(
                Periode(20 januar 2025, 29 januar 2025),
                Periode(30 januar 2025, 2 februar 2025)
            )

        val meldeperioder = service().hentMeldeperioderMedMeldekort(sak.saksnummer).meldeperioderMedMeldekort
        assertThat(meldeperioder.single { it.meldeperiode == meldeperiode }.meldedato).isEqualTo(30 januar 2025)
    }

    @Test
    fun `henter første meldedato fra begge segmenter når to meldekort gjelder samme meldeperiode`() {
        val (sak, behandling) = settOpp()

        val meldeperiode = Periode(20 januar 2025, 2 februar 2025)
        val rettighetsperiode = Periode(6 januar 2025, meldeperiode.tom)
        val førsteUke = Periode(20 januar 2025, 26 januar 2025)
        val andreUke = Periode(27 januar 2025, 2 februar 2025)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vilkårsresultat = genererVilkårsresultat(rettighetsperiode),
            kvoter = Kvoter.create(ordinærkvote = 20, sykepengeerstatningkvote = 0),
            meldekort = listOf(
                Meldekort(
                    journalpostId = JournalpostId("første"),
                    timerArbeidPerPeriode = setOf(ArbeidIPeriode(førsteUke, TimerArbeid(BigDecimal.ZERO))),
                    mottattTidspunkt = (23 januar 2025).atStartOfDay(),
                    opprettetTidspunkt = (23 januar 2025).atStartOfDay()
                ),
                Meldekort(
                    journalpostId = JournalpostId("andre"),
                    timerArbeidPerPeriode = setOf(ArbeidIPeriode(andreUke, TimerArbeid(BigDecimal("7")))),
                    mottattTidspunkt = (24 januar 2025).atStartOfDay(),
                    opprettetTidspunkt = (24 januar 2025).atStartOfDay()
                )
            ),
            innsendingsTidspunkt = mapOf(
                23 januar 2025 to JournalpostId("første"),
                24 januar 2025 to JournalpostId("andre")
            )
        )
        val underveisperioder = UnderveisService.tilUnderveisperioder(UnderveisService.vurderRegler(input))

        lagreUnderveis(behandling, underveisperioder)

        val segmenter = underveisperioder.filter { it.meldePeriode == meldeperiode }
        assertThat(segmenter.map { it.periode }).containsExactly(førsteUke, andreUke)
        assertThat(segmenter.map { it.meldedato }).containsExactly(23 januar 2025, 23 januar 2025)

        val meldeperioder = service().hentMeldeperioderMedMeldekort(sak.saksnummer).meldeperioderMedMeldekort
        assertThat(meldeperioder.single { it.meldeperiode == meldeperiode }.meldedato).isEqualTo(23 januar 2025)
    }

    @Test
    fun `henter meldedato når underveisperioden slutter før meldeperioden`() {
        val (sak, behandling) = settOpp()

        val rettighetsperiode = Periode(6 januar 2025, 12 februar 2025)
        val sisteMeldeperiode = Periode(3 februar 2025, 16 februar 2025)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vilkårsresultat = genererVilkårsresultat(rettighetsperiode),
            kvoter = Kvoter.create(ordinærkvote = 30, sykepengeerstatningkvote = 0),
            innsendingsTidspunkt = mapOf(4 februar 2025 to JournalpostId("innsending"))
        )
        val underveisperioder = UnderveisService.tilUnderveisperioder(UnderveisService.vurderRegler(input))

        lagreUnderveis(behandling, underveisperioder)

        assertThat(underveisperioder.filter { it.meldePeriode == sisteMeldeperiode }.map { it.periode })
            .containsExactly(Periode(3 februar 2025, 12 februar 2025))

        val meldeperioder = service().hentMeldeperioderMedMeldekort(sak.saksnummer).meldeperioderMedMeldekort
        assertThat(meldeperioder.single { it.meldeperiode == sisteMeldeperiode }.meldedato).isEqualTo(4 februar 2025)
    }

    @Test
    fun `avviser motstridende lagrede meldedatoer for samme meldeperiode`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(
            behandling, listOf(
                underveisperiode(
                    Utfall.OPPFYLT, Periode(6 januar 2025, 12 januar 2025), meldeperiode, 8 januar 2025
                ),
                underveisperiode(
                    Utfall.OPPFYLT, Periode(13 januar 2025, 19 januar 2025), meldeperiode, 9 januar 2025
                )
            )
        )

        assertThatThrownBy { service().hentMeldeperioderMedMeldekort(sak.saksnummer) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessage("[Utviklerfeil] Flere meldedatoer for samme meldeperiode")
    }

    @Test
    fun `kaster feil når underveisgrunnlag mangler`() {
        val (sak, _) = settOpp()

        val oppdaterMeldekort = oppdaterMeldekort(meldedato = 20 januar 2025, saksnummer = sak.saksnummer)

        assertThatThrownBy { service().oppdaterMeldekort(oppdaterMeldekort) }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("Fant ikke underveisgrunnlag for behandlingen")
    }

    @Test
    fun `kaster feil når meldedato er før sluttdato for meldeperioden`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        val oppdaterMeldekort = oppdaterMeldekort(meldedato = 18 januar 2025, saksnummer = sak.saksnummer)

        assertThatThrownBy { service().oppdaterMeldekort(oppdaterMeldekort) }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("må være etter sluttdatoen for meldeperioden")
    }

    @Test
    fun `kaster feil når meldedato er lik sluttdato for meldeperioden`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        val oppdaterMeldekort = oppdaterMeldekort(meldedato = meldeperiode.tom, saksnummer = sak.saksnummer)

        assertThatThrownBy { service().oppdaterMeldekort(oppdaterMeldekort) }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("må være etter sluttdatoen for meldeperioden")
    }

    @Test
    fun `kaster feil når meldeperioden ikke er gyldig for vedtaket`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        val ugyldigMeldeperiode = Periode(3 februar 2025, 16 februar 2025)
        val oppdaterMeldekort = oppdaterMeldekort(
            meldeperiode = ugyldigMeldeperiode,
            meldedato = 17 februar 2025,
            saksnummer = sak.saksnummer
        )

        assertThatThrownBy { service().oppdaterMeldekort(oppdaterMeldekort) }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("er ikke gyldig for vedtaket")
    }

    @Test
    fun `kaster feil når meldedato er før mottattdato for siste meldekort med timer`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        stubNyesteMeldekort(behandling.id, mottattTidspunkt = LocalDateTime.of(2025, 1, 25, 9, 0))

        val oppdaterMeldekort = oppdaterMeldekort(
            meldedato = 20 januar 2025,
            dager = setOf(DagDto(dato = 6 januar 2025, timerArbeidet = 5.0)),
            saksnummer = sak.saksnummer
        )

        assertThatThrownBy { service().oppdaterMeldekort(oppdaterMeldekort) }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("er før siste mottatte meldekort for perioden")
    }

    @Test
    fun `godtar meldedato før siste meldekort når det ikke registreres timer`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        stubNyesteMeldekort(behandling.id, mottattTidspunkt = LocalDateTime.of(2025, 1, 25, 9, 0))

        val oppdaterMeldekort = oppdaterMeldekort(
            meldedato = 20 januar 2025,
            dager = emptySet(),
            saksnummer = sak.saksnummer
        )

        val resultat = service().oppdaterMeldekort(oppdaterMeldekort)

        val journalpost = FakeDokarkivGateway.journalposter[resultat.journalpostId.identifikator.toLong()]
        assertThat(journalpost?.sak?.fagsakId).isEqualTo(sak.saksnummer.toString())
    }

    @Test
    fun `godtar meldedato lik mottattdato for siste meldekort med timer`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        stubNyesteMeldekort(behandling.id, mottattTidspunkt = LocalDateTime.of(2025, 1, 20, 9, 0))

        val oppdaterMeldekort = oppdaterMeldekort(
            meldedato = 20 januar 2025,
            dager = setOf(DagDto(dato = 6 januar 2025, timerArbeidet = 5.0)),
            saksnummer = sak.saksnummer
        )

        assertThatCode { service().oppdaterMeldekort(oppdaterMeldekort) }.doesNotThrowAnyException()
    }

    @Test
    fun `godtar gyldig meldekort og returnerer journalpostId`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        val oppdaterMeldekort = oppdaterMeldekort(
            meldedato = 20 januar 2025,
            dager = setOf(DagDto(dato = 6 januar 2025, timerArbeidet = 7.5)),
            saksnummer = sak.saksnummer
        )

        val resultat = service().oppdaterMeldekort(oppdaterMeldekort)

        val journalpost = FakeDokarkivGateway.journalposter[resultat.journalpostId.identifikator.toLong()]
        assertThat(journalpost?.sak?.fagsakId).isEqualTo(sak.saksnummer.toString())
    }

    @Test
    fun `registrer meldedato kaster feil når underveisgrunnlag mangler`() {
        val (sak, _) = settOpp()

        assertThatThrownBy {
            service().registrerMeldedato(
                registrerMeldedato(
                    20 januar 2025,
                    saksnummer = sak.saksnummer
                )
            )
        }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("Fant ikke underveisgrunnlag for behandlingen")
    }

    @Test
    fun `registrer meldedato kaster feil når virkningstidspunkt mangler`() {
        val (sak, behandling) = settOpp(virkningstidspunkt = null)

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        assertThatThrownBy {
            service().registrerMeldedato(
                registrerMeldedato(
                    20 januar 2025,
                    saksnummer = sak.saksnummer
                )
            )
        }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("virkningstidspunkt mangler")
    }

    @Test
    fun `registrer meldedato kaster feil når meldedato er før virkningstidspunkt`() {
        val (sak, behandling) = settOpp(virkningstidspunkt = 6 januar 2025)

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        assertThatThrownBy {
            service().registrerMeldedato(
                registrerMeldedato(
                    5 januar 2025,
                    saksnummer = sak.saksnummer
                )
            )
        }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("før virkningstidspunktet")
    }

    @Test
    fun `registrer meldedato godtar meldedato lik virkningstidspunkt og lik dagens dato`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        assertThatCode {
            service().registrerMeldedato(registrerMeldedato(6 januar 2025, sak.saksnummer))
        }.doesNotThrowAnyException()
        assertThatCode {
            service().registrerMeldedato(registrerMeldedato(1 april 2025, sak.saksnummer))
        }.doesNotThrowAnyException()
    }

    @Test
    fun `registrer meldedato kaster feil når meldedato er frem i tid`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        assertThatThrownBy {
            service().registrerMeldedato(registrerMeldedato(2 april 2025, sak.saksnummer))
        }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("kan ikke være frem i tid")
    }

    @Test
    fun `registrer meldedato journalfører uten meldeperiode og returnerer journalpostId`() {
        val (sak, behandling) = settOpp()

        lagreUnderveis(behandling, listOf(underveisperiode(Utfall.OPPFYLT, meldeperiode)))

        val resultat = service().registrerMeldedato(registrerMeldedato(20 januar 2025, sak.saksnummer))

        val journalpost = FakeDokarkivGateway.journalposter[resultat.journalpostId.identifikator.toLong()]
        assertThat(journalpost?.sak?.fagsakId).isEqualTo(sak.saksnummer.toString())
        assertThat(journalpost?.tittel).isEqualTo("Registrering av meldeplikt 20.01.2025")
    }

    private fun registrerMeldedato(meldedato: LocalDate, saksnummer: Saksnummer) = RegistrerMeldedato(
        saksnummer = saksnummer,
        meldedato = meldedato,
        begrunnelse = "Registrering av meldedato",
        bruker = Bruker("saksbehandler"),
    )

    private fun settOpp(
        vedtakstidspunkt: LocalDateTime = (6 januar 2025).atStartOfDay(),
        virkningstidspunkt: LocalDate? = 6 januar 2025
    ): Pair<Sak, Behandling> {
        val (sak, behandling) = opprettInMemorySakOgBehandling()
        InMemoryVedtakRepository.lagre(behandling.id, vedtakstidspunkt, virkningstidspunkt)

        return sak to behandling
    }

    private fun lagreUnderveis(
        behandling: Behandling, underveisperioder: List<Underveisperiode>
    ) = InMemoryUnderveisRepository.lagre(
        behandling.id,
        underveisperioder,
        object : Faktagrunnlag {})


    private fun stubNyesteMeldekort(behandlingId: BehandlingId, mottattTidspunkt: LocalDateTime) {
        val nyesteMeldekort = Meldekort(
            journalpostId = JournalpostId("eksisterende"),
            timerArbeidPerPeriode = setOf(ArbeidIPeriode(meldeperiode, TimerArbeid(BigDecimal.ZERO))),
            mottattTidspunkt = mottattTidspunkt,
            opprettetTidspunkt = mottattTidspunkt
        )
        InMemoryMeldekortRepository.lagre(behandlingId, setOf(nyesteMeldekort))
    }

    private fun oppdaterMeldekort(
        meldedato: LocalDate,
        meldeperiode: Periode = this.meldeperiode,
        dager: Set<DagDto> = emptySet(),
        saksnummer: Saksnummer
    ) = OppdaterMeldekort(
        saksnummer = saksnummer,
        meldeperiode = meldeperiode,
        meldedato = meldedato,
        begrunnelse = "Registrering av timer",
        dager = dager,
        bruker = Bruker("saksbehandler"),
    )

    private fun underveisperiode(
        utfall: Utfall,
        periode: Periode,
        meldePeriode: Periode = periode,
        meldedato: LocalDate? = null,
    ) = Underveisperiode(
        periode = periode,
        meldePeriode = meldePeriode,
        utfall = utfall,
        rettighetsType = RettighetsType.BISTANDSBEHOV,
        avslagsårsak = if (utfall == Utfall.IKKE_OPPFYLT) UnderveisÅrsak.IKKE_GRUNNLEGGENDE_RETT else null,
        grenseverdi = Prosent.`100_PROSENT`,
        arbeidsgradering = ArbeidsGradering(
            totaltAntallTimer = TimerArbeid(BigDecimal.ZERO),
            andelArbeid = `0_PROSENT`,
            fastsattArbeidsevne = Prosent.`100_PROSENT`,
            gradering = Prosent.`100_PROSENT`,
            opplysningerMottatt = null,
        ),
        trekk = Dagsatser(0),
        brukerAvKvoter = emptySet(),
        institusjonsoppholdReduksjon = `0_PROSENT`,
        meldepliktStatus = MeldepliktStatus.MELDT_SEG,
        meldepliktGradering = `0_PROSENT`,
        meldedato = meldedato,
    )
}
