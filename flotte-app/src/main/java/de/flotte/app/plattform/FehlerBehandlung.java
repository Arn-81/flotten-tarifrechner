package de.flotte.app.plattform;

import java.util.List;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Einheitliche Fehlerantworten der Anwendung. */
@RestControllerAdvice(basePackages = "de.flotte.app")
public class FehlerBehandlung {

    @ExceptionHandler(Fehler.Unzulaessig.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Fehler unzulaessig(Fehler.Unzulaessig e) {
        return new Fehler(e.getMessage(), e.meldungen());
    }

    @ExceptionHandler(Fehler.NichtGefunden.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    Fehler nichtGefunden(Fehler.NichtGefunden e) {
        return new Fehler(e.getMessage(), List.of());
    }

    @ExceptionHandler(Fehler.Konflikt.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Fehler konflikt(Fehler.Konflikt e) {
        return new Fehler(e.getMessage(), List.of());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Fehler gleichzeitigGeaendert(OptimisticLockingFailureException e) {
        return new Fehler("Der Datensatz wurde inzwischen von jemand anderem geändert. Bitte neu laden.", List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    Fehler keinRecht(AccessDeniedException e) {
        return new Fehler("Dafür fehlt die Berechtigung.", List.of());
    }
}
