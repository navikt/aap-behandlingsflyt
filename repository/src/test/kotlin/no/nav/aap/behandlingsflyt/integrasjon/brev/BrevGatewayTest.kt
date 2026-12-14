package no.nav.aap.behandlingsflyt.integrasjon.brev

import no.nav.aap.behandlingsflyt.behandling.brev.UføreVurdering
import no.nav.aap.behandlingsflyt.behandling.brev.VurderesForUføretrygdV2
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.test.FakeServers
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.UUID

@Fakes
class BrevGatewayTest {
    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `sender om vedtak etter 11-18 gjelder en førstegangsbehandling`(erFørstegangsbehandling: Boolean) {
        val kravdato = 1 januar 2026
        val referanse = BrevGateway().bestillBrev(
            saksnummer = Saksnummer("1"),
            brukerIdent = Ident("12345678901"),
            behandlingReferanse = BehandlingReferanse(UUID.randomUUID()),
            unikReferanse = UUID.randomUUID().toString(),
            brevBehov = VurderesForUføretrygdV2(
                uføreVurdering = UføreVurdering(kravdato, kravdato.plusMonths(8)),
                ordinærAAP = null,
                harPeriodeMed11_6 = false,
                harPeriodeMed11_18 = true,
                erFørstegangsbehandling = erFørstegangsbehandling
            ),
            vedlegg = null,
            ferdigstillAutomatisk = false,
            signaturer = emptyList(),
            brukApiV3 = true
        )

        assertThat(FakeServers.hentFaktagrunnlagForBrev(referanse.brevbestillingReferanse))
            .contains(Faktagrunnlag.Førstegangsbehandling(erFørstegangsbehandling))
    }
}
