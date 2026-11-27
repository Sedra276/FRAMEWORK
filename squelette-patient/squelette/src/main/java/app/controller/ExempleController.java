package app.controller;

import app.model.Exemple;
import app.service.ExempleService;
import app.util.MetierException;
import app.util.Roles;
import app.util.Vues;
import mg.itu.annotation.Auth;
import mg.itu.annotation.Controller;
import mg.itu.annotation.Singleton;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;
import mg.itu.http.MapFile;
import mg.itu.http.MapSession;
import mg.itu.view.ModelAndView;

/**
 * CONTROLEUR type (CRUD) - a copier pour chaque module :
 *   liste (GET)  -> nouveau (GET) / modifier (GET) -> enregistrer (POST) -> redirect liste
 *   supprimer (POST)
 * Mince : pas de SQL, pas de regle metier (c'est le service).
 * @Singleton : une seule instance -> aucun etat utilisateur dans les attributs.
 * @Auth sur la classe : toutes les actions exigent d'etre connecte ;
 * une @Auth sur une methode remplace celle de la classe.
 */
@Controller
@Singleton
@Auth(roles = {Roles.ADMIN})
public class ExempleController {

    private final ExempleService service = new ExempleService();

    @UrlMapping(url = "/exemple/liste", method = HttpMethode.GET)
    public ModelAndView liste(String q) {

        ModelAndView mv = new ModelAndView("exemple/liste");
        mv.addObject("exemples", service.rechercher(q));
        mv.addObject("q", q == null ? "" : q);

        return mv;
    }

    @UrlMapping(url = "/exemple/nouveau", method = HttpMethode.GET)
    public ModelAndView nouveau() {

        return form(new Exemple(), null);
    }

    @UrlMapping(url = "/exemple/modifier", method = HttpMethode.GET)
    public ModelAndView modifier(int id, MapSession session) {

        Exemple e = service.findById(id);

        if (e == null) {
            return Vues.redirect("/exemple/liste", session, "Element introuvable.");
        }

        return form(e, null);
    }

    /** Formulaire multipart : champs "exemple.nom"... -> objet Exemple ;
     *  champ "fichier" -> MapFile. */
    @UrlMapping(url = "/exemple/enregistrer", method = HttpMethode.POST)
    public ModelAndView enregistrer(Exemple exemple, MapFile fichier, MapSession session) {

        int id;

        try {
            id = service.enregistrer(exemple);
        } catch (MetierException e) {
            return form(exemple, e.getMessage());
        }

        String message = "Enregistre.";

        try {
            service.enregistrerFichier(id, fichier);
        } catch (MetierException e) {
            message = "Enregistre, mais " + e.getMessage();
        }

        return Vues.redirect("/exemple/liste", session, message);
    }

    /** Exemple de restriction par role sur une seule action. */
    @UrlMapping(url = "/exemple/supprimer", method = HttpMethode.POST)
    @Auth(roles = {Roles.ADMIN})
    public ModelAndView supprimer(int id, MapSession session) {

        try {
            service.supprimer(id);
            return Vues.redirect("/exemple/liste", session, "Supprime.");
        } catch (MetierException e) {
            return Vues.redirect("/exemple/liste", session, e.getMessage());
        }
    }

    private ModelAndView form(Exemple e, String erreur) {

        ModelAndView mv = new ModelAndView("exemple/form");
        mv.addObject("exemple", e);
        mv.addObject("erreur", erreur);

        return mv;
    }
}
