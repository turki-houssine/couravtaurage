package com.firstapp.courvoiturage.book.controller;

import org.springframework.core.io.support.ResourceRegion;
import org.springframework.core.io.UrlResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Path;
import java.nio.file.Paths;

@RestController
public class AudioController {

    @GetMapping("/api/audio/{nomFichier}")
    public ResponseEntity<ResourceRegion> lireAudio(
            @PathVariable String nomFichier,
            @RequestHeader HttpHeaders headers) {
        try {
            Path dossierBase = Paths.get("uploads/messages-vocaux").toAbsolutePath().normalize();
            Path chemin = dossierBase.resolve(nomFichier).normalize();

            if (!chemin.startsWith(dossierBase)) {
                return ResponseEntity.badRequest().build();
            }

            UrlResource resource = new UrlResource(chemin.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                return ResponseEntity.notFound().build();
            }

            MediaType contentType = resoudreContentType(nomFichier);
            ResourceRegion region = resourceRegion(resource, headers);

            return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                    .header(HttpHeaders.CONTENT_TYPE, contentType.toString())
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + nomFichier + "\"")
                    .body(region);

        } catch (MalformedURLException e) {
            return ResponseEntity.badRequest().build();
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Construit la région à renvoyer, en respectant l'en-tête Range s'il est présent.
     * S'il n'y a pas de Range (première requête du lecteur), on renvoie quand même
     * une région (pas le fichier entier d'un coup) : c'est le pattern officiel Spring
     * pour le streaming, qui évite les incohérences 200/206 avec les lecteurs média.
     */
    private ResourceRegion resourceRegion(UrlResource resource, HttpHeaders headers) throws IOException {
        long contentLength = resource.contentLength();
        HttpRange range = headers.getRange().stream().findFirst().orElse(null);

        if (range != null) {
            long start = range.getRangeStart(contentLength);
            long end = range.getRangeEnd(contentLength);
            long rangeLength = end - start + 1;
            return new ResourceRegion(resource, start, rangeLength);
        } else {
            // Pas de Range demandé : on renvoie tout le fichier comme une seule région,
            // mais toujours via le mécanisme ResourceRegion (toujours 206), jamais en 200 brut.
            return new ResourceRegion(resource, 0, contentLength);
        }
    }

    private MediaType resoudreContentType(String nomFichier) {
        String extension = nomFichier.substring(nomFichier.lastIndexOf('.') + 1).toLowerCase();
        return switch (extension) {
            case "webm" -> MediaType.valueOf("audio/webm");
            case "mp3"  -> MediaType.valueOf("audio/mpeg");
            case "wav"  -> MediaType.valueOf("audio/wav");
            case "m4a"  -> MediaType.valueOf("audio/mp4");
            case "ogg"  -> MediaType.valueOf("audio/ogg");
            case "aac"  -> MediaType.valueOf("audio/aac");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}