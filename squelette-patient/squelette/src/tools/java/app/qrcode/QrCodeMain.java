package app.qrcode;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;

import com.google.gson.Gson;

import app.model.Patient;
import app.util.Cdn;
import app.util.QrCodeGenerateur;
import app.util.QrRegles;

/**
 * PROGRAMME AUTONOME de rattrapage (a lancer avec ./qrcode.sh, independant de Tomcat).
 *
 * Normalement chaque patient recoit son QR code des sa creation (PatientService).
 * Ce programme sert pour les patients qui n'en ont pas encore (patients crees avant,
 * dossier non accessible a ce moment-la...) :
 *
 *   1. se connecte au site (compte MEDECIN) ;
 *   2. appelle l'API  PatientController.getAll()  ->  GET /api/patients ;
 *   3. pour chaque patient SANS QR code, le cree selon les regles de QrRegles :
 *        contenu : <QR_BASE_URL>/patient/[id]
 *        fichier : /usr/local/cdn/patient/[id]/qrcode/[id]-qrcode.jpg
 *   Un QR code deja cree n'est JAMAIS modifie.
 *
 * Usage :  ./qrcode.sh <login> <motDePasse>
 *   ou variables d'environnement QR_LOGIN, QR_PASSWORD
 * Autres variables : QR_API_URL (backend, defaut http://localhost:8080/app),
 *   et celles de QrRegles / Cdn : QR_BASE_URL, QR_CHEMIN, CDN_DIR.
 */
public class QrCodeMain {

    public static void main(String[] args) throws Exception {

        System.setProperty("java.awt.headless", "true");

        String api = sansSlashFinal(env("QR_API_URL", "http://localhost:8080/app"));
        String login = args.length > 0 ? args[0] : env("QR_LOGIN", null);
        String motDePasse = args.length > 1 ? args[1] : env("QR_PASSWORD", null);

        if (login == null || motDePasse == null) {
            System.err.println("Usage : ./qrcode.sh <login> <motDePasse>   (compte MEDECIN)");
            System.exit(2);
        }

        System.out.println("Les QR codes ouvriront : " + QrRegles.base() + QrRegles.chemin() + "/[id]");

        HttpClient http = HttpClient.newBuilder()
                .cookieHandler(new CookieManager())      // garde la session (JSESSIONID)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        // 1. connexion
        System.out.println("Connexion au backend " + api + " ...");

        String formulaire = "login=" + enc(login) + "&motDePasse=" + enc(motDePasse);

        http.send(HttpRequest.newBuilder(URI.create(api + "/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(formulaire))
                        .build(),
                HttpResponse.BodyHandlers.discarding());

        // 2. recuperer les patients (API getAll)
        HttpResponse<String> reponse = http.send(
                HttpRequest.newBuilder(URI.create(api + "/api/patients")).GET().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        if (reponse.statusCode() == 401) {
            System.err.println("ECHEC : login ou mot de passe incorrect.");
            System.exit(1);
        }

        if (reponse.statusCode() == 403) {
            System.err.println("ECHEC : ce compte n'a pas le role MEDECIN.");
            System.exit(1);
        }

        if (reponse.statusCode() != 200) {
            System.err.println("ECHEC : GET /api/patients -> HTTP " + reponse.statusCode());
            System.exit(1);
        }

        Patient[] patients = new Gson().fromJson(reponse.body(), Patient[].class);

        System.out.println(patients.length + " patient(s) recupere(s).");

        // 3. un QR code pour chaque patient qui n'en a pas
        int crees = 0;

        for (Patient p : patients) {

            try {
                if (QrCodeGenerateur.genererSiAbsent(p.getId())) {
                    crees++;
                    System.out.println("  patient " + p.getId() + " : cree   " + QrRegles.url(p.getId())
                            + " -> " + QrRegles.fichier(p.getId()));
                } else {
                    System.out.println("  patient " + p.getId() + " : deja cree (inchange)");
                }

            } catch (IOException e) {
                erreurDossier(e);
                System.exit(1);
            }
        }

        System.out.println("Termine : " + crees + " QR code(s) cree(s).");
    }

    private static void erreurDossier(IOException e) {

        System.err.println();
        System.err.println("ECHEC : impossible d'ecrire dans " + Cdn.racine()
                + (e instanceof AccessDeniedException ? " (acces refuse)" : " (" + e.getMessage() + ")"));
        System.err.println("Creer le dossier et vous en donner les droits (une seule fois) :");
        System.err.println("   sudo mkdir -p " + Cdn.racine());
        System.err.println("   sudo chown -R $USER:$USER " + Cdn.racine());
    }

    private static String env(String nom, String defaut) {

        String v = System.getenv(nom);

        return v == null || v.trim().isEmpty() ? defaut : v.trim();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String sansSlashFinal(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
