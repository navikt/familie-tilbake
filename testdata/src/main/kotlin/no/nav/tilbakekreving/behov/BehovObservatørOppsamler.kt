package no.nav.tilbakekreving.behov

import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse

class BehovObservatørOppsamler() : BehovObservatør {
    val behovListe = mutableListOf<Behov>()

    override fun håndter(
        behov: FagsysteminfoBehov,
    ) {
        behovListe.add(behov)
    }

    override fun håndter(
        behov: BrukerinfoBehov,
    ) {
        behovListe.add(behov)
    }

    override fun håndter(behov: IverksettelseBehov) {
        behovListe.add(behov)
    }

    override fun håndter(behov: JournalførBrevBehov<*>) {
        behovListe.add(behov)
    }

    override fun håndter(behov: DistribuerJournalpostBehov) {
        behovListe.add(behov)
    }

    override fun håndter(behov: KravgrunnlagForRevurderingBehov) {
        behovListe.add(behov)
    }

    fun journalføringBehov(brevtype: Brevtype): List<JournalførBrevBehov<*>> {
        return behovListe.filterIsInstance<JournalførBrevBehov<*>>().filter { it.brevtype == brevtype }
    }

    fun journalføringEventFor(): JournalførBrevHendelse {
        return behovListe.filterIsInstance<JournalførBrevBehov<*>>().last().let {
            JournalførBrevHendelse(
                behandlingId = it.behandlingId,
                journalpostId = "",
                dokumentInfoId = "",
                brevId = it.brevId,
                brevtype = it.brevtype,
            )
        }
    }

    fun distribuerHendelseFor(): DistribuerJournalpostHendelse {
        return behovListe.filterIsInstance<DistribuerJournalpostBehov>().last().let {
            DistribuerJournalpostHendelse(
                journalpostId = "",
                dokumentInfoId = "",
                brevId = it.brevId,
                brevtype = it.brevtype,
            )
        }
    }
}
