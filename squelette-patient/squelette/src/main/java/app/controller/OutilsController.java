package app.controller;

import app.util.Roles;
import mg.itu.annotation.Auth;
import mg.itu.annotation.Controller;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;
import mg.itu.http.MapSession;
import mg.itu.view.ModelAndView;

/** Pages de test des sprints 9 et 11. */
@Controller
@Auth(roles = {Roles.ADMIN})
public class OutilsController {

    /** Sprint 9 : ouvrir dans 2 navigateurs, chacun a son compteur et son id. */
    @UrlMapping(url = "/outils/session", method = HttpMethode.GET)
    public ModelAndView session(MapSession session) {

        Integer n = session.get("visites", Integer.class);
        n = n == null ? 1 : n + 1;
        session.set("visites", n);

        ModelAndView mv = new ModelAndView("outils/session");
        mv.addObject("sessionId", session.getId());
        mv.addObject("visites", n);
        mv.addObject("utilisateur", session.get("utilisateur"));
        mv.addObject("role", session.get("role"));

        return mv;
    }

    /** Sprint 11 : sans @Singleton, nouvelle instance a chaque requete :
     *  le compteur vaut toujours 1. */
    private int compteur;

    @UrlMapping(url = "/outils/compteur-requete", method = HttpMethode.GET)
    public String compteurParRequete() {
        compteur++;
        return "Controleur NON singleton - compteur = " + compteur + " (toujours 1)";
    }
}
