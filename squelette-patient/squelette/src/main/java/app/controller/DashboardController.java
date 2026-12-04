package app.controller;

import app.service.ExempleService;
import app.service.PatientService;
import app.util.Roles;
import app.util.Vues;
import mg.itu.annotation.Auth;
import mg.itu.annotation.Controller;
import mg.itu.annotation.Singleton;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;
import mg.itu.http.MapSession;
import mg.itu.view.ModelAndView;

@Controller
@Singleton
@Auth(roles = {Roles.ADMIN, Roles.USER, Roles.MEDECIN, Roles.PATIENT})   // pas SERVICE
public class DashboardController {

    private final ExempleService exemples = new ExempleService();
    private final PatientService patients = new PatientService();

    @UrlMapping(url = "/dashboard", method = HttpMethode.GET)
    public ModelAndView tableau(MapSession session) {

        // un patient n'a pas de tableau de bord : il va directement sur sa fiche
        Integer patientId = session.get("patientId", Integer.class);

        if (Roles.PATIENT.equals(session.get("role", String.class)) && patientId != null) {
            return Vues.redirect("/patient/fiche?id=" + patientId);
        }

        ModelAndView mv = new ModelAndView("dashboard");
        mv.addObject("nbPatients", patients.compter());
        mv.addObject("nbExemples", exemples.compter());

        return mv;
    }
}
