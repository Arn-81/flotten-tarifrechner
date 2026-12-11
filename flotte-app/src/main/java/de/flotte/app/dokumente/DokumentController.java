package de.flotte.app.dokumente;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.app.angebot.AnfrageController.DokumentZeile;
import de.flotte.app.plattform.Audit;

/** Dokumente erzeugen und herunterladen. */
@RestController
@RequestMapping("/api")
public class DokumentController {

    private final DokumentDienst dienst;
    private final Audit audit;

    public DokumentController(DokumentDienst dienst, Audit audit) {
        this.dienst = dienst;
        this.audit = audit;
    }

    /** @param angebote IDs der aufzunehmenden Angebote; leer = alle aktiven */
    public record Auswahl(List<Long> angebote) {
    }

    @PostMapping("/anfragen/{id}/dokumente")
    @PreAuthorize("hasAuthority('SACHBEARBEITUNG')")
    @Transactional
    public List<DokumentZeile> erzeugen(@PathVariable Long id, @RequestBody(required = false) Auswahl auswahl) {
        List<Dokument> d = dienst.speichern(id, dienst.erzeugen(id, auswahl == null ? null : auswahl.angebote()));
        audit.ereignis("ANFRAGE", id, "DOKUMENT", d.stream().map(Dokument::getDateiname).toList().toString());
        return d.stream().map(DokumentZeile::von).toList();
    }

    @GetMapping("/dokumente/{id}")
    public ResponseEntity<byte[]> herunterladen(@PathVariable Long id) {
        Dokument d = dienst.laden(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(d.getDateiname(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(d.getMimeTyp()))
                .body(d.getInhalt());
    }
}
