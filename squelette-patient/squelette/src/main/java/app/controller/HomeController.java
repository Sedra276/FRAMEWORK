package app.controller;

import app.util.Vues;
import mg.itu.annotation.Controller;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;
import mg.itu.http.MapSession;
import mg.itu.view.ModelAndView;

/** Page d'accueil publique : aiguille vers /dashboard ou /login. */
@Controller
public class HomeController {

    @UrlMapping(url = "/", method = HttpMethode.GET)
    public ModelAndView accueil(MapSession session) {

        return Vues.redirect(session.has("utilisateur") ? "/dashboard" : "/login");
    }
}
