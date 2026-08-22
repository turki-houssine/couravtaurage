package com.firstapp.courvoiturage.book.exeception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // Erreurs de validation @Valid (champs obligatoires, montant invalide, etc.)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationErrors(MethodArgumentNotValidException ex) {
        Map<String, String> erreurs = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(err ->
                erreurs.put(err.getField(), err.getDefaultMessage())
        );
        return ResponseEntity.badRequest().body(erreurs);
    }

    // Erreur de désérialisation JSON (ex: valeur d'enum "methode" invalide comme "carte" au lieu de "CARTE_BANCAIRE")
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleJsonErrors(HttpMessageNotReadableException ex) {
        Map<String, String> erreur = new HashMap<>();
        erreur.put("erreur", "Requête invalide : vérifiez le format des champs envoyés (ex: la méthode de paiement doit être CARTE_BANCAIRE, ESPECES, VIREMENT ou PORTEFEUILLE).");
        return ResponseEntity.badRequest().body(erreur);
    }

    // Ressource introuvable (déjà gérée par @ResponseStatus mais on garde un corps propre)
    @ExceptionHandler(RessourceNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(RessourceNotFoundException ex) {
        Map<String, String> erreur = new HashMap<>();
        erreur.put("erreur", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(erreur);
    }

    // 👇 AJOUTÉ — filet de sécurité pour toute RuntimeException non prévue
    // (ex: notification introuvable si on ne migre pas vers RessourceNotFoundException)
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleRuntime(RuntimeException ex) {
        Map<String, String> erreur = new HashMap<>();
        erreur.put("erreur", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(erreur);
    }
}