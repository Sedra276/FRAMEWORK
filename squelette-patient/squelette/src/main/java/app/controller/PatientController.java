package app.controller;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import app.model.Patient;
import app.service.PatientService;
import app.util.MetierException;
import app.util.Roles;
import app.util.Vues;
import mg.itu.annotation.Auth;
import mg.itu.annotation.Controller;
import mg.itu.annotation.Singleton;
import mg.itu.annotation.RestAPI;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;
import mg.itu.http.MapSession;
import mg.itu.view.ModelAndView;

/**
 * Gestion des patients (back-office Java + API consommee par la page PHP du QR code).
 *
 *   MEDECIN      : liste, creation, modification, suppression, API getAll
 *   PATIENT      : sa propre fiche complete (/patient/fiche?id=...)
 *   PUBLIC       : etat civil seulement, via l'API publique /api/patients/fiche?id=...
 *
 * Pas de @Auth sur la classe : la fiche et son API restent accessibles sans connexion
 * (le niveau de detail depend de qui regarde). Chaque autre action declare son @Auth.
 * Le framework (framework.jar) ne gere pas les variables de chemin : l'id passe en ?id=...
 * (l'URL propre /patient/12 du QR code est geree par la page PHP).
 */
@Controller
@Singleton
public class PatientController {

    private final PatientService service = new PatientService();

    /** API : tous les patients en JSON. Appelee par le programme autonome des QR codes. */
    @RestAPI
    @Auth(roles = {Roles.MEDECIN})
    @UrlMapping(url = "/api/patients", method = HttpMethode.GET)
    public List<Patient> getAll() {

        return service.tous();
    }

    /**
     * API d'UN patient (/api/patients/fiche?id=12), appelee par la page PHP du QR code (qui renvoie le cookie de session
     * si la personne s'est connectee). Publique : la reponse ne contient que ce que l'appelant
     * a le droit de voir. Patient inconnu -> {"erreur":"introuvable"}.
     */
    @RestAPI
    @UrlMapping(url = "/api/patients/fiche", method = HttpMethode.GET)
    public Map<String, Object> apiFiche(int id, MapSession session) {

        Map<String, Object> fiche = service.fichePourApi(
                id,
                session.get("role", String.class),
                session.get("patientId", Integer.class));

        return fiche != null ? fiche : Collections.<String, Object>singletonMap("erreur", "introuvable");
    }

    @Auth(roles = {Roles.MEDECIN})
    @UrlMapping(url = "/patient/liste", method = HttpMethode.GET)
    public ModelAndView liste(String q) {

        ModelAndView mv = new ModelAndView("patient/liste");
        mv.addObject("patients", service.rechercher(q));
        mv.addObject("q", q == null ? "" : q);

        return mv;
    }

    @Auth(roles = {Roles.MEDECIN})
    @UrlMapping(url = "/patient/nouveau", method = HttpMethode.GET)
    public ModelAndView nouveau() {

        return form(new Patient(), null, null);
    }

    @Auth(roles = {Roles.MEDECIN})
    @UrlMapping(url = "/patient/modifier", method = HttpMethode.GET)
    public ModelAndView modifier(int id, MapSession session) {

        Patient p = service.findById(id);

        if (p == null) {
            return Vues.redirect("/patient/liste", session, "Patient introuvable.");
        }

        return form(p, null, null);
    }

    /** Formulaire : champs "patient.nom"... -> objet Patient ; login/motDePasse : compte optionnel. */
    @Auth(roles = {Roles.MEDECIN})
    @UrlMapping(url = "/patient/enregistrer", method = HttpMethode.POST)
    public ModelAndView enregistrer(Patient patient, String login, String motDePasse, MapSession session) {

        boolean creation = patient.getId() == 0;
        PatientService.Enregistrement resultat;

        try {
            resultat = service.enregistrer(patient, login, motDePasse);
        } catch (MetierException e) {
            return form(patient, e.getMessage(), login);
        }

        String message = "Patient enregistre.";

        if (creation) {
            message += resultat.isEvenementEnvoye()
                    ? " Son QR code est en cours de creation."
                    : " Attention : le message 'patient cree' n'a pas pu etre envoye (broker arrete ?), "
                    + "le QR code sera cree au prochain demarrage du programme autonome.";
        }

        return Vues.redirect("/patient/liste", session, message);
    }

    @Auth(roles = {Roles.MEDECIN})
    @UrlMapping(url = "/patient/supprimer", method = HttpMethode.POST)
    public ModelAndView supprimer(int id, MapSession session) {

        try {
            service.supprimer(id);
            return Vues.redirect("/patient/liste", session, "Patient supprime.");
        } catch (MetierException e) {
            return Vues.redirect("/patient/liste", session, e.getMessage());
        }
    }

    /**
     * Fiche dans le back-office : /patient/fiche?id=12
     * Publique : le niveau de detail depend de qui regarde.
     */
    @UrlMapping(url = "/patient/fiche", method = HttpMethode.GET)
    public ModelAndView fiche(int id, MapSession session) {

        Patient p = service.findById(id);

        if (p == null) {
            return new ModelAndView("patient/introuvable");
        }

        boolean complet = service.peutVoirDossier(
                session.get("role", String.class),
                session.get("patientId", Integer.class),
                id);

        ModelAndView mv = new ModelAndView(complet ? "patient/fiche" : "patient/public");
        mv.addObject("patient", p);

        if (complet) {
            mv.addObject("qrCode", service.qrCodeDataUri(id));
        }

        return mv;
    }

    private ModelAndView form(Patient p, String erreur, String login) {

        ModelAndView mv = new ModelAndView("patient/form");
        mv.addObject("patient", p);
        mv.addObject("erreur", erreur);
        mv.addObject("login", login);

        return mv;
    }
}
