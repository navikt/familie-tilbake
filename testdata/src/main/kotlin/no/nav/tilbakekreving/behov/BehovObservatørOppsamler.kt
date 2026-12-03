package no.nav.tilbakekreving.behov

import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.VarselbrevJournalføringHendelse

class BehovObservatørOppsamler() : BehovObservatør {
    val behovListe = mutableListOf<Behov>()

    override fun håndter(
        behov: FagsysteminfoBehov,
    ) {
        behovListe.add(behov)
    }

    override fun håndter(
        behov: VarselbrevJournalføringBehov,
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

    override fun håndter(behov: VedtaksbrevJournalføringBehov) {
        behovListe.add(behov)
    }

    override fun håndter(behov: DistribuerJournalpostBehov) {
        behovListe.add(behov)
    }

    override fun håndter(behov: InfobrevJournalføringBehov) {
        behovListe.add(behov)
    }

    override fun håndter(behov: KravgrunnlagForRevurderingBehov) {
        behovListe.add(behov)
    }

    fun journalføringEventFor(): VarselbrevJournalføringHendelse {
        return VarselbrevJournalføringHendelse(
            journalpostId = "",
            dokumentInfoId = "",
            varselbrevId = (behovListe.last() as VarselbrevJournalføringBehov).info.id,
        )
    }

    fun distribuerHendelseFor(): DistribuerJournalpostHendelse {
        return DistribuerJournalpostHendelse(
            journalpostId = "",
            dokumentInfoId = "",
            brevId = (behovListe.last() as DistribuerJournalpostBehov).brevId,
            brevtype = Brevtype.VARSELBREV,
        )
    }
}
