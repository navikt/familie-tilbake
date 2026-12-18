package no.nav.tilbakekreving.brev

import io.kotest.matchers.shouldBe
import no.nav.tilbakekreving.HistorikkStub.Companion.fakeReferanse
import no.nav.tilbakekreving.KlokkeStub
import no.nav.tilbakekreving.defaultFeatures
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentInfoDto
import no.nav.tilbakekreving.kravgrunnlag
import no.nav.tilbakekreving.standardBrevmottakere
import no.nav.tilbakekreving.test.FellesTestdata.SAKSBEHANDLER_IDENT
import no.nav.tilbakekreving.test.januar
import org.junit.jupiter.api.Test
import java.util.UUID

class BrevHistorikkTest {
    @Test
    fun `tom brevhistorikk`() {
        BrevHistorikk(mutableListOf()).alleSendteVedtaksbrev() shouldBe emptyList()
    }

    @Test
    fun `varselbrev og flere vedtaksbrev i samme historikk når kun vedtaksbrev hentes`() {
        val klokke = KlokkeStub(10.januar(2025))
        val varselbrev = Varselbrev.opprett(
            ansvarligSaksbehandlerIdent = SAKSBEHANDLER_IDENT,
            kravgrunnlag = fakeReferanse(kravgrunnlag()),
            varseltekstFraSaksbehandler = "",
            brevmottakere = standardBrevmottakere(),
            features = defaultFeatures(),
            klokke = klokke,
        )
        val historikk = BrevHistorikk(mutableListOf())
        historikk.lagre(varselbrev)
        historikk.lagre(
            Vedtaksbrev(
                id = UUID.randomUUID(),
                forsendelser = Forsendelser(
                    hovedforsendelse = Forsendelse.TilBruker(UUID.randomUUID(), Forsendelse.Journalpost("journalpost-vedtak-1", "dokument-vedtak-1"), false),
                    tilleggsforsendelse = null,
                ),
                sendtTid = 11.januar(2025),
                opprettet = 11.januar(2025).atStartOfDay(),
                vedtaksbrevType = Vedtaksbrev.Vedtaksbrevtype.FØRSTEGANG,
            ),
        )
        historikk.lagre(
            Vedtaksbrev(
                id = UUID.randomUUID(),
                forsendelser = Forsendelser(
                    hovedforsendelse = Forsendelse.TilBruker(UUID.randomUUID(), Forsendelse.Journalpost("journalpost-vedtak-2", "dokument-vedtak-2"), false),
                    tilleggsforsendelse = null,
                ),
                sendtTid = 12.januar(2025),
                opprettet = 12.januar(2025).atStartOfDay(),
                vedtaksbrevType = Vedtaksbrev.Vedtaksbrevtype.FØRSTEGANG,
            ),
        )
        historikk.lagre(Vedtaksbrev.opprett(klokke, Vedtaksbrev.Vedtaksbrevtype.FØRSTEGANG, standardBrevmottakere()))

        historikk.alleSendteVedtaksbrev() shouldBe listOf(
            DokumentInfoDto(
                brevSendt = 11.januar(2025),
                journalpostId = "journalpost-vedtak-1",
                dokumentId = "dokument-vedtak-1",
            ),
            DokumentInfoDto(
                brevSendt = 12.januar(2025),
                journalpostId = "journalpost-vedtak-2",
                dokumentId = "dokument-vedtak-2",
            ),
        )
    }

    @Test
    fun `brev som mangler begge dokumentreferansene`() {
        val historikk = BrevHistorikk(mutableListOf())
        historikk.lagre(Vedtaksbrev.opprett(KlokkeStub(10.januar(2025)), Vedtaksbrev.Vedtaksbrevtype.FØRSTEGANG, standardBrevmottakere()))

        historikk.alleSendteVedtaksbrev() shouldBe emptyList()
    }
}
