package app.broker;

import com.rabbitmq.client.ConnectionFactory;

import mg.itu.util.FrameworkConfig;

/**
 * Reglages de connexion a RabbitMQ.
 * Pour chaque reglage, dans l'ordre :
 *   1. FrameworkConfig (web.xml ou framework.properties) : cle "broker-host", "broker-user"...
 *   2. variable d'environnement                          : RABBITMQ_HOST, RABBITMQ_USER...
 *   3. valeur par defaut
 * Le mot de passe n'a PAS de valeur par defaut : sans mot de passe configure, on ne se
 * connecte pas (jamais de compte "guest" par defaut).
 */
public class BrokerConfig {

    private BrokerConfig() {
    }

    private static String valeur(String cle, String env, String defaut) {

        String v = FrameworkConfig.get(cle);

        if (v == null || v.trim().isEmpty()) {
            v = System.getenv(env);
        }

        return v == null || v.trim().isEmpty() ? defaut : v.trim();
    }

    /** Fabrique prete a l'emploi. IllegalStateException si le mot de passe manque. */
    public static ConnectionFactory fabrique() {

        String motDePasse = valeur("broker-password", "RABBITMQ_PASSWORD", null);

        if (motDePasse == null) {
            throw new IllegalStateException(
                    "Mot de passe RabbitMQ manquant (broker-password dans web.xml, ou variable RABBITMQ_PASSWORD)");
        }

        ConnectionFactory f = new ConnectionFactory();
        f.setHost(valeur("broker-host", "RABBITMQ_HOST", "localhost"));
        f.setPort(Integer.parseInt(valeur("broker-port", "RABBITMQ_PORT", "5672")));
        f.setVirtualHost(valeur("broker-vhost", "RABBITMQ_VHOST", "/"));
        f.setUsername(valeur("broker-user", "RABBITMQ_USER", "patients"));
        f.setPassword(motDePasse);
        f.setConnectionTimeout(2000);               // broker arrete : on ne fait pas attendre l'utilisateur
        f.setAutomaticRecoveryEnabled(true);

        return f;
    }
}
