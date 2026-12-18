package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarSykdomLøsning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.flate.SykdomsvurderingLøsningDto
import no.nav.aap.behandlingsflyt.help.avklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgRevurdering
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekst
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.minimalGatewayProvider
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class AvklarSykdomLøserTest {

    @Test
    fun `valideringsfeil logges uten vurderingssvar eller periode`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling()
        val løsning = SykdomsvurderingLøsningDto(
            begrunnelse = "Syntetisk begrunnelse som ikke skal logges",
            fom = 10 januar 2025,
            tom = 31 januar 2025,
            dokumenterBruktIVurdering = emptyList(),
            harSkadeSykdomEllerLyte = true,
            harNedsattArbeidsevne = null,
            erSkadeSykdomEllerLyteVesentligdel = true,
            erNedsettelseIArbeidsevneMerEnnHalvparten = true,
            erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
            yrkesskadeBegrunnelse = null
        )
        val logger = LoggerFactory.getLogger(AvklarSykdomLøser::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            AvklarSykdomLøser(inMemoryRepositoryProvider, minimalGatewayProvider()).løs(
                AvklaringsbehovKontekst(
                    bruker = Bruker("Z00000"),
                    kontekst = FlytKontekst(
                        sakId = sak.id,
                        behandlingId = behandling.id,
                        forrigeBehandlingId = null,
                        behandlingType = TypeBehandling.Førstegangsbehandling
                    )
                ),
                AvklarSykdomLøsning(løsningerForPerioder = listOf(løsning))
            )

            assertThat(appender.list).hasSize(1)
            assertThat(appender.list.single().formattedMessage)
                .contains("valideringsfeil=", "MANGLER_NEDSATT_ARBEIDSEVNE")
                .doesNotContain(
                    "harSkadeSykdomEllerLyte=",
                    "harNedsattArbeidsevne=",
                    "harYrkesskade=",
                    "periode=",
                    "2025",
                    løsning.begrunnelse
                )
            assertThat(appender.list.single().throwableProxy).isNull()
        } finally {
            logger.detachAppender(appender)
            appender.stop()
        }
    }

    @Test
    fun `Skal lagre iverksatte vurderinger + nye`() {
        val (_, behandling, revurdering) = opprettInMemorySakOgRevurdering()

        inMemoryRepositoryProvider.provide<SykdomRepository>().lagre(
            behandling.id, listOf(
                sykdomsvurdering(
                    vurderingenGjelderFra = 1 januar 2025,
                    vurdertIBehandling = revurdering.id
                ),
                sykdomsvurdering(
                    erNedsettelseIArbeidsevneMerEnnHalvparten = false,
                    vurderingenGjelderFra = 1 februar 2025,
                    vurdertIBehandling = revurdering.id
                )
            )
        )

        val sykdomLøser = AvklarSykdomLøser(inMemoryRepositoryProvider, minimalGatewayProvider())
        sykdomLøser.løs(
            avklaringsbehovKontekst { this.behandling = revurdering }, løsning = AvklarSykdomLøsning(
                løsningerForPerioder = listOf(
                    SykdomsvurderingLøsningDto(
                        begrunnelse = "",
                        dokumenterBruktIVurdering = emptyList(),
                        harSkadeSykdomEllerLyte = false,
                        erSkadeSykdomEllerLyteVesentligdel = null,
                        erNedsettelseIArbeidsevneMerEnnHalvparten = null,
                        erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                        harNedsattArbeidsevne = null,
                        yrkesskadeBegrunnelse = null,
                        fom = 10 januar 2025,
                        tom = null
                    )
                )
            )
        )

        assertThat(
            inMemoryRepositoryProvider.provide<SykdomRepository>().hent(revurdering.id).sykdomsvurderinger
        ).hasSize(3)
    }
}

private fun sykdomsvurdering(
    harSkadeSykdomEllerLyte: Boolean = true,
    erSkadeSykdomEllerLyteVesentligdel: Boolean = true,
    erNedsettelseIArbeidsevneMerEnnHalvparten: Boolean = true,
    erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense: Boolean = true,
    harNedsattArbeidsevne: ArbeidsevneNedsattValg = ArbeidsevneNedsattValg.JA,
    vurderingenGjelderFra: LocalDate = 1 januar 2020,
    vurderingenGjelderTil: LocalDate? = null,
    opprettet: LocalDateTime = LocalDateTime.now(),
    vurdertIBehandling: BehandlingId
) = Sykdomsvurdering(
    begrunnelse = "",
    harSkadeSykdomEllerLyte = harSkadeSykdomEllerLyte,
    erSkadeSykdomEllerLyteVesentligdel = erSkadeSykdomEllerLyteVesentligdel,
    erNedsettelseIArbeidsevneMerEnnHalvparten = erNedsettelseIArbeidsevneMerEnnHalvparten,
    erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense,
    harNedsattArbeidsevne = harNedsattArbeidsevne,
    yrkesskadeBegrunnelse = null,
    vurderingenGjelderFra = vurderingenGjelderFra,
    vurderingenGjelderTil = vurderingenGjelderTil,
    vurdertAv = Bruker("Z00000"),
    opprettet = opprettet.toInstant(ZoneOffset.UTC),
    vurdertIBehandling = vurdertIBehandling,
    diagnose = null
)
