package no.nav.tilbakekreving.brev.varselbrev

import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.should
import io.kotest.matchers.shouldBe
import no.nav.tilbakekreving.KlokkeStub
import no.nav.tilbakekreving.SystemKlokke
import no.nav.tilbakekreving.Testdata
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster.OPPLYSNINGER_SOM_HAR_BETYDNING
import no.nav.tilbakekreving.brev.vedtaksbrev.varselbrevInfo
import no.nav.tilbakekreving.e2e.KravgrunnlagGenerator
import no.nav.tilbakekreving.e2e.TilbakekrevingE2EBase
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.kontrakter.frontend.models.AvsnittUpdateItemDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedavsnittDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedavsnittUpdateDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RentekstElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SignaturDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VarselbrevRedigerbareDataUpdateDto
import no.nav.tilbakekreving.kontrakter.ytelse.FagsystemDTO
import no.nav.tilbakekreving.test.januar
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.util.UUID

class NyVarselbrevServiceTest : TilbakekrevingE2EBase() {
    @Autowired
    lateinit var nyVarselbrevService: NyVarselbrevService

    @Autowired
    lateinit var varselbrevDataRepository: VarselbrevDataRepository

    private val expectedSignatur = SignaturDto(
        enhetNavn = "NAV Arbeid og Ytelser",
        ansvarligSaksbehandler = "Bob Burger",
        besluttendeSaksbehandler = null,
    )

    @Test
    fun `det finnes ingen lagrede felter i vedtaksbrev`() {
        val varselbrevInfo = varselbrevInfo()
        nyVarselbrevService.hentVarselbrevData(lagBehandlingId(), varselbrevInfo).should {
            it.hovedavsnitt shouldBe HovedavsnittDto(
                tittel = "Nav vurderer om du må betale tilbake arbeidsavklaringspenger",
                forklaring = Forklaringstekster.VARSELBREV_HOVEDAVSNITT_FORKLARING,
                underavsnitt = listOf(
                    RentekstElementDto(
                        tekst = "Dette er et varsel om at vi vurderer om du må betale tilbake beløpet. Før vi avgjør dette, kan du uttale deg i saken. Hvis du ønsker å uttale deg, må du gjøre det innen utløpet av 20. januar 2022.",
                    ),
                    RentekstElementDto(
                        tekst = "Vi understreker at dette brevet ikke et et vedtak om tilbakebetaling.",
                    ),
                ),
                hjemler = "Dette går fram av folketrygdloven §§ 22-15 og 22-17a.",
            )
            it.signatur shouldBe expectedSignatur
            it.avsnitt!![0].tittel shouldBe "Dette legger vi vekt på i vurderingen vår"
            it.avsnitt!![0].forklaring shouldBe ""
            it.avsnitt!![0].meldingerTilSaksbehandler shouldBe emptyList()
            it.avsnitt!![0].underavsnitt shouldBe listOf(
                RentekstElementDto(
                    tekst = "For å avgjøre om vi kan kreve tilbake beløpet, må vi vurdere\n" +
                        "   •  om du forstod eller burde ha forstått at beløpet du fikk utbetalt, var feil\n" +
                        "   •  om du forsettlig (med vilje) eller uaktsomt (uforsvarlig) har forårsaket utbetalingen ved å gi feil eller mangelfull informasjon\n",
                ),
                RentekstElementDto(
                    tekst = "Hvis resultatet blir at vi kan kreve tilbake beløpet, må vi vurdere om du skal betale tilbake hele eller deler av beløpet. Da legger vi blant annet vekt på\n" +
                        "   •  om det er du eller Nav som har skyld i feilutbetalingen\n" +
                        "   •  hvor lang tid det har gått siden arbeidsavklaringspenger ble feilutbetalt\n" +
                        "   •  hvor stort det feilutbetalte beløpet er\n",
                ),
                RentekstElementDto("Dette går fram av folketrygdloven §§ 22-15 og 22-17a."),
            )

            it.avsnitt!![1].tittel shouldBe "Dette er opplysningene som har betydning for vurderingen"
            it.avsnitt!![1].forklaring shouldBe OPPLYSNINGER_SOM_HAR_BETYDNING
            it.avsnitt!![1].meldingerTilSaksbehandler shouldBe emptyList()
            it.avsnitt!![1].underavsnitt shouldBe emptyList()
        }
    }

    @Test
    fun `fletter inn lagrede felter i varselbrev-data`() {
        val behandlingId = lagBehandlingId()
        val varselbrevInfo = varselbrevInfo()

        nyVarselbrevService.oppdaterVarselbrevData(
            behandlingId = behandlingId,
            data = VarselbrevRedigerbareDataUpdateDto(
                hovedavsnitt = HovedavsnittUpdateDto(
                    tittel = "Nav vurderer om du må betale tilbake arbeidsavklaringspenger",
                    underavsnitt = listOf(
                        RentekstElementDto("Vi varsler at du fikk masse penger fordi du løy om at du var fattig"),
                    ),
                ),
                avsnitt = listOf(
                    AvsnittUpdateItemDto(
                        tittel = "Dette er opplysningene som har betydning for vurderingen",
                        id = UUID.randomUUID(),
                        underavsnitt = listOf(
                            RentekstElementDto(
                                tekst = "Du må si sannheten",
                            ),
                        ),
                    ),
                ),
            ),
            varselbrevinfo = varselbrevInfo.data,
            klokke = SystemKlokke,
        )

        nyVarselbrevService.hentVarselbrevData(behandlingId, varselbrevInfo).should {
            it.hovedavsnitt shouldBe HovedavsnittDto(
                tittel = "Nav vurderer om du må betale tilbake arbeidsavklaringspenger",
                forklaring = Forklaringstekster.VARSELBREV_HOVEDAVSNITT_FORKLARING,
                underavsnitt = listOf(
                    RentekstElementDto(
                        tekst = "Vi varsler at du fikk masse penger fordi du løy om at du var fattig",
                    ),
                    RentekstElementDto(
                        tekst = "Dette er et varsel om at vi vurderer om du må betale tilbake beløpet. Før vi avgjør dette, kan du uttale deg i saken. Hvis du ønsker å uttale deg, må du gjøre det innen utløpet av 20. januar 2022.",
                    ),
                    RentekstElementDto(
                        tekst = "Vi understreker at dette brevet ikke et et vedtak om tilbakebetaling.",
                    ),
                ),
                hjemler = "Dette går fram av folketrygdloven §§ 22-15 og 22-17a.",
            )
            it.signatur shouldBe expectedSignatur
            it.avsnitt!![0].tittel shouldBe "Dette legger vi vekt på i vurderingen vår"
            it.avsnitt!![0].forklaring shouldBe ""
            it.avsnitt!![0].meldingerTilSaksbehandler shouldBe emptyList()
            it.avsnitt!![0].underavsnitt shouldBe listOf(
                RentekstElementDto(
                    tekst = "For å avgjøre om vi kan kreve tilbake beløpet, må vi vurdere\n" +
                        "   •  om du forstod eller burde ha forstått at beløpet du fikk utbetalt, var feil\n" +
                        "   •  om du forsettlig (med vilje) eller uaktsomt (uforsvarlig) har forårsaket utbetalingen ved å gi feil eller mangelfull informasjon\n",
                ),
                RentekstElementDto(
                    tekst = "Hvis resultatet blir at vi kan kreve tilbake beløpet, må vi vurdere om du skal betale tilbake hele eller deler av beløpet. Da legger vi blant annet vekt på\n" +
                        "   •  om det er du eller Nav som har skyld i feilutbetalingen\n" +
                        "   •  hvor lang tid det har gått siden arbeidsavklaringspenger ble feilutbetalt\n" +
                        "   •  hvor stort det feilutbetalte beløpet er\n",
                ),
                RentekstElementDto("Dette går fram av folketrygdloven §§ 22-15 og 22-17a."),
            )

            it.avsnitt!![1].tittel shouldBe "Dette er opplysningene som har betydning for vurderingen"
            it.avsnitt!![1].forklaring shouldBe OPPLYSNINGER_SOM_HAR_BETYDNING
            it.avsnitt!![1].meldingerTilSaksbehandler shouldBe emptyList()
            it.avsnitt!![1].underavsnitt shouldBe listOf(
                RentekstElementDto(
                    tekst = "Du må si sannheten",
                ),
            )
        }
    }

    @Test
    fun `Oppdatering av varselbrev oppdaterer sistOppdatert`() {
        val klokke = KlokkeStub(1.januar(2026))
        val behandlingId = lagBehandlingId()
        val info = varselbrevInfo()
        val førsteData = VarselbrevRedigerbareDataUpdateDto(
            hovedavsnitt = HovedavsnittUpdateDto(
                tittel = "Nav vurderer om du må betale tilbake arbeidsavklaringspenger",
                underavsnitt = listOf(RentekstElementDto("Første tekst")),
            ),
            avsnitt = emptyList(),
        )
        nyVarselbrevService.oppdaterVarselbrevData(behandlingId, førsteData, info.data, klokke)
        val førOppdatering = nyVarselbrevService.hentVarselbrevData(behandlingId, info)

        val sisteData = førsteData.copy(
            hovedavsnitt = førsteData.hovedavsnitt.copy(
                underavsnitt = listOf(RentekstElementDto("Siste tekst")),
            ),
        )
        klokke.settTid(2.januar(2026))
        val oppdatert = nyVarselbrevService.oppdaterVarselbrevData(behandlingId, sisteData, info.data, klokke)
        val hentet = nyVarselbrevService.hentVarselbrevData(behandlingId, info)

        hentet.hovedavsnitt.underavsnitt.first() shouldBe RentekstElementDto("Siste tekst")
        hentet.sistOppdatert shouldBe oppdatert.sistOppdatert
        hentet.sistOppdatert shouldBeGreaterThan førOppdatering.sistOppdatert
    }

    private fun lagBehandlingId(): UUID {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        sendKravgrunnlagOgAvventLesing(
            kravgrunnlag = KravgrunnlagGenerator.forTilleggsstønader(
                fagsystemId = fagsystemId,
            ),
        )
        fagsystemIntegrasjonService.håndter(Ytelse.Tilleggsstønad, Testdata.fagsysteminfoSvar(fagsystemId, utvidPerioder = emptyList()))

        return tilbakekreving(FagsystemDTO.TS, fagsystemId).shouldNotBeNull().nåværendeBehandlingId()
    }
}
