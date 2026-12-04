package app.controller;

import app.model.Utilisateur;
import app.service.AuthService;
import app.util.Vues;
import mg.itu.annotation.Controller;
import mg.itu.annotation.Singleton;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;
import mg.itu.http.MapSession;
import mg.itu.view.ModelAndView;

/** Pages publiques : login / logout. Les cles de session doivent etre
 *  celles declarees dans web.xml (auth-session-key, role-session-key). */
@Controller
@Singleton
public class AuthController {

    private final AuthService service = new AuthService();

    /** Seule destination de retour acceptee : une fiche patient (evite la redirection ouverte). */
    private static String retourValide(String retour) {

        return retour != null && retour.matches("/patient/fiche\\?id=\\d+") ? retour : null;
    }

    @UrlMapping(url = "/login", method = HttpMethode.GET)
    public ModelAndView formulaire(String retour, MapSession session) {

        String cible = retourValide(retour);

        if (session.has("utilisateur")) {
            return Vues.redirect(cible != null ? cible : "/dashboard");
        }

        ModelAndView mv = new ModelAndView("login");
        mv.addObject("retour", cible);

        return mv;
    }

    @UrlMapping(url = "/login", method = HttpMethode.POST)
    public ModelAndView connecter(String login, String motDePasse, String retour, MapSession session) {

        Utilisateur u = service.authentifier(login, motDePasse);

        if (u == null) {

            ModelAndView mv = new ModelAndView("login");
            mv.addObject("erreur", "Login ou mot de passe incorrect.");
            mv.addObject("login", login);
            mv.addObject("retour", retourValide(retour));

            return mv;
        }

        session.set("utilisateur", u.getLogin());   // auth-session-key
        session.set("role", u.getRole());           // role-session-key
        session.set("nom", u.getNom());
        session.set("patientId", u.getPatientId()); // null pour les non-patients (cle supprimee)

        String cible = retourValide(retour);

        return Vues.redirect(cible != null ? cible : "/dashboard");
    }

    @UrlMapping(url = "/logout", method = HttpMethode.GET)
    public ModelAndView deconnecter(MapSession session) {

        session.invalidate();

        return Vues.redirect("/login");
    }
}
