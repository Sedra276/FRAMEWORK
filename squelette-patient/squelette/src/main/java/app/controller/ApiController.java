package app.controller;

import java.util.List;

import app.model.Exemple;
import app.service.ExempleService;
import app.util.Roles;
import mg.itu.annotation.Auth;
import mg.itu.annotation.Controller;
import mg.itu.annotation.RestAPI;
import mg.itu.annotation.Singleton;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;

/** @RestAPI : la valeur retournee devient du JSON (Gson).
 *  Non connecte -> 401 (jamais de redirection pour une API). */
@Controller
@Singleton
@Auth(roles = {Roles.ADMIN})
public class ApiController {

    private final ExempleService exemples = new ExempleService();

    /** /api/exemples?q=abc */
    @RestAPI
    @UrlMapping(url = "/api/exemples", method = HttpMethode.GET)
    public List<Exemple> exemples(String q) {
        return exemples.rechercher(q);
    }
}
