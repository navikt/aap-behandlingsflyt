package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class VedtakslengdeGrunnlagTest {

    private val behandling1 = BehandlingId(1)
    private val behandling2 = BehandlingId(2)
    private val saksbehandler = Bruker("Z999999")

    private fun automatiskVurdering(
        sluttdato: LocalDate,
        behandlingId: BehandlingId = behandling1,
        opprettet: Instant = Instant.parse("2024-01-01T12:00:00Z"),
    ) = VedtakslengdeVurdering(
        sluttdato = sluttdato,
        utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
        årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
        vurdertAv = SYSTEMBRUKER,
        vurdertIBehandling = behandlingId,
        opprettet = opprettet,
        begrunnelse = "",
    )

    private fun manuellVurdering(
        sluttdato: LocalDate,
        behandlingId: BehandlingId = behandling1,
        opprettet: Instant = Instant.parse("2024-01-01T12:00:00Z"),
    ) = VedtakslengdeVurdering(
        sluttdato = sluttdato,
        utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
        årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
        vurdertAv = saksbehandler,
        vurdertIBehandling = behandlingId,
        opprettet = opprettet,
        begrunnelse = "manuell begrunnelse",
    )

    @Nested
    inner class GjeldendeVurderingTest {

        @Test
        fun `returnerer null når det ikke finnes vurderinger`() {
            val grunnlag = VedtakslengdeGrunnlag(emptyList())
            assertThat(grunnlag.gjeldendeVurdering()).isNull()
        }

        @Test
        fun `returnerer eneste vurdering`() {
            val vurdering = automatiskVurdering(LocalDate.of(2025, 1, 1))
            val grunnlag = VedtakslengdeGrunnlag(listOf(vurdering))
            assertThat(grunnlag.gjeldendeVurdering()).isEqualTo(vurdering)
        }

        @Test
        fun `returnerer siste vurdering fra siste behandling`() {
            val førsteVurdering = automatiskVurdering(
                sluttdato = LocalDate.of(2025, 1, 1),
                behandlingId = behandling1,
                opprettet = Instant.parse("2024-01-01T12:00:00Z"),
            )
            val sisteVurdering = automatiskVurdering(
                sluttdato = LocalDate.of(2026, 1, 1),
                behandlingId = behandling2,
                opprettet = Instant.parse("2025-01-01T12:00:00Z"),
            )
            val grunnlag = VedtakslengdeGrunnlag(listOf(førsteVurdering, sisteVurdering))
            assertThat(grunnlag.gjeldendeVurdering()).isEqualTo(sisteVurdering)
        }

        @Test
        fun `prioriterer manuell vurdering over automatisk i siste behandling`() {
            val automatisk = automatiskVurdering(
                sluttdato = LocalDate.of(2025, 6, 1),
                behandlingId = behandling1,
                opprettet = Instant.parse("2024-06-01T12:00:00Z"),
            )
            val manuell = manuellVurdering(
                sluttdato = LocalDate.of(2025, 3, 1),
                behandlingId = behandling1,
                opprettet = Instant.parse("2024-05-01T12:00:00Z"),
            )
            val grunnlag = VedtakslengdeGrunnlag(listOf(automatisk, manuell))
            assertThat(grunnlag.gjeldendeVurdering()).isEqualTo(manuell)
        }

        @Test
        fun `prioriterer manuell selv om automatisk er nyere i siste behandling`() {
            val automatisk = automatiskVurdering(
                sluttdato = LocalDate.of(2025, 6, 1),
                behandlingId = behandling2,
                opprettet = Instant.parse("2025-02-01T12:00:00Z"),
            )
            val manuell = manuellVurdering(
                sluttdato = LocalDate.of(2025, 3, 1),
                behandlingId = behandling2,
                opprettet = Instant.parse("2025-01-01T12:00:00Z"),
            )
            val gammelAutomatisk = automatiskVurdering(
                sluttdato = LocalDate.of(2024, 12, 1),
                behandlingId = behandling1,
                opprettet = Instant.parse("2024-01-01T12:00:00Z"),
            )
            val grunnlag = VedtakslengdeGrunnlag(listOf(gammelAutomatisk, manuell, automatisk))

            // Siste behandling er behandling2 (har nyeste opprettet)
            // I behandling2 finnes både manuell og automatisk — manuell prioriteres
            assertThat(grunnlag.gjeldendeVurdering()).isEqualTo(manuell)
        }

        @Test
        fun `velger automatisk i siste behandling hvis ingen manuell finnes der`() {
            val manuellIForrige = manuellVurdering(
                sluttdato = LocalDate.of(2025, 3, 1),
                behandlingId = behandling1,
                opprettet = Instant.parse("2024-01-01T12:00:00Z"),
            )
            val automatiskINy = automatiskVurdering(
                sluttdato = LocalDate.of(2026, 1, 1),
                behandlingId = behandling2,
                opprettet = Instant.parse("2025-01-01T12:00:00Z"),
            )
            val grunnlag = VedtakslengdeGrunnlag(listOf(manuellIForrige, automatiskINy))

            // Siste behandling er behandling2 — kun automatisk der
            assertThat(grunnlag.gjeldendeVurdering()).isEqualTo(automatiskINy)
        }
    }

    @Nested
    inner class HistorikkTest {

        private val behandling3 = BehandlingId(3)
        private val a = LocalDate.of(2025, 1, 1)
        private val b = LocalDate.of(2026, 1, 1)
        private val dag1 = Instant.parse("2024-01-01T12:00:00Z")
        private val dag2 = Instant.parse("2024-02-01T12:00:00Z")
        private val dag3 = Instant.parse("2024-03-01T12:00:00Z")

        @Test
        fun `er tom når det ikke finnes vurderinger`() {
            assertThat(VedtakslengdeGrunnlag(emptyList()).historikk()).isEmpty()
        }

        @Test
        fun `første vurdering har ingen forrige sluttdato`() {
            assertThat(sluttdatoer(automatiskVurdering(a))).containsExactly(a to null)
        }

        @Test
        fun `forlenget sluttdato`() {
            assertThat(
                sluttdatoer(automatiskVurdering(a, behandling1, dag1), automatiskVurdering(b, behandling2, dag2))
            ).containsExactly(a to null, b to a)
        }

        @Test
        fun `beholdt sluttdato er en egen beslutning`() {
            assertThat(
                sluttdatoer(automatiskVurdering(a, behandling1, dag1), manuellVurdering(a, behandling2, dag2))
            ).containsExactly(a to null, a to a)
        }

        @Test
        fun `beholdt og så forlenget`() {
            assertThat(
                sluttdatoer(
                    automatiskVurdering(a, behandling1, dag1),
                    manuellVurdering(a, behandling2, dag2),
                    automatiskVurdering(b, behandling3, dag3)
                )
            ).containsExactly(a to null, a to a, b to a)
        }

        @Test
        fun `beholdt to ganger`() {
            assertThat(
                sluttdatoer(
                    automatiskVurdering(a, behandling1, dag1),
                    manuellVurdering(a, behandling2, dag2),
                    manuellVurdering(a, behandling3, dag3)
                )
            ).containsExactly(a to null, a to a, a to a)
        }

        @Test
        fun `tåler en tidligere sluttdato`() {
            assertThat(
                sluttdatoer(automatiskVurdering(b, behandling1, dag1), manuellVurdering(a, behandling2, dag2))
            ).containsExactly(b to null, a to b)
        }

        @Test
        fun `tar bare med den manuelle når behandlingen også har en automatisk vurdering`() {
            assertThat(
                sluttdatoer(automatiskVurdering(b, behandling1, dag2), manuellVurdering(a, behandling1, dag1))
            ).containsExactly(a to null)
        }

        @Test
        fun `rekkefølgen følger opprettet og ikke rekkefølgen i listen`() {
            assertThat(
                sluttdatoer(automatiskVurdering(b, behandling2, dag2), automatiskVurdering(a, behandling1, dag1))
            ).containsExactly(a to null, b to a)
        }

        @Test
        fun `utvidelse er dagene vurderingen la til`() {
            val startdato = LocalDate.of(2024, 1, 1)
            val historikk = VedtakslengdeGrunnlag(
                listOf(
                    automatiskVurdering(a, behandling1, dag1),
                    manuellVurdering(a, behandling2, dag2),
                    automatiskVurdering(b, behandling3, dag3)
                )
            ).historikk()

            assertThat(historikk.map { it.utvidelse(startdato) })
                .containsExactly(Periode(startdato, a), null, Periode(a.plusDays(1), b))
        }

        @Test
        fun `utvidelse er null når startdatoen er etter sluttdatoen`() {
            val endring = VedtakslengdeGrunnlag(listOf(automatiskVurdering(a))).historikk().single()
            assertThat(endring.utvidelse(a.plusDays(1))).isNull()
        }

        private fun sluttdatoer(vararg vurderinger: VedtakslengdeVurdering) =
            VedtakslengdeGrunnlag(vurderinger.toList()).historikk()
                .map { it.vurdering.sluttdato to it.forrigeSluttdato }
    }
}
