package com.firstapp.courvoiturage.book.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import com.firstapp.courvoiturage.book.DTO.*;
import com.firstapp.courvoiturage.book.config.JwtUtil;
import com.firstapp.courvoiturage.book.entity.RefreshToken;
import com.firstapp.courvoiturage.book.entity.Role;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.exeception.TokenRefreshException;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import com.firstapp.courvoiturage.book.service.RefreshTokenService;
import com.firstapp.courvoiturage.book.service.UtulisateurService;
import com.firstapp.courvoiturage.book.service.FileStorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UtulisateurContoller {

    private final UtulisateurService utulisateurService;
    private final JwtUtil jwtUtil;
    private final UtilisateurRepository utilisateurRepository;
    private final RefreshTokenService refreshTokenService;
    private final FileStorageService fileStorageService;

    @PostMapping("/creerCompte")
    public ResponseEntity<?> creercompte(@Valid @RequestBody UtulisateurDto dto) throws Exception {
        dto.setRole(Role.USER);
        UtulisateurDto created = utulisateurService.creeteacount(dto);
        created.setMotDePasse(null);
        return ResponseEntity.ok(created);
    }

    @PostMapping("/existe")
    public ResponseEntity<?> login(@RequestBody UtulisateurLoginDto dto) throws Exception {
        boolean existe = utulisateurService.existe(dto.getEmail(), dto.getMotDePasse());

        if (!existe) {
            return ResponseEntity.status(401)
                    .body(new ErrorResponse("Email ou mot de passe incorrect."));
        }

        UtulisateurDto user = utulisateurService.affiche(dto.getEmail());

        if (!user.isEstVerifie()) {
            return ResponseEntity.status(403)
                    .body(new ErrorResponse("Compte non vérifié. Veuillez consulter votre boîte mail pour activer votre compte."));
        }

        String roleString = (user.getRole() != null) ? user.getRole().name() : Role.USER.name();

        String accessToken = jwtUtil.genererToken(dto.getEmail(), roleString);

        Utilisateur utilisateurEntity = utilisateurRepository.findByEmail(dto.getEmail())
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
        RefreshToken refreshToken = refreshTokenService.creerRefreshToken(utilisateurEntity.getId());

        return ResponseEntity.ok(new TokenResponseDto(
                accessToken,
                refreshToken.getToken(),
                dto.getEmail(),
                roleString,
                jwtUtil.getAccessExpirationMs()
        ));
    }

    @PostMapping("/utulisateurDetaille")
    public ResponseEntity<?> affiche(@RequestBody EmailDto dto) throws Exception {
        UtulisateurDto user = utulisateurService.affiche(dto.getEmail());
        user.setMotDePasse(null);
        return ResponseEntity.ok(user);
    }

    @PostMapping("/amie/{id1}/{id2}")
    public ResponseEntity<?> ajoutAmie(@PathVariable("id1") Long id1,
                                       @PathVariable("id2") Long id2) throws Exception {
        String result = utulisateurService.ajouterAmi(id1, id2);
        return ResponseEntity.ok(Map.of("message", result));
    }

    @PostMapping("/supprime/{id1}/{id2}")
    public ResponseEntity<?> supprimeAmie(@PathVariable("id1") Long id1,
                                          @PathVariable("id2") Long id2) throws Exception {
        String result = utulisateurService.supprimerAmi(id1, id2);
        return ResponseEntity.ok(Map.of("message", result));
    }

    @GetMapping("/chercher/{id}")
    public ResponseEntity<?> getuserbyid(@PathVariable("id") Long id) throws Exception {
        UtulisateurDto user = utulisateurService.getuserbyid(id);
        user.setMotDePasse(null);
        return ResponseEntity.ok(user);
    }

    @PutMapping("/modifier/{id}")
    public ResponseEntity<?> modifier(@PathVariable("id") Long id,
                                      @RequestBody UtulisateurDto dto) throws Exception {
        dto.setMotDePasse(null);
        UtulisateurDto updated = utulisateurService.modifier(id, dto);
        updated.setMotDePasse(null);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{id}/photo")
    public ResponseEntity<?> uploaderPhotoProfil(@PathVariable Long id, @RequestParam("photo") MultipartFile photo) {
        try {
            UtulisateurDto user = utulisateurService.getuserbyid(id);

            if (user.getPhotoUrl() != null) {
                fileStorageService.supprimerAncienneFhoto(user.getPhotoUrl());
            }

            String nouvelleUrl = fileStorageService.sauvegarderPhoto(photo);

            UtulisateurDto updateDto = new UtulisateurDto();
            updateDto.setPhotoUrl(nouvelleUrl);
            utulisateurService.modifier(id, updateDto);

            return ResponseEntity.ok(Map.of("photoUrl", nouvelleUrl));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.badRequest().body(new ErrorResponse("Erreur lors de l'upload : " + e.getMessage()));
        }
    }

    @GetMapping("/{id}/amis")
    public ResponseEntity<List<UtulisateurDto>> getAmis(@PathVariable Long id) throws Exception {
        List<UtulisateurDto> amis = utulisateurService.getAmis(id);
        amis.forEach(u -> u.setMotDePasse(null));
        return ResponseEntity.ok(amis);
    }

    @GetMapping("/{id}/suggestions")
    public ResponseEntity<List<UtulisateurDto>> getSuggestions(@PathVariable Long id) throws Exception {
        List<UtulisateurDto> suggestions = utulisateurService.getSuggestions(id);
        suggestions.forEach(u -> u.setMotDePasse(null));
        return ResponseEntity.ok(suggestions);
    }

    @PostMapping("/renvoyer-verification")
    public ResponseEntity<?> renvoyerVerification(@RequestBody EmailDto dto) {
        try {
            String message = utulisateurService.renvoyerEmailVerification(dto.getEmail());
            return ResponseEntity.ok(Map.of("message", message));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/admin/utilisateurs")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('SUPER_ADMIN') or hasAuthority('ROLE_SUPER_ADMIN')")
    public ResponseEntity<List<UtulisateurDto>> getAllUsers() {
        List<UtulisateurDto> list = utulisateurService.getAllUsers();
        list.forEach(u -> u.setMotDePasse(null));
        return ResponseEntity.ok(list);
    }

    @PutMapping("/admin/modifier-role/{id}")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('SUPER_ADMIN') or hasAuthority('ROLE_SUPER_ADMIN')")
    public ResponseEntity<?> modifierRoleParAdmin(@PathVariable Long id, @RequestParam String role) throws Exception {
        UtulisateurDto updated = utulisateurService.modifierRole(id, role);
        updated.setMotDePasse(null);
        return ResponseEntity.ok(updated);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<?> handleRuntimeException(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(e.getMessage()));
    }

    @PostMapping("/mot-de-passe-oublie")
    public ResponseEntity<?> motDePasseOublie(@RequestBody EmailDto dto) throws Exception {
        try {
            String message = utulisateurService.demanderResetPassword(dto.getEmail());
            return ResponseEntity.ok(Map.of("message", message));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/reinitialiser-mot-de-passe")
    public ResponseEntity<?> reinitialiserMotDePasse(@RequestBody ResetPasswordDto dto) {
        try {
            String message = utulisateurService.resetPassword(dto.getToken(), dto.getNouveauMotDePasse());
            return ResponseEntity.ok(Map.of("message", message));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<?> rafraichirToken(@RequestBody RefreshTokenRequestDto dto) {
        return refreshTokenService.findByToken(dto.getRefreshToken())
                .map(refreshTokenService::verifierExpiration)
                .map(refreshToken -> {
                    Utilisateur user = refreshToken.getUtilisateur();
                    String nouveauAccessToken = jwtUtil.genererToken(user.getEmail(), user.getRole().name());
                    return ResponseEntity.ok(new TokenResponseDto(
                            nouveauAccessToken,
                            refreshToken.getToken(),
                            user.getEmail(),
                            user.getRole().name(),
                            jwtUtil.getAccessExpirationMs()
                    ));
                })
                .orElseThrow(() -> new TokenRefreshException(
                        "Refresh token invalide. Veuillez vous reconnecter."));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestBody RefreshTokenRequestDto dto) {
        refreshTokenService.findByToken(dto.getRefreshToken())
                .ifPresent(rt -> refreshTokenService.supprimerParUtilisateur(rt.getUtilisateur()));
        return ResponseEntity.ok(Map.of("message", "Déconnexion réussie."));
    }

    @ExceptionHandler(TokenRefreshException.class)
    public ResponseEntity<?> handleTokenRefreshException(TokenRefreshException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ErrorResponse(e.getMessage()));
    }

    @GetMapping("/recherche")
    public ResponseEntity<?> rechercherUtilisateurs(
            @RequestParam("q") String motCle,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "taille", defaultValue = "10") int taille) {
        try {
            var resultats = utulisateurService.rechercherUtilisateurs(motCle, page, taille);
            return ResponseEntity.ok(resultats);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @DeleteMapping("/admin/utilisateur/{id}")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('SUPER_ADMIN') or hasAuthority('ROLE_SUPER_ADMIN')")
    public ResponseEntity<?> deleteUser(@PathVariable Long id, Authentication authentication) {
        try {
            boolean estSuperAdmin = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch(a -> a.equals("SUPER_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));

            utulisateurService.deleteById(id, estSuperAdmin);
            return ResponseEntity.ok().build();
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Impossible de supprimer cet utilisateur car il possède des données liées (trajets, réservations, etc.).");
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Utilisateur non trouvé ou erreur de suppression.");
        }
    }

    @GetMapping("/verifier-email")
    public ResponseEntity<?> verifierEmail(@RequestParam String token) {
        try {
            Utilisateur u = utulisateurService.verifierEmailEtRetournerUtilisateur(token);
            return ResponseEntity.ok(Map.of(
                    "message", "Email vérifié avec succès !",
                    "email", u.getEmail()
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/statut-verification")
    public ResponseEntity<?> statutVerification(@RequestParam String email) {
        boolean estVerifie = utulisateurService.estVerifie(email);
        return ResponseEntity.ok(Map.of("estVerifie", estVerifie));
    }
}