package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.VurderAvslag11_27Løsning
import no.nav.aap.behandlingsflyt.behandling.samordning.Ytelse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.avslag11_27.flate.Avslag11_27VurderingDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.avslag11_27.flate.Avslag11_27VurderingerDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.help.avklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvslag11_27Repository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.FeatureToggle
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import java.time.LocalDate
import java.time.Instant
import java.util.*

class VurderAvslag11_27LøserTest {

    private val unleashMedKravManuellVurdering =
        FakeUnleashBaseWithDefaultDisabled(listOf(BehandlingsflytFeature.KravManuellVurdering))
    private val unleashUtenKravManuellVurdering = FakeUnleashBaseWithDefaultDisabled(emptyList())

    private val ref1 = Kravreferanse(UUID.randomUUID())
    private val ref2 = Kravreferanse(UUID.randomUUID())

    private fun løser(
        unleash: FakeUnleashBaseWithDefaultDisabled = unleashMedKravManuellVurdering
    ) = VurderAvslag11_27Løser(
        behandlingRepository = InMemoryBehandlingRepository,
        avslag11_27repository = InMemoryAvslag11_27Repository,
        kravRepository = InMemoryKravRepository,
        unleashGateway = unleash
    )

    private fun løsning(vararg vurderinger: Avslag11_27VurderingDto) = VurderAvslag11_27Løsning(
        avslag11_27Vurdering = Avslag11_27VurderingerDto(vurderinger.toList())
    )

    private fun vurderingDto(
        referanse: Kravreferanse = ref1,
        skalAvslås: Boolean = true,
        brukersYtelse: Ytelse? = Ytelse.SYKEPENGER,
    ) = Avslag11_27VurderingDto(
        referanse = referanse.verdi.toString(),
        begrunnelse = "begrunnelse",
        harAnnenFullYtelse = skalAvslås,
        brukersYtelse = if (skalAvslås) brukersYtelse else null,
        brukersYtelseTom = if (skalAvslås) LocalDate.of(2026, 6, 30) else null,
        harSykepengegrunnlagOver2G = if (skalAvslås) true else null,
        harArbeidsgiverSykepengerUtbetaling = if (skalAvslås) false else null,
        skalAvslås1127 = skalAvslås,
    )

    @Test
    fun `kaster IllegalStateException når KravManuellVurdering er avskrudd`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)

        assertThatThrownBy {
            løser(unleashUtenKravManuellVurdering).løs(
                avklaringsbehovKontekst { this.behandling = behandling },
                løsning(vurderingDto(ref1))
            )
        }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("KravManuellVurdering er avskrudd")
    }

    @Test
    fun `lagrer ny vurdering for behandling med sykepengefelter`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)

        løser().løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            løsning(vurderingDto(ref1, skalAvslås = true))
        )

        val lagret = InMemoryAvslag11_27Repository.hentHvisEksisterer(behandling.id)
        assertThat(lagret).isNotNull
        assertThat(lagret!!.vurderinger).hasSize(1)
        val vurdering = lagret.vurderinger.first()
        assertThat(vurdering.skalAvslås1127).isTrue()
        assertThat(vurdering.brukersYtelseTom).isEqualTo(LocalDate.of(2026, 6, 30))
        assertThat(vurdering.harSykepengegrunnlagOver2G).isTrue()
        assertThat(vurdering.harArbeidsgiverSykepengerUtbetaling).isFalse()
        assertThat(vurdering.vurdertIBehandling).isEqualTo(behandling.id)
    }

    @Test
    fun `lagrer to vurderinger for ulike krav`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)

        løser().løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            løsning(
                vurderingDto(ref1, skalAvslås = true),
                vurderingDto(ref2, skalAvslås = false),
            )
        )

        assertThat(InMemoryAvslag11_27Repository.hentHvisEksisterer(behandling.id)!!.vurderinger).hasSize(2)
    }

    @Test
    fun `vurdering med skalAvslås false lagres korrekt`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)

        løser().løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            løsning(vurderingDto(ref1, skalAvslås = false))
        )

        val vurdering = InMemoryAvslag11_27Repository.hentHvisEksisterer(behandling.id)!!.vurderinger.first()
        assertThat(vurdering.skalAvslås1127).isFalse()
        assertThat(vurdering.harAnnenFullYtelse).isFalse()
        assertThat(vurdering.brukersYtelse).isNull()
    }

    @Test
    fun `vedtatte vurderinger fra forrige behandling inkluderes`() {
        val (sak, forrigeBehandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        val revurdering = InMemoryBehandlingRepository.opprettBehandling(
            sakId = sak.id,
            typeBehandling = TypeBehandling.Revurdering,
            forrigeBehandlingId = forrigeBehandling.id,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                årsak = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.VURDER_AVSLAG_11_27))
            )
        )

        løser().løs(
            avklaringsbehovKontekst { this.behandling = forrigeBehandling },
            løsning(vurderingDto(ref1, skalAvslås = true))
        )

        løser().løs(
            avklaringsbehovKontekst { this.behandling = revurdering },
            løsning(vurderingDto(ref2, skalAvslås = false))
        )

        val lagret = InMemoryAvslag11_27Repository.hentHvisEksisterer(revurdering.id)!!
        assertThat(lagret.vurderinger).hasSize(2)
        assertThat(lagret.vurderinger.map { it.vurdertIBehandling }).containsExactlyInAnyOrder(
            revurdering.id,
            forrigeBehandling.id
        )
    }

    @Test
    fun `returnerer begrunnelse i løsningsresultat`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)

        val resultat = løser().løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            løsning(vurderingDto(ref1))
        )

        assertThat(resultat.begrunnelse).isEqualTo("begrunnelse")
    }

    @Test
    fun `kaster når løsning fjerner avslag på eldste krav og ingen av kravene er avslått`() {
        val (sak, forrigeBehandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        val behandling = opprettRevurdering(sak.id, forrigeBehandling.id)
        lagreKrav(behandling.id)
        løser().løs(
            avklaringsbehovKontekst { this.behandling = forrigeBehandling },
            løsning(vurderingDto(ref1, skalAvslås = true)),
        )

        assertThatThrownBy {
            løser().løs(
                avklaringsbehovKontekst { this.behandling = behandling },
                løsning(
                    vurderingDto(ref1, skalAvslås = false),
                    vurderingDto(ref2, skalAvslås = false),
                ),
            )
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("10.01.2026")
    }

    @Test
    fun `kaster når siste krav får avslag mens et tidligere krav ikke er avslått`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        lagreKrav(behandling.id)

        assertThatThrownBy {
            løser().løs(
                avklaringsbehovKontekst { this.behandling = behandling },
                løsning(vurderingDto(ref2, skalAvslås = true)),
            )
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("10.01.2026")
    }

    @Test
    fun `lagrer avslag på eldste krav mens siste krav ikke er avslått`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        lagreKrav(behandling.id)

        løser().løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            løsning(
                vurderingDto(ref1, skalAvslås = true),
                vurderingDto(ref2, skalAvslås = false),
            ),
        )

        val vurderinger = InMemoryAvslag11_27Repository.hentHvisEksisterer(behandling.id)!!.vurderinger
        assertThat(vurderinger).hasSize(2)
        assertThat(vurderinger.single { it.referanse == ref1 }.skalAvslås1127).isTrue()
        assertThat(vurderinger.single { it.referanse == ref2 }.skalAvslås1127).isFalse()
    }

    @Test
    fun `kaster når krav er erstattet og det nye kravet ikke er vurdert`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        InMemoryKravRepository.lagre(behandling.id, setOf(krav(ref1, 10 januar 2026, behandling.id)))
        løser().løs(avklaringsbehovKontekst { this.behandling = behandling }, løsning(vurderingDto(ref1)))
        // Kravsteget har erstattet ref1 med ref2 mottatt tidligere, og avslaget på ref1 ligger igjen.
        InMemoryKravRepository.lagre(behandling.id, setOf(krav(ref2, 5 januar 2026, behandling.id)))

        assertThatThrownBy {
            løser().løs(avklaringsbehovKontekst { this.behandling = behandling }, løsning())
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("05.01.2026")
    }

    @Test
    fun `vurdering av nytt krav etter erstattet krav fjerner det foreldreløse avslaget uten å låse behandlingen`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        InMemoryKravRepository.lagre(behandling.id, setOf(krav(ref1, 10 januar 2026, behandling.id)))
        løser().løs(avklaringsbehovKontekst { this.behandling = behandling }, løsning(vurderingDto(ref1)))
        InMemoryKravRepository.lagre(behandling.id, setOf(krav(ref2, 5 januar 2026, behandling.id)))

        løser().løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            løsning(vurderingDto(ref2, skalAvslås = false)),
        )

        val vurderinger = InMemoryAvslag11_27Repository.hentHvisEksisterer(behandling.id)!!.vurderinger
        assertThat(vurderinger.map { it.referanse }).containsExactly(ref2)
    }

    private fun lagreKrav(behandlingId: BehandlingId) {
        InMemoryKravRepository.lagre(
            behandlingId,
            setOf(
                krav(ref1, 10 januar 2026),
                krav(ref2, 10 februar 2026),
            ),
        )
    }

    private fun krav(
        referanse: Kravreferanse,
        søknadsdato: LocalDate,
        vurdertIBehandling: BehandlingId = BehandlingId(1L),
    ) = RelevantSøknadKrav(
        referanse = referanse,
        journalpostId = JournalpostId(referanse.verdi.toString()),
        vurdertAv = Bruker("Z123456"),
        begrunnelse = "Krav",
        vurdertIBehandling = vurdertIBehandling,
        opprettet = Instant.parse("2026-01-01T00:00:00Z"),
        søknadsdato = Søknadsdato(søknadsdato, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
        overstyrMuligRettFra = null,
        muligRettFra = søknadsdato,
    )

    private fun opprettRevurdering(sakId: SakId, forrigeBehandlingId: BehandlingId) =
        InMemoryBehandlingRepository.opprettBehandling(
            sakId = sakId,
            typeBehandling = TypeBehandling.Revurdering,
            forrigeBehandlingId = forrigeBehandlingId,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                årsak = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.VURDER_AVSLAG_11_27)),
            ),
        )
}
