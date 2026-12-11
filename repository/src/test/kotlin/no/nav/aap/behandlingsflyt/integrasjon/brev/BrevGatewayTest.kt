package no.nav.aap.behandlingsflyt.integrasjon.brev

import no.nav.aap.behandlingsflyt.behandling.brev.UføreVurdering
import no.nav.aap.behandlingsflyt.behandling.brev.VurderesForUføretrygd
import no.nav.aap.behandlingsflyt.behandling.brev.VurderesForUføretrygdV2
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.test.FakeServers
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.util.UUID

@Fakes
class BrevGatewayTest {
    @ParameterizedTest
    @CsvSource("false, false", "false, true", "true, false", "true, true")
    fun `sender bare fakta for paragrafene vedtaket har innvilgede perioder etter`(
        brukApiV3: Boolean,
        harPeriodeMed11_6: Boolean
    ) {
        val kravdato = 1 januar 2025
        val sisteDag = 30 juni 2025
        val brevBehov = if (brukApiV3) {
            VurderesForUføretrygdV2(UføreVurdering(kravdato, sisteDag), null, harPeriodeMed11_6)
        } else {
            VurderesForUføretrygd(
                kravdatoUføretrygd = kravdato,
                sisteDagMedYtelse = sisteDag,
                grunnlagBeregning = null,
                tilkjentYtelse = null,
                harPeriodeMed11_6 = harPeriodeMed11_6,
                harPeriodeMed11_18 = true
            )
        }
        val unikReferanse = UUID.randomUUID().toString()

        BrevGateway().bestillBrev(
            saksnummer = Saksnummer("1"),
            brukerIdent = Ident("12345678910"),
            behandlingReferanse = BehandlingReferanse(UUID.randomUUID()),
            unikReferanse = unikReferanse,
            brevBehov = brevBehov,
            vedlegg = null,
            ferdigstillAutomatisk = false,
            signaturer = emptyList(),
            brukApiV3 = brukApiV3
        )

        val fakta = FakeServers.hentFaktagrunnlagForBrev(unikReferanse)
        assertThat(fakta.filterIsInstance<Faktagrunnlag.HarPeriodeMed11_18>())
            .containsExactly(Faktagrunnlag.HarPeriodeMed11_18(verdi = true))
        val forventet11_6 = if (harPeriodeMed11_6) {
            listOf(Faktagrunnlag.HarPeriodeMed11_6(verdi = true))
        } else {
            emptyList()
        }
        assertThat(fakta.filterIsInstance<Faktagrunnlag.HarPeriodeMed11_6>()).containsExactlyElementsOf(forventet11_6)
    }
}
