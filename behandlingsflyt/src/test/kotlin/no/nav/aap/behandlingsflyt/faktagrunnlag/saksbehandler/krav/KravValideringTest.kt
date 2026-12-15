package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.krav.KravOgAvslag11_27
import no.nav.aap.verdityper.dokument.JournalpostId
import no.nav.aap.verdityper.dokument.Kanal
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class KravValideringTest {
    private val sakId = SakId(1L)
    private val behandlingId = BehandlingId(2L)
    private val bruker = Bruker("Z123456")

    @Test
    fun `K1 godtar tom sak uten søknader eller vurderinger`() {
        KravValidering.validerRelevanteKrav(emptySet(), emptySet())
    }

    @Test
    fun `K1 godtar sak med minst ett relevant krav`() {
        KravValidering.validerRelevanteKrav(emptySet(), setOf(krav("1", 10 januar 2026)))
    }

    @Test
    fun `K1 avviser sak med søknad uten relevant krav`() {
        assertThatThrownBy {
            KravValidering.validerRelevanteKrav(setOf(søknad("1", 10 januar 2026)), emptySet())
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("minst ett relevant krav")
    }

    @Test
    fun `K2 godtar når søknaden med tidligst dato er et relevant krav`() {
        val tidligst = søknad("1", 10 januar 2026)
        val senere = søknad("2", 10 februar 2026)

        KravValidering.validerRelevanteKrav(
            setOf(tidligst, senere),
            setOf(krav("1", 10 januar 2026), krav("2", 10 februar 2026)),
        )
    }

    @Test
    fun `K2 avviser når søknaden med tidligst dato er en tilleggsopplysning`() {
        val tidligst = søknad("1", 10 januar 2026)
        val senere = søknad("2", 10 februar 2026)

        assertThatThrownBy {
            KravValidering.validerRelevanteKrav(
                setOf(tidligst, senere),
                setOf(tilleggsopplysning("1"), krav("2", 10 februar 2026)),
            )
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("tidligst søknadsdato")
    }

    @Test
    fun `K3 godtar relevante krav med ulike søknadsdatoer`() {
        KravValidering.validerRelevanteKrav(
            setOf(søknad("1", 10 januar 2026), søknad("2", 10 februar 2026)),
            setOf(krav("1", 10 januar 2026), krav("2", 10 februar 2026)),
        )
    }

    @Test
    fun `K3 avviser to relevante krav med samme søknadsdato`() {
        assertThatThrownBy {
            KravValidering.validerRelevanteKrav(
                setOf(søknad("1", 10 januar 2026), søknad("2", 10 januar 2026)),
                setOf(krav("1", 10 januar 2026), krav("2", 10 januar 2026)),
            )
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("samme søknadsdato")
    }

    @Test
    fun `K4 godtar krav med strengt stigende mulig rett fra`() {
        KravValidering.validerRelevanteKrav(
            setOf(søknad("1", 10 januar 2026), søknad("2", 10 februar 2026)),
            setOf(
                krav("1", 10 januar 2026, 10 januar 2026),
                krav("2", 10 februar 2026, 11 januar 2026),
            ),
        )
    }

    @Test
    fun `K4 avviser krav der senere søknadsdato har tidligere mulig rett fra`() {
        assertThatThrownBy {
            KravValidering.validerRelevanteKrav(
                setOf(søknad("1", 10 januar 2026), søknad("2", 10 februar 2026)),
                setOf(
                    krav("1", 10 januar 2026, 10 januar 2026),
                    krav("2", 10 februar 2026, 1 januar 2026),
                ),
            )
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("kan ikke være før eller lik")
    }

    @Test
    fun `femte ledd lar et krav ligge før tilleggsopplysning med tidligere mottatt dato`() {
        val kravdato = 1 januar 2026
        val søknadMedTidligereDato = søknad("krav", 10 februar 2026)
        val tidligereMottattTilleggsopplysning = søknad("tillegg", 15 januar 2026)

        KravValidering.validerRelevanteKrav(
            setOf(søknadMedTidligereDato, tidligereMottattTilleggsopplysning),
            setOf(
                krav("krav", kravdato, årsak = SøknadsdatoÅrsak.BrukerHarSøktTidligere),
                tilleggsopplysning("tillegg"),
            ),
        )
    }

    @Test
    fun `sjuende ledd flytter ikke rekkefølgen for K2 men kryssing feiler K4`() {
        val tidligsteDato = 10 januar 2026
        val senereDato = 10 februar 2026

        assertThatThrownBy {
            KravValidering.validerRelevanteKrav(
                setOf(søknad("1", tidligsteDato), søknad("2", senereDato)),
                setOf(
                    krav("1", tidligsteDato, tidligsteDato),
                    krav("2", senereDato, 1 januar 2026),
                ),
            )
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("kan ikke være før eller lik")
    }

    @Test
    fun `sjuende ledd på senere krav før tidligste søknadsdato er gyldig når kravene ikke krysser`() {
        val tidligsteDato = 10 januar 2026
        val senereDato = 10 februar 2026

        KravValidering.validerRelevanteKrav(
            setOf(søknad("1", tidligsteDato), søknad("2", senereDato)),
            setOf(
                krav("1", tidligsteDato, 1 januar 2026),
                krav("2", senereDato, 5 januar 2026),
            ),
        )
    }

    @Test
    fun `sjuende ledd på ett krav uten kryssing er gyldig`() {
        KravValidering.validerRelevanteKrav(
            setOf(søknad("1", 10 januar 2026)),
            setOf(krav("1", 10 januar 2026, 1 januar 2026)),
        )
    }

    @Test
    fun `like mulig rett fra datoer på to krav feiler K4`() {
        assertThatThrownBy {
            KravValidering.validerRelevanteKrav(
                setOf(søknad("1", 10 januar 2026), søknad("2", 10 februar 2026)),
                setOf(
                    krav("1", 10 januar 2026, 1 januar 2026),
                    krav("2", 10 februar 2026, 1 januar 2026),
                ),
            )
        }.isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("før eller lik")
    }

    @Test
    fun `migrert krav med søknader som tilleggsopplysninger er gyldig`() {
        val migrert = RelevantMigrertKrav(
            referanse = Kravreferanse.ny(),
            vurdertAv = bruker,
            begrunnelse = "Migrert",
            vurdertIBehandling = behandlingId,
            opprettet = Instant.parse("2026-01-01T00:00:00Z"),
            virkningstidspunktArena = 1 januar 2024,
            muligRettFra = 1 januar 2024,
            arenaSaksnummer = "ARENA-1",
            rettighetstype = MigrertRettighetstype.ORDINÆR,
            resterendeKvoteOrdinær = 1,
        )

        KravValidering.validerRelevanteKrav(
            setOf(søknad("1", 10 januar 2026), søknad("2", 10 februar 2026)),
            setOf(migrert, tilleggsopplysning("1"), tilleggsopplysning("2")),
        )
    }

    @Test
    fun `tilleggsopplysning og relevant krav med samme tidligste dato er gyldig`() {
        val likDato = 10 januar 2026

        KravValidering.validerRelevanteKrav(
            setOf(søknad("1", likDato), søknad("2", likDato)),
            setOf(tilleggsopplysning("1"), krav("2", likDato)),
        )
    }

    @Test
    fun `K7 avviser endret søknadsdato som ikke er før mottatt dato`() {
        listOf(SøknadsdatoÅrsak.BrukerHarSøktTidligere, SøknadsdatoÅrsak.FeilregistrertSøknadsdato).forEach { årsak ->
            listOf(10 januar 2026, 11 januar 2026).forEach { dato ->
                assertThatThrownBy {
                    KravValidering.validerRelevantKrav(krav("1", dato, årsak = årsak), søknad("1", 10 januar 2026))
                }.isInstanceOf(UgyldigForespørselException::class.java)
                    .hasMessage("Søknadsdatoen ved § 22-13 5. ledd må være før datoen journalposten ble mottatt (10.01.2026).")
            }
        }
    }

    @Test
    fun `K7 godtar endret søknadsdato før mottatt dato og hopper over når søknaden mangler`() {
        listOf(SøknadsdatoÅrsak.BrukerHarSøktTidligere, SøknadsdatoÅrsak.FeilregistrertSøknadsdato).forEach { årsak ->
            KravValidering.validerRelevantKrav(krav("1", 9 januar 2026, årsak = årsak), søknad("1", 10 januar 2026))
            KravValidering.validerRelevantKrav(krav("1", 10 januar 2026, årsak = årsak), null)
        }
    }

    @Test
    fun `A1 og A2 oppgir dato for krav som mangler avslag`() {
        val første = krav("1", 10 januar 2026)
        val siste = krav("2", 10 februar 2026)
        val kravOgAvslag = KravOgAvslag11_27(
            KravGrunnlag(setOf(første, siste)),
            Avslag11_27Grunnlag(emptySet()),
        )

        assertThatThrownBy { KravValidering.validerAvslag11_27MotKrav(kravOgAvslag) }
            .isInstanceOf(UgyldigForespørselException::class.java)
            .hasMessageContaining("10.01.2026")
    }

    @Test
    fun `A1 og A2 godtar at bare siste krav ikke er avslått`() {
        val første = krav("1", 10 januar 2026)
        val siste = krav("2", 10 februar 2026)
        val avslag = avslag(første)

        KravValidering.validerAvslag11_27MotKrav(
            KravOgAvslag11_27(KravGrunnlag(setOf(første, siste)), Avslag11_27Grunnlag(setOf(avslag)))
        )
    }

    private fun søknad(id: String, mottatt: LocalDate) = MottattDokument(
        referanse = InnsendingReferanse(JournalpostId(id)),
        sakId = sakId,
        behandlingId = behandlingId,
        mottattTidspunkt = mottatt.atStartOfDay(),
        type = InnsendingType.SØKNAD,
        kanal = Kanal.DIGITAL,
        strukturertDokument = null,
    )

    private fun krav(
        id: String,
        søknadsdato: LocalDate,
        muligRettFra: LocalDate = søknadsdato,
        årsak: SøknadsdatoÅrsak = SøknadsdatoÅrsak.SøknadMottatt,
    ) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = JournalpostId(id),
        vurdertAv = bruker,
        begrunnelse = "Krav",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.parse("2026-01-01T00:00:00Z"),
        søknadsdato = Søknadsdato(søknadsdato, årsak, "Test"),
        overstyrMuligRettFra = null,
        muligRettFra = muligRettFra,
    )

    private fun tilleggsopplysning(id: String) = Tilleggsopplysning(
        referanse = Kravreferanse.ny(),
        journalpostId = JournalpostId(id),
        vurdertAv = bruker,
        begrunnelse = "Tilleggsopplysning",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.parse("2026-01-01T00:00:00Z"),
    )

    private fun avslag(krav: RelevantSøknadKrav) = Avslag11_27Vurdering(
        referanse = krav.referanse,
        vurdertIBehandling = behandlingId,
        opprettet = Instant.parse("2026-01-02T00:00:00Z"),
        vurdertAv = bruker,
        begrunnelse = "Avslag",
        harAnnenFullYtelse = false,
        skalAvslås1127 = true,
    )
}
