package no.nav.tilbakekreving.brev

import io.kotest.inspectors.forOne
import io.kotest.inspectors.forSingle
import io.kotest.matchers.should
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import no.nav.tilbakekreving.behov.BehovObservatørOppsamler
import no.nav.tilbakekreving.behov.DistribuerJournalpostBehov
import no.nav.tilbakekreving.behov.JournalførBrevBehov
import no.nav.tilbakekreving.breeeev.mottaker.Addresse
import no.nav.tilbakekreving.breeeev.mottaker.BrevmottakereForDistribusjon
import no.nav.tilbakekreving.breeeev.mottaker.Hovedmottaker
import no.nav.tilbakekreving.breeeev.mottaker.Tilleggsmottaker
import no.nav.tilbakekreving.fatteVedtak
import no.nav.tilbakekreving.hendelse.Påminnelse
import no.nav.tilbakekreving.iverksettelse
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.nåværendeBehandlingId
import no.nav.tilbakekreving.saksbehandlerContext
import no.nav.tilbakekreving.systemContext
import no.nav.tilbakekreving.test.januar
import no.nav.tilbakekreving.tilbakekrevingTilBehandling
import no.nav.tilbakekreving.tilstand.Avsluttet
import no.nav.tilbakekreving.tilstand.DistribuerVedtak
import no.nav.tilbakekreving.tilstand.JournalførVedtak
import no.nav.tilbakekreving.vurderAlleSteg
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.util.UUID

class BrevmottakerTest {
    @Test
    fun `vedtaksbrev til bruker og verge journalføres og distribueres til begge før behandlingen avsluttes`() {
        val behovOppsamler = BehovObservatørOppsamler()
        val verge = Tilleggsmottaker.VergeMedManuellAddresse("Verge Vergesen", Addresse.Norsk(UUID.randomUUID(), "Vergeveien 1", "0150"))
        val tilbakekreving = tilbakekrevingTilBehandling()
        tilbakekreving.brevmottakere.oppdaterTilleggsmottaker(saksbehandlerContext(), verge)
        tilbakekreving.vurderAlleSteg(saksbehandlerContext(), 1.januar(2021) til 31.januar(2021))
        tilbakekreving.foreslåVedtak(
            tilbakekreving.nåværendeBehandlingId(),
            BrevmottakereForDistribusjon(sendesTilMottaker = true, sendesTilTilleggsmottaker = true),
            saksbehandlerContext(),
        )
        tilbakekreving.fatteVedtak()
        tilbakekreving.håndter(iverksettelse(), systemContext(behovObservatør = behovOppsamler))
        tilbakekreving.tilstand shouldBe JournalførVedtak

        behovOppsamler.behovListe.filterIsInstance<JournalførBrevBehov<*>>().single().forsendelser.should { forsendelser ->
            forsendelser.forOne {
                it.mottaker.shouldBeInstanceOf<Hovedmottaker.FolkeregistrertAddresse>()
            }
            forsendelser.forOne {
                it.mottaker.shouldBeInstanceOf<Tilleggsmottaker.VergeMedManuellAddresse>()
            }
        }
        tilbakekreving.håndter(behovOppsamler.journalføringEventFor("journalpost-1", "dokument-1"), systemContext(behovObservatør = behovOppsamler))
        tilbakekreving.tilstand shouldBe JournalførVedtak

        tilbakekreving.håndter(Påminnelse(LocalDateTime.now()), systemContext(behovObservatør = behovOppsamler))
        behovOppsamler.behovListe.filterIsInstance<JournalførBrevBehov<*>>()[1].forsendelser.should { forsendelser ->
            forsendelser.forSingle {
                it.mottaker.shouldBeInstanceOf<Tilleggsmottaker.VergeMedManuellAddresse>()
            }
        }
        tilbakekreving.håndter(behovOppsamler.journalføringEventFor("journalpost-2", "dokument-2"), systemContext(behovObservatør = behovOppsamler))

        tilbakekreving.tilstand shouldBe DistribuerVedtak

        behovOppsamler.behovListe.filterIsInstance<DistribuerJournalpostBehov>().single().forsendelser.forOne {
            it.journalpostId shouldBe "journalpost-1"
            it.dokumentInfoId shouldBe "dokument-1"
        }
        behovOppsamler.behovListe.filterIsInstance<DistribuerJournalpostBehov>().single().forsendelser.forOne {
            it.journalpostId shouldBe "journalpost-2"
            it.dokumentInfoId shouldBe "dokument-2"
        }
        tilbakekreving.håndter(behovOppsamler.distribuerHendelseFor("journalpost-1"), systemContext())
        tilbakekreving.tilstand shouldBe DistribuerVedtak

        tilbakekreving.håndter(Påminnelse(LocalDateTime.now()), systemContext(behovObservatør = behovOppsamler))
        behovOppsamler.behovListe.filterIsInstance<DistribuerJournalpostBehov>()[1].forsendelser.forSingle {
            it.journalpostId shouldBe "journalpost-2"
            it.dokumentInfoId shouldBe "dokument-2"
        }

        tilbakekreving.håndter(behovOppsamler.distribuerHendelseFor("journalpost-2"), systemContext())
        tilbakekreving.tilstand shouldBe Avsluttet
    }
}
