package no.nav.tilbakekreving.behov

interface BehovObservatør {
    fun håndter(
        behov: FagsysteminfoBehov,
    )

    fun håndter(
        behov: VarselbrevJournalføringBehov,
    )

    fun håndter(
        behov: BrukerinfoBehov,
    )

    fun håndter(behov: IverksettelseBehov)

    fun håndter(behov: VedtaksbrevJournalføringBehov)

    fun håndter(behov: InfobrevJournalføringBehov)

    fun håndter(behov: DistribuerJournalpostBehov)

    fun håndter(behov: KravgrunnlagForRevurderingBehov)
}
