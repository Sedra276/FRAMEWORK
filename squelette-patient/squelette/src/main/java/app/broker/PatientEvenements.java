package app.broker;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;

/**
 * Cote "envoi" du broker : annonce qu'un patient vient d'etre cree.
 *
 * Fiabilite : message persistant (survit a un redemarrage de RabbitMQ), exchange et file durables,
 * et on attend la confirmation du broker (publisher confirm) avant de dire "envoye".
 * Un echec n'empeche JAMAIS l'enregistrement du patient : on retourne false, et le programme
 * autonome rattrape au demarrage (il compare avec la liste des patients).
 */
public class PatientEvenements {

    private static final Gson GSON = new Gson();

    private static Connection connexion;

    private PatientEvenements() {
    }

    /** @return true si le broker a confirme avoir recu le message */
    public static boolean patientCree(int id) {

        try {
            EvenementPatient evenement = new EvenementPatient(
                    Canaux.CLE_PATIENT_CREE, id, LocalDateTime.now().withNano(0).toString());

            byte[] corps = GSON.toJson(evenement).getBytes(StandardCharsets.UTF_8);

            AMQP.BasicProperties proprietes = new AMQP.BasicProperties.Builder()
                    .contentType("application/json")
                    .deliveryMode(2)                       // persistant
                    .build();

            // un canal par envoi : un canal n'est pas utilisable par plusieurs requetes a la fois
            try (Channel canal = connexion().createChannel()) {

                canal.exchangeDeclare(Canaux.EXCHANGE, "topic", true);
                canal.confirmSelect();
                canal.basicPublish(Canaux.EXCHANGE, Canaux.CLE_PATIENT_CREE, proprietes, corps);
                canal.waitForConfirmsOrDie(3000);
            }

            return true;

        } catch (Exception e) {
            System.err.println("[BROKER] message patient.cree (id " + id + ") non envoye : " + e);
            return false;
        }
    }

    private static synchronized Connection connexion() throws Exception {

        if (connexion == null || !connexion.isOpen()) {
            connexion = BrokerConfig.fabrique().newConnection();
        }

        return connexion;
    }

    /** Appele a l'arret de l'application (BrokerListener). */
    public static synchronized void fermer() {

        try {
            if (connexion != null && connexion.isOpen()) {
                connexion.close();
            }
        } catch (Exception e) {
            // arret : rien a faire
        }

        connexion = null;
    }
}
