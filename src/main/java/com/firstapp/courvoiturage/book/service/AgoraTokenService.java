package com.firstapp.courvoiturage.book.service;

import io.agora.media.RtcTokenBuilder2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Génère les jetons Agora (AccessToken2) côté serveur : le certificat ne quitte jamais le backend.
 */
@Service
public class AgoraTokenService {

    private static final int DUREE_JETON_SECONDES = 4 * 3600; // 4 h, largement assez pour un appel

    @Value("${app.agora.app-id:}")
    private String appId;

    @Value("${app.agora.app-certificate:}")
    private String appCertificate;

    public boolean estConfigure() {
        return !appId.isBlank();
    }

    public String getAppId() {
        return appId;
    }

    /** Renvoie null si le projet Agora est en "mode test" (pas de certificat). */
    public String genererJeton(String canal, int uid) {
        if (appCertificate.isBlank()) {
            return null;
        }
        RtcTokenBuilder2 builder = new RtcTokenBuilder2();
        return builder.buildTokenWithUid(
                appId, appCertificate, canal, uid,
                RtcTokenBuilder2.Role.ROLE_PUBLISHER,
                DUREE_JETON_SECONDES, DUREE_JETON_SECONDES
        );
    }
}
