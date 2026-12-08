package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.ansattinfo.AnsattInfoGateway
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.EnhetGateway
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurderingKilde
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvResponse

internal fun List<AvklaringsbehovVurderinger>.tilResponse(
    ansattInfoGateway: AnsattInfoGateway,
    enhetGateway: EnhetGateway
): VilkårsoppsummeringResponse {
    val oppslag = mutableMapOf<String, AnsattNavnOgEnhet>()

    fun VurdertAvIdent?.tilDto(): VurdertAvResponse? {
        if (this == null) return null
        val kilde = VurderingKilde.fraIdent(bruker.ident)
        if (kilde != VurderingKilde.SAKSBEHANDLER) {
            return VurdertAvResponse(ident = bruker.ident, dato = dato, erRetur = erRetur, kilde = kilde)
        }

        val ansatt = oppslag.getOrPut(bruker.ident) {
            val info = try {
                ansattInfoGateway.hentAnsattInfo(bruker)
            } catch (_: Exception) {
                null
            }
            val enhetsnavn = info?.let {
                try {
                    enhetGateway.hentEnhet(it.enhetsnummer).navn
                } catch (_: Exception) {
                    null
                }
            }
            AnsattNavnOgEnhet(navn = info?.navn, enhet = enhetsnavn)
        }
        return VurdertAvResponse(
            ident = bruker.ident,
            dato = dato,
            ansattnavn = ansatt.navn,
            enhetsnavn = ansatt.enhet,
            erRetur = erRetur
        )
    }

    return VilkårsoppsummeringResponse(
        avklaringsbehov = map { behov ->
            AvklaringsbehovVurderingerDto(
                avklaringsbehovKode = behov.avklaringsbehovKode,
                kvalitetssikretAv = behov.kvalitetssikretAv.tilDto(),
                besluttetAv = behov.besluttetAv.tilDto(),
                vurderinger = behov.vurderinger.map { periode ->
                    PeriodevurderingDto(
                        fom = periode.fom,
                        tom = periode.tom,
                        status = periode.status,
                        innhold = periode.innhold,
                        vurdertIDenneBehandlingen = periode.vurdertIDenneBehandlingen,
                        vurdertAv = periode.vurdertAv.tilDto(),
                        tidligereVurderinger = periode.tidligereVurderinger.map {
                            TidligerePeriodevurderingDto(
                                fom = it.fom,
                                tom = it.tom,
                                status = it.status,
                                innhold = it.innhold,
                                vurdertAv = it.vurdertAv.tilDto()
                            )
                        }
                    )
                }
            )
        }
    )
}

private class AnsattNavnOgEnhet(val navn: String?, val enhet: String?) {
    override fun toString() = "AnsattNavnOgEnhet"
}
