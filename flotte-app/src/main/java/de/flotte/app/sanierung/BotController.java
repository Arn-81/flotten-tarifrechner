package de.flotte.app.sanierung;

import java.nio.charset.StandardCharsets;
import java.security.Principal;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Technische Schnittstelle fuer Bot Sandra (HTTP Basic, Rolle BOT). Der Bot holt den naechsten Vorgang im bisherigen
 * JSON-Format ab und liefert seine Rueckmeldung im bisherigen Rueckmeldeformat. Der Dateiweg ueber die Ordner bleibt
 * daneben bestehen.
 */
@RestController
@RequestMapping("/api/bot")
@PreAuthorize("hasAuthority('BOT')")
public class BotController {

    private final BotSchnittstelle bot;

    public BotController(BotSchnittstelle bot) {
        this.bot = bot;
    }

    /** Naechster Vorgang (200 mit JSON) oder 204, wenn nichts bereit ist. */
    @GetMapping(value = "/naechster", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> naechster(@RequestParam(required = false) String bot) {
        return this.bot.naechster(bot)
                .map(h -> ResponseEntity.ok().contentType(new MediaType("application", "json", StandardCharsets.UTF_8))
                        .body(h.getExportJson().getBytes(StandardCharsets.UTF_8)))
                .orElse(ResponseEntity.noContent().build());
    }

    @PostMapping(value = "/rueckmeldung", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BotSchnittstelle.Rueckmeldeergebnis> rueckmeldung(@RequestBody String json,
                                                                           Principal wer) {
        BotSchnittstelle.Rueckmeldeergebnis r = bot.rueckmeldung(json, "REST " + wer.getName(), wer.getName());
        return r.massnahmeId() == null && !r.ok() ? ResponseEntity.badRequest().body(r) : ResponseEntity.ok(r);
    }
}
