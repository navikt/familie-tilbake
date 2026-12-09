package no.nav.tilbakekreving.brev.informasjonsbrev

import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Dokument
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Filtype
import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.InfobrevData
import no.nav.tilbakekreving.integrasjoner.pdfGen.PdfGenClient
import no.nav.tilbakekreving.kontrakter.frontend.models.BrevmottakerDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedavsnittInformasjonsbrevDto
import no.nav.tilbakekreving.kontrakter.frontend.models.InformasjonsbrevDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RentekstElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SignaturAutomatiskDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UnderavsnittElementDto
import org.springframework.stereotype.Service
import java.time.format.DateTimeFormatter
import java.util.Locale

@Service
class InformasjonsbrevService(
    private val pdfGenClient: PdfGenClient,
) {
    fun lagInformasjonsbrev(brev: Brevdata<InfobrevData>): Dokument {
        return Dokument(
            dokument = pdfGenClient.hentPdfForInformasjonsbrev(hentInformasjonsbrevData(brev.bruker.tilBrevmottakerDto(), brev.data)),
            filtype = Filtype.PDFA,
            filnavn = "informasjonsbrev.pdf",
            tittel = brev.data.tittel,
            dokumenttype = null,
        )
    }

    companion object {
        private val DATOFORMAT = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.of("nb"))

        fun hentInformasjonsbrevData(
            brevmottaker: BrevmottakerDto,
            infobrevData: InfobrevData,
        ): InformasjonsbrevDataDto {
            return InformasjonsbrevDataDto(
                hovedavsnitt = HovedavsnittInformasjonsbrevDto(
                    tittel = infobrevData.tittel,
                    innhold = infobrevData.innhold,
                ),
                underavsnitt = infobrevData.underavsnitt.map { avsnitt ->
                    UnderavsnittElementDto(
                        tittel = avsnitt.tittel,
                        underavsnitt = avsnitt.avsnitt.map(::RentekstElementDto),
                    )
                },
                brevGjelder = brevmottaker,
                signatur = SignaturAutomatiskDto(enhetNavn = infobrevData.enhetNavn),
                sendtDato = DATOFORMAT.format(infobrevData.sendtDato),
                saksnummer = infobrevData.tilbakekrevingId,
            )
        }
    }
}
