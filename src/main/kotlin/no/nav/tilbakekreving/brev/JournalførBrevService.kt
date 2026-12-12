package no.nav.tilbakekreving.brev

import no.nav.familie.tilbake.kontrakter.dokarkiv.AvsenderMottaker
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.ArkiverDokumentRequest
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Dokument
import no.nav.familie.tilbake.kontrakter.journalpost.AvsenderMottakerIdType
import no.nav.familie.tilbake.log.SecureLog
import no.nav.familie.tilbake.log.callId
import no.nav.tilbakekreving.Toggle
import no.nav.tilbakekreving.behov.DokumentBuilder
import no.nav.tilbakekreving.behov.JournalførBrevBehov
import no.nav.tilbakekreving.behov.SpesifikkeBrevdata
import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.InfobrevData
import no.nav.tilbakekreving.breeeev.VarselbrevInfo
import no.nav.tilbakekreving.breeeev.VedtaksbrevInfo
import no.nav.tilbakekreving.brev.informasjonsbrev.InformasjonsbrevService
import no.nav.tilbakekreving.brev.varselbrev.ForhåndsvarselService
import no.nav.tilbakekreving.brev.varselbrev.NyVarselbrevService
import no.nav.tilbakekreving.brev.vedtaksbrev.NyVedtaksbrevService
import no.nav.tilbakekreving.config.FeatureService
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.integrasjoner.dokarkiv.DokarkivClient
import no.nav.tilbakekreving.integrasjoner.dokarkiv.domain.OpprettJournalpostResponse
import no.nav.tilbakekreving.pdf.dokumentbestilling.felles.Brevmottager
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class JournalførBrevService(
    private val dokarkivClient: DokarkivClient,
    private val forhåndsvarselService: ForhåndsvarselService,
    private val nyVarselbrevService: NyVarselbrevService,
    private val vedtaksbrevService: NyVedtaksbrevService,
    private val informasjonsbrevService: InformasjonsbrevService,
    private val features: FeatureService,
) : DokumentBuilder<Dokument> {
    fun <T : SpesifikkeBrevdata<T>> journalfør(behov: JournalførBrevBehov<T>): OpprettJournalpostResponse {
        val dokument = behov.brev.data.byggDokument(behov.brev, behov.behandlingId, this, behov.sporing)

        return dokarkivClient.opprettOgSendJournalpostRequest(
            arkiverDokument = ArkiverDokumentRequest(
                fnr = behov.brev.bruker.ident,
                forsøkFerdigstill = true,
                hoveddokumentvarianter = listOf(dokument),
                fagsakId = behov.brev.fagsakId,
                journalførendeEnhet = behov.journalførendeEnhet,
                eksternReferanseId = lagEksternReferanseId(
                    behov.behandlingId,
                    behov.brevtype,
                ),
                avsenderMottaker = AvsenderMottaker(
                    id = behov.brev.bruker.ident,
                    idType = AvsenderMottakerIdType.FNR,
                    navn = behov.brev.bruker.navn,
                ),
            ),
            fagsaksystem = behov.brev.ytelse.tilDokarkivFagsaksystem(),
            brevkode = behov.brev.ytelse.tilFagsystemDTO().name + "-TILB",
            tema = behov.brev.ytelse.tilTema(),
            dokuemntkategori = behov.brevtype.dokumentklasse,
            behandlingId = behov.behandlingId,
        )
    }

    private fun lagEksternReferanseId(
        behandlingId: UUID,
        brevtype: Brevtype,
    ): String {
        return "${behandlingId}_${brevtype.referanseNavn}_${Brevmottager.BRUKER.name.lowercase()}_${callId()}"
    }

    override fun byggVarselbrev(brev: Brevdata<VarselbrevInfo>, behandlingId: UUID, sporing: Sporing) =
        if (features.modellFeatures[Toggle.NyVarselbrev]) {
            nyVarselbrevService.lagVarselbrevDokument(brev, behandlingId)
        } else {
            forhåndsvarselService.lagForhåndsvarselDokument(brev, SecureLog.Context.fra(sporing), features.modellFeatures)
        }

    override fun byggVedtaksbrev(brev: Brevdata<VedtaksbrevInfo>, behandlingId: UUID, sporing: Sporing) =
        vedtaksbrevService.lagVedtaksbrevDokument(brev, behandlingId)

    override fun byggInfobrev(brev: Brevdata<InfobrevData>, behandlingId: UUID, sporing: Sporing) =
        informasjonsbrevService.lagInformasjonsbrev(brev)
}
