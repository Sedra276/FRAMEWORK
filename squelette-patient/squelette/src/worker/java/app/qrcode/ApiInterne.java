package app.qrcode;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Client de l'API INTERNE du site (ApiInterneController), avec le compte technique (role SERVICE).
 * Gere la connexion : si la session expire (401/403), il se reconnecte une fois, tout seul.
 */
public class ApiInterne {

    private final String base;
    private final String login;
    private final String motDePasse;
    private final HttpClient http;

    public ApiInterne(String base, String login, String motDePasse) {

        this.base = base;
        this.login = login;
        this.motDePasse = motDePasse;
        this.http = HttpClient.newBuilder()
                .cookieHandler(new CookieManager())      // garde la session (JSESSIONID)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(java.time.Duration.ofSeconds(5))
                .build();
    }

    /** Ce patient existe-t-il vraiment ?  IOException si le site ne repond pas / refuse le compte. */
    public boolean existe(int id) throws IOException {

        JsonObject json = JsonParser.parseString(get("/api/interne/patients/existe?id=" + id)).getAsJsonObject();

        return json.has("existe") && json.get("existe").getAsBoolean();
    }

    /** Les id de tous les patients (rattrapage au demarrage). */
    public List<Integer> ids() throws IOException {

        JsonArray tableau = JsonParser.parseString(get("/api/interne/patients/ids")).getAsJsonArray();

        List<Integer> ids = new ArrayList<>();

        for (JsonElement e : tableau) {
            ids.add(e.getAsInt());
        }

        return ids;
    }

    private String get(String chemin) throws IOException {

        HttpResponse<String> reponse = envoyer(chemin);

        if (reponse.statusCode() == 401 || reponse.statusCode() == 403) {
            connecter();                       // session expiree ? on se reconnecte une fois
            reponse = envoyer(chemin);
        }

        if (reponse.statusCode() == 401) {
            throw new IOException("compte technique refuse (login ou mot de passe incorrect)");
        }

        if (reponse.statusCode() == 403) {
            throw new IOException("compte technique sans le role SERVICE");
        }

        if (reponse.statusCode() != 200) {
            throw new IOException("HTTP " + reponse.statusCode() + " sur " + chemin);
        }

        return reponse.body();
    }

    private HttpResponse<String> envoyer(String chemin) throws IOException {

        try {
            return http.send(
                    HttpRequest.newBuilder(URI.create(base + chemin))
                            .timeout(java.time.Duration.ofSeconds(8)).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrompu", e);

        } catch (IOException e) {
            // le message d'origine est souvent vide (connexion refusee) : on dit clairement quoi
            throw new IOException("site injoignable (" + base + ")", e);
        }
    }

    private void connecter() throws IOException {

        String formulaire = "login=" + URLEncoder.encode(login, StandardCharsets.UTF_8)
                + "&motDePasse=" + URLEncoder.encode(motDePasse, StandardCharsets.UTF_8);

        try {
            http.send(HttpRequest.newBuilder(URI.create(base + "/login"))
                            .timeout(java.time.Duration.ofSeconds(8))
                            .header("Content-Type", "application/x-www-form-urlencoded")
                            .POST(HttpRequest.BodyPublishers.ofString(formulaire))
                            .build(),
                    HttpResponse.BodyHandlers.discarding());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrompu", e);

        } catch (IOException e) {
            throw new IOException("site injoignable (" + base + ")", e);
        }
    }
}
