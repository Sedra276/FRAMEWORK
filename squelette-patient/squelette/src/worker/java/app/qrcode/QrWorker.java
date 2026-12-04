package app.qrcode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.DefaultConsumer;
import com.rabbitmq.client.Envelope;

import app.broker.BrokerConfig;
import app.broker.Canaux;
import app.broker.EvenementPatient;
import app.util.Cdn;

/**
 * PROGRAMME AUTONOME (independant de Tomcat) : fabrique le QR code de chaque patient cree.
 *
 *   site (Tomcat) --message "patient.cree"--> RabbitMQ --> CE PROGRAMME --> JPG dans le CDN
 *
 * Il ne touche JAMAIS a la base de donnees : il ne connait que le message (l'id) et l'API
 * interne securisee du site (compte SERVICE).
 *
 * Au demarrage :  1. rattrapage : les patients sans QR (messages rates, programme arrete...) ;
 *                 2. ecoute de la file "qrcode".
 * Pour chaque message :  verifier que le patient existe (API interne) -> creer le QR (regles de
 * QrRegles, jamais ecrase) -> accuser reception. Si le site ou le dossier est indisponible, le
 * message est remis dans la file et sera retente.
 *
 * Reglages (variables d'environnement) :
 *   QR_API_URL           site Java            defaut http://localhost:8080/app
 *   QR_SERVICE_LOGIN     compte technique     defaut qrbot
 *   QR_SERVICE_PASSWORD  son mot de passe     OBLIGATOIRE
 *   RABBITMQ_*           voir BrokerConfig (RABBITMQ_PASSWORD obligatoire)
 *   QR_BASE_URL, QR_CHEMIN, CDN_DIR : voir QrRegles et Cdn
 */
public class QrWorker {

    private static final Gson GSON = new Gson();
    private static final long ATTENTE_AVANT_NOUVEL_ESSAI_MS = 5000;

    public static void main(String[] args) throws Exception {

        System.setProperty("java.awt.headless", "true");

        String api = sansSlashFinal(env("QR_API_URL", "http://localhost:8080/app"));
        String login = env("QR_SERVICE_LOGIN", "qrbot");
        String motDePasse = env("QR_SERVICE_PASSWORD", null);

        if (motDePasse == null) {
            System.err.println("QR_SERVICE_PASSWORD manquant (mot de passe du compte technique, voir creer-service.sh)");
            System.exit(2);
        }

        ApiInterne site = new ApiInterne(api, login, motDePasse);

        System.out.println("Les QR codes ouvriront : " + QrRegles.base() + QrRegles.chemin() + "/[id]");
        System.out.println("Dossier des QR codes   : " + Cdn.racine());

        rattrapage(site);

        Connection connexion = BrokerConfig.fabrique().newConnection();
        Channel canal = connexion.createChannel();

        canal.exchangeDeclare(Canaux.EXCHANGE, "topic", true);
        canal.queueDeclare(Canaux.FILE_QR, true, false, false, null);       // durable
        canal.queueBind(Canaux.FILE_QR, Canaux.EXCHANGE, Canaux.CLE_PATIENT_CREE);
        canal.basicQos(1);                                                   // un message a la fois

        canal.basicConsume(Canaux.FILE_QR, false, new DefaultConsumer(canal) {

            @Override
            public void handleDelivery(String tag, Envelope enveloppe, AMQP.BasicProperties props, byte[] corps)
                    throws IOException {

                traiter(canal, enveloppe.getDeliveryTag(), corps, site);
            }
        });

        System.out.println("En attente des messages '" + Canaux.CLE_PATIENT_CREE + "' (Ctrl+C pour arreter) ...");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                connexion.close();
            } catch (Exception e) {
                // arret
            }
        }));

        new CountDownLatch(1).await();      // le programme tourne tant qu'on ne l'arrete pas
    }

    /** Cree le QR des patients qui n'en ont pas. Un site arrete ne bloque pas le demarrage. */
    private static void rattrapage(ApiInterne site) {

        try {
            List<Integer> ids = site.ids();
            int crees = 0;

            for (int id : ids) {
                if (QrCodeGenerateur.genererSiAbsent(id)) {
                    crees++;
                    System.out.println("  [rattrapage] patient " + id + " : QR cree");
                }
            }

            System.out.println("Rattrapage : " + ids.size() + " patient(s) verifies, " + crees + " QR cree(s).");

        } catch (IOException e) {
            System.err.println("Rattrapage impossible pour l'instant (" + e.getMessage()
                    + ") : les messages recus le feront patient par patient.");
        }
    }

    private static void traiter(Channel canal, long etiquette, byte[] corps, ApiInterne site) throws IOException {

        EvenementPatient evenement;

        try {
            evenement = GSON.fromJson(new String(corps, StandardCharsets.UTF_8), EvenementPatient.class);
        } catch (JsonSyntaxException e) {
            evenement = null;
        }

        if (evenement == null || evenement.getId() <= 0 || !Canaux.CLE_PATIENT_CREE.equals(evenement.getType())) {
            System.err.println("[ignore] message illisible ou inattendu : "
                    + new String(corps, StandardCharsets.UTF_8));
            canal.basicReject(etiquette, false);                 // inutile de le reessayer
            return;
        }

        int id = evenement.getId();

        try {
            // un message n'est pas digne de confiance : le patient existe-t-il vraiment ?
            if (!site.existe(id)) {
                System.err.println("[ignore] patient " + id + " inconnu du site : aucun QR cree");
                canal.basicAck(etiquette, false);
                return;
            }

            boolean cree = QrCodeGenerateur.genererSiAbsent(id);

            System.out.println("[patient.cree] patient " + id + " : "
                    + (cree ? "QR cree " + QrRegles.url(id) : "QR deja present (inchange)"));

            canal.basicAck(etiquette, false);

        } catch (IOException e) {
            // site arrete, compte refuse, dossier non accessible... : on remettra le message plus tard
            System.err.println("[retente dans 5 s] patient " + id + " : " + e.getMessage()
                    + (e instanceof AccessDeniedException ? "  (droits sur " + Cdn.racine() + " ?)" : ""));
            pause(ATTENTE_AVANT_NOUVEL_ESSAI_MS);
            canal.basicNack(etiquette, false, true);
        }
    }

    private static void pause(long ms) {

        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String env(String nom, String defaut) {

        String v = System.getenv(nom);

        return v == null || v.trim().isEmpty() ? defaut : v.trim();
    }

    private static String sansSlashFinal(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
