package app.broker;

/**
 * Noms du message broker (RabbitMQ), communs au site (qui envoie) et au programme autonome
 * (qui recoit). Un seul endroit : les deux cotes ne peuvent pas diverger.
 *
 *   exchange "patients" (topic)  --cle "patient.cree"-->  file "qrcode"  --> programme autonome
 *
 * Un exchange "topic" permet d'ajouter plus tard d'autres abonnes (courriel, journal...)
 * sans toucher au site : ils creent leur propre file liee a la meme cle.
 */
public class Canaux {

    public static final String EXCHANGE = "patients";
    public static final String CLE_PATIENT_CREE = "patient.cree";
    public static final String FILE_QR = "qrcode";

    private Canaux() {
    }
}
