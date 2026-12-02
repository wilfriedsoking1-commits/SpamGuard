package com.supptic.spamguard.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Tests unitaires JVM (sans émulateur) sur la confiance affichée.
 *
 * <p>Ils garantissent que l'écran d'analyse et l'historique appliquent la
 * même convention : confiance de la classe prédite, bornée à [0, 100].</p>
 */
public class ConfianceTest {

    @Test
    public void reponse_confiance_spam_9927() {
        ReponseAnalyse reponse = new ReponseAnalyse();
        reponse.setSpam(true);
        reponse.setProbabiliteSpam(0.9927);
        assertEquals(99, reponse.getConfiance());
    }

    @Test
    public void reponse_confiance_bornee() {
        ReponseAnalyse reponse = new ReponseAnalyse();
        reponse.setProbabiliteSpam(1.5);
        assertEquals(100, reponse.getConfiance());
        reponse.setProbabiliteSpam(-0.3);
        assertEquals(0, reponse.getConfiance());
    }

    @Test
    public void analyse_confiance_ham_3_pourcent() {
        // Un ham dont la probabilité de spam est 0,03 doit afficher 3 %.
        Analyse analyse = new Analyse("texte", false, "ham", 0.03, 0L);
        assertEquals(3, analyse.getConfiance());
    }

    @Test
    public void sante_response_isOk() {
        SanteResponse sante = new SanteResponse();
        sante.setStatut("ok");
        assertEquals(true, sante.isOk());
        sante.setStatut("KO");
        assertEquals(false, sante.isOk());
    }
}
