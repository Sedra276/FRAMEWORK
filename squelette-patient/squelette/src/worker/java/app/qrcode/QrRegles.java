package app.qrcode;

import app.util.Cdn;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.file.Path;
import java.util.Collections;

/**
 * LES REGLES DU QR CODE PATIENT - un seul endroit, ne changent jamais :
 *
 *   1. un patient = UN QR code, cree une seule fois a la creation du patient ;
 *   2. contenu du QR  : <base>/patient/<id>        ex. http://localhost/patient/12
 *   3. fichier du QR  : /usr/local/cdn/patient/<id>/qrcode/<id>-qrcode.jpg
 *   4. un QR existant n'est JAMAIS recree ni ecrase (l'id d'un patient ne change pas,
 *      donc son QR non plus : un QR deja imprime reste valable).
 *
 * Reglages (variables d'environnement, valeurs par defaut ci-dessous) :
 *   QR_BASE_URL  http://localhost   ("auto" = IP de l'interface WIFI de la machine)
 *   QR_INTERFACE (auto)             (nom de la carte wifi si besoin, ex. wlp3s0)
 *   QR_CHEMIN    /patient           (nom du dossier du site PHP dans htdocs)
 *   CDN_DIR      /usr/local/cdn     (voir Cdn.java)
 */
public class QrRegles {

    private QrRegles() {
    }

    /** Ce que le QR code contient (l'adresse de la fiche du patient). */
    public static String url(int patientId) {

        return base() + chemin() + "/" + patientId;
    }

    /** Ou le JPG est range. */
    public static Path fichier(int patientId) {

        return Cdn.qrCode(patientId);
    }

    public static String base() {

        String base = sansSlashFinal(env("QR_BASE_URL", "http://localhost"));

        if (base.equals("auto")) {

            String ip = adresseReseau();

            return ip == null ? "http://localhost" : "http://" + ip;
        }

        return base;
    }

    public static String chemin() {

        String chemin = env("QR_CHEMIN", "/patient");

        if (!chemin.startsWith("/")) {
            chemin = "/" + chemin;
        }

        return sansSlashFinal(chemin);
    }

    /**
     * Adresse IPv4 de l'interface WIFI de cette machine (celle qu'un telephone sur le meme
     * wifi peut joindre). Seule l'interface wifi est regardee : lo, cable (enp2s0), docker...
     * sont ignores. Sous Linux le nom d'une carte wifi commence par "wl" (wlp3s0, wlan0, wlo1).
     * QR_INTERFACE=wlp3s0 force un nom precis. null si le wifi est coupe ou sans adresse.
     */
    public static String adresseReseau() {

        String voulue = env("QR_INTERFACE", null);

        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {

                String nom = ni.getName();

                boolean choisie = voulue != null ? nom.equals(voulue) : nom.startsWith("wl");

                if (!choisie || !ni.isUp()) {
                    continue;
                }

                for (InetAddress a : Collections.list(ni.getInetAddresses())) {

                    if (a instanceof Inet4Address && !a.isLoopbackAddress() && !a.isLinkLocalAddress()) {
                        return a.getHostAddress();      // ex. 192.168.245.104
                    }
                }
            }
        } catch (Exception e) {
            // interfaces illisibles : on retombe sur localhost
        }

        return null;
    }

    private static String env(String nom, String defaut) {

        String v = System.getenv(nom);

        return v == null || v.trim().isEmpty() ? defaut : v.trim();
    }

    private static String sansSlashFinal(String s) {

        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
