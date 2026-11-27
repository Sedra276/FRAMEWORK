package app.controller;

import java.util.concurrent.atomic.AtomicInteger;

import app.util.Roles;
import mg.itu.annotation.Auth;
import mg.itu.annotation.Controller;
import mg.itu.annotation.Singleton;
import mg.itu.annotation.UrlMapping;
import mg.itu.http.HttpMethode;

/** Sprint 11 : UNE instance pour tous les utilisateurs -> le compteur
 *  augmente a chaque requete (AtomicInteger car acces simultanes). */
@Controller
@Singleton
@Auth(roles = {Roles.ADMIN})
public class CompteurSingletonController {

    private final AtomicInteger compteur = new AtomicInteger();

    @UrlMapping(url = "/outils/compteur-singleton", method = HttpMethode.GET)
    public String compteur() {
        return "Controleur @Singleton - compteur = " + compteur.incrementAndGet()
                + " (partage entre tous les navigateurs)";
    }
}
