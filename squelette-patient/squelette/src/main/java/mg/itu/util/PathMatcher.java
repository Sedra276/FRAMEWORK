package mg.itu.util;

import java.util.HashMap;
import java.util.Map;

import mg.itu.http.HttpMethode;
import mg.itu.mapping.Mapping;
import mg.itu.mapping.UrlMethode;

/**
 * Variables de chemin : @UrlMapping(url = "/patient/{id}").
 *
 * Appele SEULEMENT quand aucune URL exacte ne correspond (une URL exacte
 * comme /patient/liste gagne toujours sur /patient/{id}).
 * Chaque {nom} capture UN segment (sans "/"). Les valeurs captees sont
 * ajoutees aux parametres de la requete : le binding existant les donne
 * donc a la methode par le NOM du parametre (int id, String code...).
 * Si plusieurs modeles correspondent, celui qui a le plus de segments
 * fixes gagne.
 */
public class PathMatcher {

    public static class Resultat {

        private final Mapping mapping;
        private final Map<String, String> variables;

        Resultat(Mapping mapping, Map<String, String> variables) {
            this.mapping = mapping;
            this.variables = variables;
        }

        public Mapping getMapping() {
            return mapping;
        }

        public Map<String, String> getVariables() {
            return variables;
        }
    }

    private PathMatcher() {
    }

    /** null si aucun modele ne correspond. */
    public static Resultat trouver(
            String chemin,
            HttpMethode methode,
            Map<UrlMethode, Mapping> mappings) {

        String[] segments = decouper(chemin);

        Resultat meilleur = null;
        int meilleurScore = -1;

        for (Map.Entry<UrlMethode, Mapping> e : mappings.entrySet()) {

            UrlMethode cle = e.getKey();

            if (cle.getMethode() != methode || !cle.getUrl().contains("{")) {
                continue;
            }

            String[] modele = decouper(cle.getUrl());

            if (modele.length != segments.length) {
                continue;
            }

            Map<String, String> variables = new HashMap<>();
            int fixes = 0;
            boolean ok = true;

            for (int i = 0; i < modele.length && ok; i++) {

                if (estVariable(modele[i])) {

                    if (segments[i].isEmpty()) {
                        ok = false;
                    } else {
                        variables.put(
                                modele[i].substring(1, modele[i].length() - 1),
                                segments[i]);
                    }

                } else if (modele[i].equals(segments[i])) {
                    fixes++;
                } else {
                    ok = false;
                }
            }

            if (ok && fixes > meilleurScore) {
                meilleur = new Resultat(e.getValue(), variables);
                meilleurScore = fixes;
            }
        }

        return meilleur;
    }

    private static boolean estVariable(String segment) {
        return segment.length() > 2
                && segment.startsWith("{")
                && segment.endsWith("}");
    }

    private static String[] decouper(String chemin) {
        return chemin.split("/", -1);
    }
}
