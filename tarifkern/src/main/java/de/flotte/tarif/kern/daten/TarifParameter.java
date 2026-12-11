package de.flotte.tarif.kern.daten;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Niveau-Parameter einer Tarifversion (im Excel als Konstanten in Modul1). Indizes der Sparten: 1 = KH, 2 = KV,
 * 3 = KT (Index 0 unbenutzt, damit der Port der VBA-Logik dieselbe Zaehlung verwendet).
 */
public record TarifParameter(
        double[] grundbeitrag,
        double[] summand,
        double[] mindestAnhaenger,
        double[] mindestSonstige,
        double schutzbriefPkw,
        double schutzbriefLfw,
        double maximalNachlassStandard,
        double maximalNachlassAo,
        double maximalNachlassUnderwriter,
        double maximalNachlassSupervisor,
        double maximalNachlassFahrzeug,
        double zuschlagMietPkwNeugruendung,
        double versicherungsteuer,
        String versionsname) {

    static TarifParameter aus(JsonNode p) {
        return new TarifParameter(
                sparten(p.path("grundbeitrag")), sparten(p.path("summand")),
                sparten(p.path("mindestAnhaenger")), sparten(p.path("mindestSonstige")),
                p.path("schutzbriefPkw").asDouble(), p.path("schutzbriefLfw").asDouble(),
                p.path("maximalNachlass").path("standard").asDouble(),
                p.path("maximalNachlass").path("ao").asDouble(),
                p.path("maximalNachlass").path("underwriter").asDouble(),
                p.path("maximalNachlass").path("supervisor").asDouble(),
                p.path("maximalNachlassFahrzeug").asDouble(),
                p.path("zuschlagMietPkwNeugruendung").asDouble(),
                p.path("versicherungsteuer").asDouble(),
                p.path("versionsname").asText());
    }

    private static double[] sparten(JsonNode n) {
        return new double[] {0, n.path("KH").asDouble(), n.path("KV").asDouble(), n.path("KT").asDouble()};
    }
}
