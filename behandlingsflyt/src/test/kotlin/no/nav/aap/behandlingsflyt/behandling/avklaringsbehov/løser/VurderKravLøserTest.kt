package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.VurderKravLøsning
import no.nav.aap.behandlingsflyt.behandling.underveis.KvoteService
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KlageKravLøsningDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.MigrertRettighetstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.MigrertKravLøsningDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantKravLøsningDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFraÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.TilleggsopplysningKravLøsningDto
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekst
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryMottattDokumentRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySakRepository
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.verdityper.dokument.JournalpostId
import no.nav.aap.verdityper.dokument.Kanal
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Instant
import kotlin.random.Random

class VurderKravLøserTest {

    private val løser = VurderKravLøser(
        InMemoryKravRepository,
        InMemoryMottattDokumentRepository,
        SakService(InMemorySakRepository, InMemoryBehandlingRepository),
    )

    @Test
    fun `skal feile hvis søknadsdato er ulik dato for mottatt søknad i samme behandling`() {
        val sakId = SakId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sakId, journalpostId = "1112223", mottattTidspunkt = (15 januar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                RelevantKravLøsningDto(
                    journalpostId = JournalpostId("1112223"),
                    begrunnelse = "test",
                    søknadsdato = Søknadsdato(16 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, begrunnelse = "Test"),
                    overstyrMuligRettFra = null,
                )
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sakId, behandlingId), løsning)
        }
    }

    @Test
    fun `skal feile hvis søknadsdato er ulik dato for mottatt søknad i samme sak`() {
        val sakId = SakId(Random.nextLong())
        val gammelBehandlingId = BehandlingId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())

        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(gammelBehandlingId, sakId, journalpostId = "111122224", mottattTidspunkt = (10 januar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                RelevantKravLøsningDto(
                    journalpostId = JournalpostId("111122224"),
                    begrunnelse = "Ny søknad",
                    søknadsdato = Søknadsdato(15 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, begrunnelse = "Test"),
                    overstyrMuligRettFra = null,
                )
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sakId, behandlingId), løsning)
        }
    }


    @Test
    fun `skal feile hvis mulig rett fra dato er etter søknadsdato`() {
        val sakId = SakId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sakId, journalpostId = "1112223", mottattTidspunkt = (15 januar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                RelevantKravLøsningDto(
                    journalpostId = JournalpostId("1112223"),
                    begrunnelse = "test",
                    søknadsdato = Søknadsdato(15 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, begrunnelse = "Test"),
                    overstyrMuligRettFra = OverstyrMuligRettFra(
                        20 januar 2026,
                        OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere,
                        begrunnelse = "Overstyrt"
                    ),
                )
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sakId, behandlingId), løsning)
        }
    }

    @Test
    fun `skal feile for kravtyper som ikke er implementert`() {
        val sakId = SakId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sakId, journalpostId = "1112223")
        )

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                KlageKravLøsningDto(
                    journalpostId = JournalpostId("1112223"),
                    begrunnelse = "test",
                )
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sakId, behandlingId), løsning)
        }
    }

    @Test
    fun `skal mappe nytt krav`() {
        val sakId = SakId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sakId, journalpostId = "1112223", mottattTidspunkt = (15 januar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                RelevantKravLøsningDto(
                    journalpostId = JournalpostId("1112223"),
                    begrunnelse = "Gyldig krav",
                    søknadsdato = Søknadsdato(15 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, begrunnelse = "Test"),
                    overstyrMuligRettFra = null,
                )
            )
        )

        val resultat = løser.løs(kontekst(sakId, behandlingId), løsning)

        val lagretVurdering = InMemoryKravRepository.hentHvisEksisterer(behandlingId)!!.vurderinger.single() as RelevantSøknadKrav
        assertThat(lagretVurdering.journalpostId).isEqualTo(JournalpostId("1112223"))
        assertThat(lagretVurdering.søknadsdato.dato).isEqualTo(15 januar 2026)
        assertThat(lagretVurdering.begrunnelse).isEqualTo("Gyldig krav")
        assertThat(resultat.begrunnelse).isEqualTo("Fullført")
    }
    
    @Test
    fun `skal ikke overstyre rettighetsperiode når krav ikke er migrert`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, journalpostId = "1112223", mottattTidspunkt = (15 januar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                RelevantKravLøsningDto(
                    journalpostId = JournalpostId("1112223"),
                    begrunnelse = "Gyldig krav",
                    søknadsdato = Søknadsdato(15 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, begrunnelse = "Test"),
                    overstyrMuligRettFra = null,
                )
            )
        )

        løser.løs(kontekst(sak.id, behandlingId), løsning)

        assertThat(InMemorySakRepository.hent(sak.id).rettighetsperiode).isEqualTo(sak.rettighetsperiode)
    }

    @Test
    fun `skal feile hvis flere enn ett migrert krav sendes inn`() {
        val sakId = SakId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                MigrertKravLøsningDto(
                    begrunnelse = "Migrert fra Arena",
                    virkningstidspunktArena = 1 januar 2024,
                    muligRettFra = 1 januar 2024,
                    arenaSaksnummer = "ARENA-1",
                    rettighetstype = MigrertRettighetstype.ORDINÆR,
                    resterendeKvoteOrdinær = 0,
                ),
                MigrertKravLøsningDto(
                    begrunnelse = "Migrert fra Arena 2",
                    virkningstidspunktArena = 1 februar 2024,
                    muligRettFra = 1 februar 2024,
                    arenaSaksnummer = "ARENA-2",
                    rettighetstype = MigrertRettighetstype.ORDINÆR,
                    resterendeKvoteOrdinær = 0,
                ),
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sakId, behandlingId), løsning)
        }
    }

    @Test
    fun `skal mappe migrert krav og overstyre rettighetsperioden til sakens muligRettFra`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val muligRettFra = 8 januar 2024

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                MigrertKravLøsningDto(
                    begrunnelse = "Migrert fra Arena",
                    virkningstidspunktArena = 1 januar 2024,
                    muligRettFra = muligRettFra,
                    arenaSaksnummer = "ARENA-4711",
                    rettighetstype = MigrertRettighetstype.ORDINÆR,
                    resterendeKvoteOrdinær = 5,
                )
            )
        )

        val resultat = løser.løs(kontekst(sak.id, behandlingId), løsning)

        val lagretVurdering = InMemoryKravRepository.hentHvisEksisterer(behandlingId)!!.vurderinger.single() as RelevantMigrertKrav
        assertThat(lagretVurdering.journalpostId).isNull()
        assertThat(lagretVurdering.arenaSaksnummer).isEqualTo("ARENA-4711")
        assertThat(lagretVurdering.rettighetstype).isEqualTo(MigrertRettighetstype.ORDINÆR)
        assertThat(lagretVurdering.resterendeKvoteOrdinær).isEqualTo(5)
        assertThat(lagretVurdering.muligRettFra).isEqualTo(muligRettFra)
        assertThat(resultat.begrunnelse).isEqualTo("Fullført")

        assertThat(InMemorySakRepository.hent(sak.id).rettighetsperiode).isEqualTo(Periode(muligRettFra, Tid.MAKS))
    }

    @Test
    fun `erstatter eksisterende migrert krav i behandlingen med nytt migrert krav`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val eksisterendeMigrertKrav = RelevantMigrertKrav(
            referanse = Kravreferanse.ny(),
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Eksisterende migrert krav",
            vurdertIBehandling = behandlingId,
            opprettet = Instant.parse("2026-01-01T00:00:00Z"),
            virkningstidspunktArena = 1 januar 2024,
            muligRettFra = 8 januar 2024,
            arenaSaksnummer = "ARENA-1",
            rettighetstype = MigrertRettighetstype.ORDINÆR,
            resterendeKvoteOrdinær = 5,
        )
        InMemoryKravRepository.lagre(behandlingId, setOf(eksisterendeMigrertKrav))

        løser.løs(
            kontekst(sak.id, behandlingId),
            VurderKravLøsning(
                setOf(
                    MigrertKravLøsningDto(
                        begrunnelse = "Nytt migrert krav",
                        virkningstidspunktArena = 1 januar 2024,
                        muligRettFra = 15 januar 2024,
                        arenaSaksnummer = "ARENA-2",
                        rettighetstype = MigrertRettighetstype.ORDINÆR,
                        resterendeKvoteOrdinær = 5,
                    )
                )
            )
        )

        val lagretVurdering = InMemoryKravRepository.hent(behandlingId).vurderinger.single() as RelevantMigrertKrav
        assertThat(lagretVurdering.referanse).isNotEqualTo(eksisterendeMigrertKrav.referanse)
        assertThat(lagretVurdering.arenaSaksnummer).isEqualTo("ARENA-2")
    }

    @Test
    fun `skal feile hvis muligRettFra for migrert krav er i fremtiden`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                // 5 januar 2099 er en mandag, men langt fram i tid
                migrertKravLøsningDto(
                    muligRettFra = LocalDate.of(2099, 1, 5),
                    virkningstidspunktArena = 1 januar 2024,
                )
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sak.id, behandlingId), løsning)
        }
    }

    @Test
    fun `skal feile hvis muligRettFra for migrert krav ikke er en mandag`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                // 1 mars 2024 er en fredag
                migrertKravLøsningDto(
                    muligRettFra = 1 mars 2024,
                    virkningstidspunktArena = 1 januar 2024,
                )
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sak.id, behandlingId), løsning)
        }
    }

    @Test
    fun `skal feile hvis muligRettFra for migrert krav ikke er etter virkningstidspunktArena`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                migrertKravLøsningDto(
                    muligRettFra = 8 januar 2024,
                    virkningstidspunktArena = 8 januar 2024,
                )
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sak.id, behandlingId), løsning)
        }
    }

    @Test
    fun `skal feile hvis resterendeKvoteOrdinaer for migrert krav er 0 eller lavere`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                migrertKravLøsningDto(resterendeKvoteOrdinaer = 0)
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sak.id, behandlingId), løsning)
        }
    }

    @Test
    fun `skal feile hvis resterendeKvoteOrdinaer for migrert krav er høyere enn standardKvoter ordinærKvote`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val maksKvote = KvoteService.standardKvoter.ordinærkvote.asInt

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                migrertKravLøsningDto(resterendeKvoteOrdinaer = maksKvote + 1)
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sak.id, behandlingId), løsning)
        }
    }

    @Test
    fun `skal godta migrert krav med resterendeKvoteOrdinaer lik standardKvoter ordinærKvote`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val maksKvote = KvoteService.standardKvoter.ordinærkvote.asInt

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                migrertKravLøsningDto(resterendeKvoteOrdinaer = maksKvote)
            )
        )

        løser.løs(kontekst(sak.id, behandlingId), løsning)

        val lagretVurdering = InMemoryKravRepository.hentHvisEksisterer(behandlingId)!!.vurderinger.single() as RelevantMigrertKrav
        assertThat(lagretVurdering.resterendeKvoteOrdinær).isEqualTo(maksKvote)
    }

    @Test
    fun `skal feile hvis behandlingen får både migrert krav og relevant krav fra søknad`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, journalpostId = "1112223", mottattTidspunkt = (15 januar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            kravVurderinger = setOf(
                migrertKravLøsningDto(),
                RelevantKravLøsningDto(
                    journalpostId = JournalpostId("1112223"),
                    begrunnelse = "test",
                    søknadsdato = Søknadsdato(15 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, begrunnelse = "Test"),
                    overstyrMuligRettFra = null,
                ),
            )
        )

        val exception = assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sak.id, behandlingId), løsning)
        }
        assertThat(exception.message).contains("både migrert krav og relevant krav fra søknad")
        assertThat(InMemoryKravRepository.hentHvisEksisterer(behandlingId)).isNull()
    }

    @Test
    fun `K1 løseren avviser sak med vurderinger uten relevant krav`() {
        val sak = opprettInMemorySak()
        val forrigeBehandlingId = BehandlingId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryKravRepository.lagre(
            forrigeBehandlingId,
            setOf(
                Tilleggsopplysning(
                    referanse = Kravreferanse.ny(),
                    journalpostId = JournalpostId("TILLEGGSOPPLYSNING"),
                    vurdertAv = Bruker("Z123456"),
                    begrunnelse = "Tidligere tilleggsopplysning",
                    vurdertIBehandling = forrigeBehandlingId,
                    opprettet = Instant.parse("2026-01-01T00:00:00Z"),
                )
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekstMedForrige(sak.id, behandlingId, forrigeBehandlingId), VurderKravLøsning(emptySet()))
        }
    }

    @Test
    fun `K2 løseren avviser søknad med tidligst dato som tilleggsopplysning`() {
        val sak = opprettInMemorySak()
        val forrigeBehandlingId = BehandlingId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())
        val eldreJournalpost = "ELDRE-OPPLYSNING"
        val nyereJournalpost = "NYERE-KRAV"
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(
                forrigeBehandlingId,
                sak.id,
                eldreJournalpost,
                (10 januar 2026).atStartOfDay(),
            )
        )
        InMemoryKravRepository.lagre(
            forrigeBehandlingId,
            setOf(
                Tilleggsopplysning(
                    referanse = Kravreferanse.ny(),
                    journalpostId = JournalpostId(eldreJournalpost),
                    vurdertAv = Bruker("Z123456"),
                    begrunnelse = "Tilleggsopplysning",
                    vurdertIBehandling = forrigeBehandlingId,
                    opprettet = Instant.parse("2026-01-01T00:00:00Z"),
                )
            )
        )
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, nyereJournalpost, (10 februar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            setOf(relevantDto(nyereJournalpost, 10 februar 2026))
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekstMedForrige(sak.id, behandlingId, forrigeBehandlingId), løsning)
        }
    }

    @Test
    fun `K3 løseren avviser to krav med samme søknadsdato`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val dato = 10 januar 2026
        InMemoryMottattDokumentRepository.lagre(mottattDokument(behandlingId, sak.id, "KRAV-A", dato.atStartOfDay()))
        InMemoryMottattDokumentRepository.lagre(mottattDokument(behandlingId, sak.id, "KRAV-B", dato.atStartOfDay()))

        val løsning = VurderKravLøsning(
            setOf(relevantDto("KRAV-A", dato), relevantDto("KRAV-B", dato))
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sak.id, behandlingId), løsning)
        }
    }

    @Test
    fun `K4 løseren avviser krav som krysser hverandre`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "KRAV-A", (10 januar 2026).atStartOfDay())
        )
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "KRAV-B", (10 februar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            setOf(
                relevantDto("KRAV-A", 10 januar 2026),
                relevantDto(
                    "KRAV-B",
                    10 februar 2026,
                    OverstyrMuligRettFra(1 januar 2026, OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere, "Test"),
                ),
            )
        )

        assertThrows<UgyldigForespørselException> {
            løser.løs(kontekst(sak.id, behandlingId), løsning)
        }
    }

    @Test
    fun `lagrer to relevante krav uten kryssing`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "KRAV-A", (10 januar 2026).atStartOfDay())
        )
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "KRAV-B", (10 februar 2026).atStartOfDay())
        )

        val løsning = VurderKravLøsning(
            setOf(
                relevantDto("KRAV-A", 10 januar 2026),
                relevantDto("KRAV-B", 10 februar 2026),
            )
        )

        løser.løs(kontekst(sak.id, behandlingId), løsning)

        assertThat(InMemoryKravRepository.hent(behandlingId).gjeldendeSøknadKrav()).hasSize(2)
    }

    @Test
    fun `beholder systemforslag for annen søknad når løsningen vurderer én søknad`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val systemforslag = systemRelevantKrav(behandlingId, "S1", 10 januar 2026)
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S1", (10 januar 2026).atStartOfDay())
        )
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S2", (10 februar 2026).atStartOfDay())
        )
        InMemoryKravRepository.lagre(behandlingId, setOf(systemforslag))

        løser.løs(
            kontekst(sak.id, behandlingId),
            VurderKravLøsning(setOf(tilleggsopplysningDto("S2")))
        )

        val grunnlag = InMemoryKravRepository.hent(behandlingId)
        val beholdtForslag = grunnlag.vurderinger.filterIsInstance<RelevantSøknadKrav>().single()
        assertThat(beholdtForslag).isEqualTo(systemforslag)
        assertThat(beholdtForslag.journalpostId).isEqualTo(JournalpostId("S1"))
        assertThat(beholdtForslag.vurdertAv).isEqualTo(SYSTEMBRUKER)
        assertThat(grunnlag.vurderinger).hasSize(2)
    }

    @Test
    fun `godtar tom løsning når alle søknader har systemforslag`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val s1 = systemRelevantKrav(behandlingId, "S1", 10 januar 2026)
        val s2 = systemRelevantKrav(behandlingId, "S2", 10 februar 2026)
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S1", (10 januar 2026).atStartOfDay())
        )
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S2", (10 februar 2026).atStartOfDay())
        )
        InMemoryKravRepository.lagre(behandlingId, setOf(s1, s2))

        løser.løs(kontekst(sak.id, behandlingId), VurderKravLøsning(emptySet()))

        assertThat(InMemoryKravRepository.hent(behandlingId).vurderinger).containsExactlyInAnyOrder(s1, s2)
    }

    @Test
    fun `erstatter systemforslag med samme referanse`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val systemforslag = systemRelevantKrav(behandlingId, "S1", 10 januar 2026)
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S1", (10 januar 2026).atStartOfDay())
        )
        InMemoryKravRepository.lagre(behandlingId, setOf(systemforslag))
        val nyVurdering = RelevantKravLøsningDto(
            referanse = systemforslag.referanse.verdi,
            journalpostId = JournalpostId("S1"),
            begrunnelse = "Ny vurdering",
            søknadsdato = Søknadsdato(10 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
            overstyrMuligRettFra = null,
        )

        løser.løs(kontekst(sak.id, behandlingId), VurderKravLøsning(setOf(nyVurdering)))

        val vurderingerForReferanse = InMemoryKravRepository.hent(behandlingId).vurderinger
            .filter { it.referanse == systemforslag.referanse }
        assertThat(vurderingerForReferanse).hasSize(1)
        assertThat(vurderingerForReferanse.single().begrunnelse).isEqualTo("Ny vurdering")
        assertThat(vurderingerForReferanse.single().vurdertAv).isEqualTo(Bruker("Z123456"))
    }

    @Test
    fun `erstatter systemforslag med ulik referanse når journalposten er den samme`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val systemforslag = systemRelevantKrav(behandlingId, "S1", 10 januar 2026)
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S1", (10 januar 2026).atStartOfDay())
        )
        InMemoryKravRepository.lagre(behandlingId, setOf(systemforslag))

        løser.løs(
            kontekst(sak.id, behandlingId),
            VurderKravLøsning(setOf(relevantDto("S1", 10 januar 2026)))
        )

        val vurderinger = InMemoryKravRepository.hent(behandlingId).vurderinger
        assertThat(vurderinger).hasSize(1)
        assertThat(vurderinger.single().referanse).isNotEqualTo(systemforslag.referanse)
        assertThat(vurderinger.single().begrunnelse).isEqualTo("Test")
        assertThat(vurderinger.single().journalpostId).isEqualTo(systemforslag.journalpostId)
    }

    @Test
    fun `beholder vedtatt vurdering som historikk når ny vurdering har samme referanse`() {
        val sak = opprettInMemorySak()
        val forrigeBehandlingId = BehandlingId(Random.nextLong())
        val behandlingId = BehandlingId(Random.nextLong())
        val referanse = Kravreferanse.ny()
        val tidligereVurdering = RelevantSøknadKrav(
            referanse = referanse,
            journalpostId = JournalpostId("S1"),
            vurdertAv = Bruker("Z123456"),
            begrunnelse = "Tidligere vurdering",
            vurdertIBehandling = forrigeBehandlingId,
            opprettet = Instant.parse("2026-01-01T00:00:00Z"),
            søknadsdato = Søknadsdato(10 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
            overstyrMuligRettFra = null,
            muligRettFra = 10 januar 2026,
        )
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S1", (10 januar 2026).atStartOfDay())
        )
        InMemoryKravRepository.lagre(forrigeBehandlingId, setOf(tidligereVurdering))

        løser.løs(
            kontekstMedForrige(sak.id, behandlingId, forrigeBehandlingId),
            VurderKravLøsning(
                setOf(
                    RelevantKravLøsningDto(
                        referanse = referanse.verdi,
                        journalpostId = JournalpostId("S1"),
                        begrunnelse = "Ny vurdering",
                        søknadsdato = Søknadsdato(10 januar 2026, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
                        overstyrMuligRettFra = null,
                    )
                )
            )
        )

        val lagretGrunnlag = InMemoryKravRepository.hent(behandlingId)
        assertThat(lagretGrunnlag.vurderinger).contains(tidligereVurdering)
        assertThat(lagretGrunnlag.vurderinger).hasSize(2)
        assertThat(lagretGrunnlag.gjeldendeVurderinger()).hasSize(1)
        assertThat(lagretGrunnlag.gjeldendeVurderinger().single().begrunnelse).isEqualTo("Ny vurdering")
    }

    @Test
    fun `avviser løsning som mangler vurdering for en søknad uten vurdering i grunnlaget`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S1", (10 januar 2026).atStartOfDay())
        )
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S2", (10 februar 2026).atStartOfDay())
        )

        val exception = assertThrows<UgyldigForespørselException> {
            løser.løs(
                kontekst(sak.id, behandlingId),
                VurderKravLøsning(setOf(relevantDto("S1", 10 januar 2026)))
            )
        }

        assertThat(exception.message).isEqualTo("Mangler vurdering av krav for innsendt søknad.")
    }

    @Test
    fun `K2 avviser tilleggsopplysning for tidligere søknad når systemforslag gjør senere søknad relevant`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        val systemforslag = systemRelevantKrav(behandlingId, "S1", 10 februar 2026)
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S1", (10 februar 2026).atStartOfDay())
        )
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "S2", (10 januar 2026).atStartOfDay())
        )
        InMemoryKravRepository.lagre(behandlingId, setOf(systemforslag))

        val exception = assertThrows<UgyldigForespørselException> {
            løser.løs(
                kontekst(sak.id, behandlingId),
                VurderKravLøsning(setOf(tilleggsopplysningDto("S2")))
            )
        }

        assertThat(exception.message).isEqualTo("Søknaden med tidligst søknadsdato kan ikke være en tilleggsopplysning.")
    }

    @Test
    fun `K7 løseren avviser BrukerHarSøktTidligere med dato lik mottatt dato`() {
        val sak = opprettInMemorySak()
        val behandlingId = BehandlingId(Random.nextLong())
        InMemoryMottattDokumentRepository.lagre(
            mottattDokument(behandlingId, sak.id, "K7A", (10 februar 2026).atStartOfDay())
        )

        val exception = assertThrows<UgyldigForespørselException> {
            løser.løs(
                kontekst(sak.id, behandlingId),
                VurderKravLøsning(setOf(relevantDto("K7A", 10 februar 2026, årsak = SøknadsdatoÅrsak.BrukerHarSøktTidligere)))
            )
        }

        assertThat(exception.message)
            .isEqualTo("Søknadsdatoen ved § 22-13 5. ledd må være før datoen journalposten ble mottatt (10.02.2026).")
    }

    private fun relevantDto(
        journalpostId: String,
        søknadsdato: LocalDate,
        overstyrMuligRettFra: OverstyrMuligRettFra? = null,
        årsak: SøknadsdatoÅrsak = SøknadsdatoÅrsak.SøknadMottatt,
    ) = RelevantKravLøsningDto(
        journalpostId = JournalpostId(journalpostId),
        begrunnelse = "Test",
        søknadsdato = Søknadsdato(søknadsdato, årsak, "Test"),
        overstyrMuligRettFra = overstyrMuligRettFra,
    )

    private fun tilleggsopplysningDto(journalpostId: String) = TilleggsopplysningKravLøsningDto(
        journalpostId = JournalpostId(journalpostId),
        begrunnelse = "Tilleggsopplysning",
    )

    private fun systemRelevantKrav(
        behandlingId: BehandlingId,
        journalpostId: String,
        søknadsdato: LocalDate,
    ) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = JournalpostId(journalpostId),
        vurdertAv = SYSTEMBRUKER,
        begrunnelse = "Systemforslag",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.parse("2026-01-01T00:00:00Z"),
        søknadsdato = Søknadsdato(søknadsdato, SøknadsdatoÅrsak.SøknadMottatt, "Systemforslag"),
        overstyrMuligRettFra = null,
        muligRettFra = søknadsdato,
    )

    private fun migrertKravLøsningDto(
        muligRettFra: LocalDate = 8 januar 2024,
        virkningstidspunktArena: LocalDate = 1 januar 2024,
        resterendeKvoteOrdinaer: Int = 5,
    ) = MigrertKravLøsningDto(
        begrunnelse = "Migrert fra Arena",
        virkningstidspunktArena = virkningstidspunktArena,
        muligRettFra = muligRettFra,
        arenaSaksnummer = "ARENA-4711",
        rettighetstype = MigrertRettighetstype.ORDINÆR,
        resterendeKvoteOrdinær = resterendeKvoteOrdinaer,
    )

    private fun kontekst(sakId: SakId, behandlingId: BehandlingId): AvklaringsbehovKontekst =
        AvklaringsbehovKontekst(
            Bruker("Z123456"),
            FlytKontekst(sakId, behandlingId, null, TypeBehandling.Førstegangsbehandling)
        )

    private fun kontekstMedForrige(
        sakId: SakId,
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId,
    ): AvklaringsbehovKontekst = AvklaringsbehovKontekst(
        Bruker("Z123456"),
        FlytKontekst(sakId, behandlingId, forrigeBehandlingId, TypeBehandling.Revurdering)
    )

    private fun mottattDokument(
        behandlingId: BehandlingId,
        sakId: SakId,
        journalpostId: String = "1112223",
        mottattTidspunkt: LocalDateTime = LocalDateTime.now(),
    ) = MottattDokument(
        referanse = InnsendingReferanse(JournalpostId(journalpostId)),
        sakId = sakId,
        behandlingId = behandlingId,
        mottattTidspunkt = mottattTidspunkt,
        type = InnsendingType.SØKNAD,
        kanal = Kanal.DIGITAL,
        strukturertDokument = null,
    )
}
