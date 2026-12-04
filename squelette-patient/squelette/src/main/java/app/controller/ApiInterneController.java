package app.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import app.service.PatientService;
import app.util.Roles;
import mg.itu.annotation.Auth;
import mg.itu.annotation.Controller;
import mg.itu.annotation.Singleton;
import mg.itu.annotation.RestAPI;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;

/**
 * API INTERNE : reservee au programme autonome des QR codes.
 *
 * Securite :
 *   - @Auth(roles = SERVICE) : seul le compte technique "qrbot" (role SERVICE) passe ;
 *     un medecin, un patient ou un visiteur anonyme est refuse (403 / 401) ;
 *   - elle ne rend JAMAIS de donnee personnelle : seulement des id et "existe oui/non" ;
 *   - le compte SERVICE n'a acces a aucune autre page du site.
 *
 * Pourquoi le programme l'appelle : un message du broker n'est pas digne de confiance
 * (n'importe qui connaissant le mot de passe RabbitMQ peut en poster un). Avant de fabriquer
 * un QR code, le programme verifie ici que le patient existe vraiment.
 */
@Controller
@Singleton
@Auth(roles = {Roles.SERVICE})
public class ApiInterneController {

    private final PatientService service = new PatientService();

    /** Tous les id : sert au rattrapage au demarrage du programme autonome. */
    @RestAPI
    @UrlMapping(url = "/api/interne/patients/ids", method = HttpMethode.GET)
    public List<Integer> ids() {

        return service.ids();
    }

    /** Ce patient existe-t-il ?  /api/interne/patients/existe?id=12 */
    @RestAPI
    @UrlMapping(url = "/api/interne/patients/existe", method = HttpMethode.GET)
    public Map<String, Object> existe(int id) {

        Map<String, Object> reponse = new LinkedHashMap<>();
        reponse.put("id", id);
        reponse.put("existe", service.existe(id));

        return reponse;
    }
}
