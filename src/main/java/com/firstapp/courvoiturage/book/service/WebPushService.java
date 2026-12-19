package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.AbonnementPush;
import com.firstapp.courvoiturage.book.entity.ParametreApp;
import com.firstapp.courvoiturage.book.repository.AbonnementPushRepository;
import com.firstapp.courvoiturage.book.repository.ParametreAppRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * Notifications push (Web Push), sans bibliothèque externe :
 *  - clés VAPID créées une seule fois et gardées en base (table parametre_app) ;
 *  - message chiffré selon la norme RFC 8291 (aes128gcm) avec le JDK.
 * On n'envoie une notification push que si l'utilisateur n'a pas l'app ouverte
 * (sinon il reçoit déjà l'info en temps réel).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebPushService {

    private static final String CLE_PUBLIQUE = "vapid.publique";
    private static final String CLE_PRIVEE = "vapid.privee";

    private final AbonnementPushRepository abonnementRepository;
    private final ParametreAppRepository parametreRepository;
    private final TempsReelService tempsReel;

    @Value("${app.mail.from:contact@courvoiturage.tn}")
    private String emailContact;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final SecureRandom aleatoire = new SecureRandom();

    private volatile KeyPair clesVapid;
    private volatile String clePubliqueBase64;

    // ───────────── API ─────────────

    public String clePublique() {
        chargerCles();
        return clePubliqueBase64;
    }

    /** Envoie la notification seulement si l'utilisateur n'a pas l'app ouverte. */
    @Async
    public void envoyerSiHorsLigne(Long utilisateurId, String titre, String texte, String url) {
        if (utilisateurId == null || tempsReel.estConnecte(utilisateurId)) return;
        envoyerMaintenant(utilisateurId, titre, texte, url);
    }

    /** Envoie la notification à tous les appareils de l'utilisateur. */
    @Async
    public void envoyer(Long utilisateurId, String titre, String texte, String url) {
        envoyerMaintenant(utilisateurId, titre, texte, url);
    }

    private void envoyerMaintenant(Long utilisateurId, String titre, String texte, String url) {
        List<AbonnementPush> abonnements = abonnementRepository.findByUtilisateurId(utilisateurId);
        if (abonnements.isEmpty()) return;
        byte[] contenu = construireJson(titre, texte, url).getBytes(StandardCharsets.UTF_8);
        for (AbonnementPush a : abonnements) {
            try {
                int statut = envoyerA(a, contenu);
                if (statut == 404 || statut == 410) {
                    abonnementRepository.deleteByEndpoint(a.getEndpoint()); // abonnement expiré
                } else if (statut >= 400) {
                    log.warn("Push refusé ({}) pour l'utilisateur {}", statut, utilisateurId);
                }
            } catch (Exception e) {
                log.warn("Push impossible pour l'utilisateur {} : {}", utilisateurId, e.getMessage());
            }
        }
    }

    // ───────────── Envoi ─────────────

    private int envoyerA(AbonnementPush a, byte[] contenu) throws Exception {
        byte[] corps = chiffrer(contenu, decoder(a.getP256dh()), decoder(a.getAuth()));
        URI uri = URI.create(a.getEndpoint());
        String audience = uri.getScheme() + "://" + uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : "");

        HttpRequest requete = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(15))
                .header("TTL", "86400")
                .header("Urgency", "high")
                .header("Content-Type", "application/octet-stream")
                .header("Content-Encoding", "aes128gcm")
                .header("Authorization", "vapid t=" + jetonVapid(audience) + ", k=" + clePublique())
                .POST(HttpRequest.BodyPublishers.ofByteArray(corps))
                .build();
        return http.send(requete, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    /** Chiffrement RFC 8291 (Web Push) + RFC 8188 (aes128gcm), un seul bloc. */
    private byte[] chiffrer(byte[] message, byte[] clePubliqueNavigateur, byte[] secretAuth) throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("EC");
        gen.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair ephemere = gen.generateKeyPair();
        byte[] clePubliqueServeur = versBrut((ECPublicKey) ephemere.getPublic());

        KeyAgreement accord = KeyAgreement.getInstance("ECDH");
        accord.init(ephemere.getPrivate());
        accord.doPhase(versClePublique(clePubliqueNavigateur, (ECPublicKey) ephemere.getPublic()), true);
        byte[] secretEcdh = accord.generateSecret();

        // IKM = HKDF(auth, ecdh, "WebPush: info" || 0 || cle navigateur || cle serveur)
        byte[] prkCle = hmac(secretAuth, secretEcdh);
        byte[] infoCle = concat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[]{0},
                clePubliqueNavigateur, clePubliqueServeur, new byte[]{1});
        byte[] ikm = hmac(prkCle, infoCle);

        byte[] sel = new byte[16];
        aleatoire.nextBytes(sel);
        byte[] prk = hmac(sel, ikm);
        byte[] cek = Arrays.copyOf(hmac(prk, concat("Content-Encoding: aes128gcm".getBytes(StandardCharsets.US_ASCII), new byte[]{0, 1})), 16);
        byte[] nonce = Arrays.copyOf(hmac(prk, concat("Content-Encoding: nonce".getBytes(StandardCharsets.US_ASCII), new byte[]{0, 1})), 12);

        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] chiffre = aes.doFinal(concat(message, new byte[]{2})); // 0x02 = dernier bloc

        ByteBuffer entete = ByteBuffer.allocate(16 + 4 + 1 + clePubliqueServeur.length);
        entete.put(sel).putInt(4096).put((byte) clePubliqueServeur.length).put(clePubliqueServeur);
        return concat(entete.array(), chiffre);
    }

    /** Jeton VAPID (JWT signé ES256) qui prouve au service push que c'est bien notre serveur. */
    private String jetonVapid(String audience) throws Exception {
        chargerCles();
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        String entete = b64.encodeToString("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
        long expiration = System.currentTimeMillis() / 1000 + 12 * 3600;
        String corps = b64.encodeToString(("{\"aud\":\"" + audience + "\",\"exp\":" + expiration
                + ",\"sub\":\"mailto:" + emailContact + "\"}").getBytes(StandardCharsets.UTF_8));
        Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
        signature.initSign(clesVapid.getPrivate());
        signature.update((entete + "." + corps).getBytes(StandardCharsets.US_ASCII));
        return entete + "." + corps + "." + b64.encodeToString(signature.sign());
    }

    private String construireJson(String titre, String texte, String url) {
        String lien = url == null || url.isBlank() ? "/home" : url;
        // Format compris par le service worker d'Angular (clic → ouvre la page)
        return "{\"notification\":{"
                + "\"title\":\"" + json(titre) + "\","
                + "\"body\":\"" + json(texte) + "\","
                + "\"icon\":\"/icons/icon-192.png\","
                + "\"badge\":\"/icons/icon-96.png\","
                + "\"vibrate\":[200,100,200],"
                + "\"data\":{\"onActionClick\":{\"default\":{\"operation\":\"navigateLastFocusedOrOpen\",\"url\":\"" + json(lien) + "\"}}}"
                + "}}";
    }

    // ───────────── Clés VAPID ─────────────

    private synchronized void chargerCles() {
        if (clesVapid != null) return;
        try {
            KeyFactory usine = KeyFactory.getInstance("EC");
            var privee = parametreRepository.findById(CLE_PRIVEE);
            var publique = parametreRepository.findById(CLE_PUBLIQUE);
            if (privee.isPresent() && publique.isPresent()) {
                PrivateKey cPrivee = usine.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(privee.get().getValeur())));
                PublicKey cPublique = usine.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publique.get().getValeur())));
                clesVapid = new KeyPair(cPublique, cPrivee);
            } else {
                // Première utilisation : on crée les clés et on les garde en base
                KeyPairGenerator gen = KeyPairGenerator.getInstance("EC");
                gen.initialize(new ECGenParameterSpec("secp256r1"));
                clesVapid = gen.generateKeyPair();
                sauver(CLE_PRIVEE, Base64.getEncoder().encodeToString(clesVapid.getPrivate().getEncoded()));
                sauver(CLE_PUBLIQUE, Base64.getEncoder().encodeToString(clesVapid.getPublic().getEncoded()));
                log.info("🔑 Clés VAPID (notifications push) créées");
            }
            clePubliqueBase64 = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(versBrut((ECPublicKey) clesVapid.getPublic()));
        } catch (Exception e) {
            throw new IllegalStateException("Clés VAPID indisponibles : " + e.getMessage(), e);
        }
    }

    private void sauver(String cle, String valeur) {
        ParametreApp p = new ParametreApp();
        p.setCle(cle);
        p.setValeur(valeur);
        parametreRepository.save(p);
    }

    // ───────────── Outils ─────────────

    private static byte[] versBrut(ECPublicKey cle) {
        byte[] x = taille32(cle.getW().getAffineX());
        byte[] y = taille32(cle.getW().getAffineY());
        return concat(new byte[]{4}, x, y);
    }

    private static PublicKey versClePublique(byte[] brut, ECPublicKey modele) throws Exception {
        if (brut.length != 65 || brut[0] != 4) throw new IllegalArgumentException("Clé p256dh invalide");
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(brut, 1, 33));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(brut, 33, 65));
        ECParameterSpec parametres = modele.getParams();
        return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), parametres));
    }

    private static byte[] taille32(BigInteger n) {
        byte[] b = n.toByteArray();
        if (b.length == 32) return b;
        byte[] r = new byte[32];
        if (b.length > 32) System.arraycopy(b, b.length - 32, r, 0, 32);
        else System.arraycopy(b, 0, r, 32 - b.length, b.length);
        return r;
    }

    private static byte[] hmac(byte[] cle, byte[] donnees) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(cle, "HmacSHA256"));
        return mac.doFinal(donnees);
    }

    private static byte[] concat(byte[]... parties) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        for (byte[] p : parties) sortie.writeBytes(p);
        return sortie.toByteArray();
    }

    private static byte[] decoder(String base64Url) {
        return Base64.getUrlDecoder().decode(base64Url.replace('+', '-').replace('/', '_').replace("=", ""));
    }

    private static String json(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }
}
