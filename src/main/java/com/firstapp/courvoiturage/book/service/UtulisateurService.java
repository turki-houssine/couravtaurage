package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.UtulisateurDto;
import com.firstapp.courvoiturage.book.entity.Role;
import com.firstapp.courvoiturage.book.entity.StatutReservation;
import com.firstapp.courvoiturage.book.entity.TypeNotification;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.mapper.Utulisateurmapper;
import com.firstapp.courvoiturage.book.repository.*;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@Service
@RequiredArgsConstructor
public class UtulisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final Utulisateurmapper utulisateurmapper;
    private final EmailService emailService;
    private final EmailValidationService emailValidationService;
    private final NotificationRepository notificationRepository;
    private final ReservationRepository reservationRepository;
    private final AvisRepository avisRepository;
    private final MessageRepository messageRepository;
    private final DemandeAmiRepository demandeAmiRepository;
    private final NotificationService notificationService;
    private final MotDePasseService motDePasseService;

    // 👇 AJOUTÉ — helper centralisé pour calculer nombrePassagers, utilisé partout où on renvoie un DTO
    private Integer calculerNombrePassagers(Long utilisateurId) {
        return (int) reservationRepository.countByPassagerIdAndStatut(
                utilisateurId, StatutReservation.TERMINE);
    }

    // 👇 AJOUTÉ — helper qui construit un DTO complet (avec nombrePassagers) à partir d'une entité
    private UtulisateurDto toDtoComplet(Utilisateur u) {
        return utulisateurmapper.toDto(u, calculerNombrePassagers(u.getId()));
    }

    public UtulisateurDto creeteacount(UtulisateurDto dto) throws Exception {
        emailValidationService.validerOuLever(dto.getEmail());

        if (utilisateurRepository.existsByEmail(dto.getEmail())) {
            throw new RuntimeException("Cet email est déjà utilisé !!");
        }

        Utilisateur u = utulisateurmapper.toUtulisateur(dto);
        // 🔒 Le mot de passe est enregistré chiffré (BCrypt), jamais en clair
        u.setMotDePasse(motDePasseService.hacher(dto.getMotDePasse()));

        if (u.getDateInscription() == null) {
            u.setDateInscription(LocalDate.now());
        }

        String token = UUID.randomUUID().toString();
        u.setTokenVerification(token);
        u.setTokenVerificationExpiration(LocalDateTime.now().plusHours(24));
        u.setEstVerifie(false);

        // 🎁 Parrainage : on relie le nouveau compte à son parrain
        Utilisateur parrain = null;
        if (dto.getCodeParrain() != null && !dto.getCodeParrain().isBlank()) {
            parrain = utilisateurRepository.findByCodeParrainage(dto.getCodeParrain().trim().toUpperCase()).orElse(null);
            if (parrain != null) u.setParrainId(parrain.getId());
        }

        utilisateurRepository.save(u);

        if (parrain != null) {
            parrain.setNombreFilleuls((parrain.getNombreFilleuls() == null ? 0 : parrain.getNombreFilleuls()) + 1);
            utilisateurRepository.save(parrain);
            notificationService.creerNotification(parrain, null, TypeNotification.PARRAINAGE,
                    "🎁 " + u.getPrenom() + " s'est inscrit grâce à votre lien. Merci de faire connaître Courvoiturage !");
        }

        emailService.envoyerEmailVerification(u.getEmail(), token);

        return toDtoComplet(u); // 👈 mis à jour (compte tout juste créé -> 0 passager, mais cohérent)
    }

    public boolean existe(String email, String password) throws Exception {
        Utilisateur u = utilisateurRepository.findByEmail(email).orElse(null);
        if (u == null || !motDePasseService.correspond(password, u.getMotDePasse())) {
            return false;
        }
        // Ancien compte avec mot de passe en clair : on le chiffre maintenant
        if (!motDePasseService.estHache(u.getMotDePasse())) {
            u.setMotDePasse(motDePasseService.hacher(password));
            utilisateurRepository.save(u);
        }
        return true;
    }

    public Boolean delete(String email) throws Exception {
        Utilisateur u = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Votre email n'existe pas !!"));
        utilisateurRepository.delete(u);
        return true;
    }

    public String ajouterAmi(Long userId, Long amiId) throws Exception {
        Utilisateur user = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("L'utilisateur n'existe pas dans la base !!"));
        Utilisateur ami = utilisateurRepository.findById(amiId)
                .orElseThrow(() -> new RuntimeException("L'ami n'existe pas dans la base !!"));

        user.getAmis().add(ami);
        ami.getAmis().add(user);

        utilisateurRepository.save(user);
        utilisateurRepository.save(ami);

        return "Votre ami " + ami.getNom() + " " + ami.getPrenom() + " a été ajouté avec succès.";
    }

    public String supprimerAmi(Long userId, Long amiId) {
        Utilisateur user = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("L'utilisateur n'existe pas dans la base !!"));
        Utilisateur ami = utilisateurRepository.findById(amiId)
                .orElseThrow(() -> new RuntimeException("L'ami n'existe pas dans la base !!"));

        user.getAmis().remove(ami);
        ami.getAmis().remove(user);

        utilisateurRepository.save(user);
        utilisateurRepository.save(ami);

        return "Votre ami " + ami.getNom() + " " + ami.getPrenom() + " a été supprimé de votre liste.";
    }

    public UtulisateurDto modifier(Long id, UtulisateurDto dto) throws Exception {
        Utilisateur u = utilisateurRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        if (dto.getNom() != null) u.setNom(dto.getNom());
        if (dto.getPrenom() != null) u.setPrenom(dto.getPrenom());
        if (dto.getTelephone() != null) u.setTelephone(dto.getTelephone());
        if (dto.getDateNaissance() != null) u.setDateNaissance(dto.getDateNaissance());
        if (dto.getPhotoUrl() != null) u.setPhotoUrl(dto.getPhotoUrl());

        if (dto.getGenre() != null) u.setGenre(dto.getGenre());
        if (dto.getBio() != null) u.setBio(dto.getBio());
        if (dto.getAdresse() != null) u.setAdresse(dto.getAdresse());
        if (dto.getVille() != null) u.setVille(dto.getVille());

        u.setAccepteMusique(dto.isAccepteMusique());
        u.setAccepteAnimaux(dto.isAccepteAnimaux());
        u.setAccepteFumeur(dto.isAccepteFumeur());

        if (dto.getEmail() != null && !dto.getEmail().equals(u.getEmail())) {
            if (utilisateurRepository.existsByEmail(dto.getEmail())) {
                throw new RuntimeException("Cet email est déjà utilisé par un autre compte.");
            }
            u.setEmail(dto.getEmail());
        }

        if (dto.getMotDePasse() != null && !dto.getMotDePasse().isBlank()) {
            u.setMotDePasse(motDePasseService.hacher(dto.getMotDePasse()));
        }

        utilisateurRepository.save(u);
        return toDtoComplet(u); // 👈 CORRIGÉ — avant : utulisateurmapper.toDto(u) sans nombrePassagers
    }

    public List<UtulisateurDto> getAmis(Long userId) throws Exception {
        Utilisateur user = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable"));

        List<Utilisateur> amis = new ArrayList<>(user.getAmis());
        List<Utilisateur> tousUsers = utilisateurRepository.findAll();

        for (Utilisateur u : tousUsers) {
            if (u.getAmis().contains(user) && !amis.contains(u)) {
                amis.add(u);
            }
        }

        return amis.stream()
                .map(this::toDtoComplet) // 👈 CORRIGÉ — avant : utulisateurmapper::toDto
                .toList();
    }

    public List<UtulisateurDto> getSuggestions(Long userId) throws Exception {
        Utilisateur user = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable"));

        List<Utilisateur> mesAmis = new ArrayList<>(user.getAmis());
        List<Utilisateur> tousUsers = utilisateurRepository.findAll();

        for (Utilisateur u : tousUsers) {
            if (u.getAmis().contains(user) && !mesAmis.contains(u)) {
                mesAmis.add(u);
            }
        }

        List<Long> exclus = new ArrayList<>();
        exclus.add(userId);
        mesAmis.forEach(a -> exclus.add(a.getId()));

        return tousUsers.stream()
                .filter(u -> !exclus.contains(u.getId()))
                .map(this::toDtoComplet) // 👈 CORRIGÉ — avant : utulisateurmapper::toDto
                .toList();
    }



    public UtulisateurDto modifierRole(Long id, String nouveauRole) throws Exception {
        Utilisateur u = utilisateurRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        try {
            u.setRole(Role.valueOf(nouveauRole.toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Rôle invalide. Les rôles acceptés sont USER, ADMIN ou SUPER_ADMIN.");
        }

        utilisateurRepository.save(u);
        return toDtoComplet(u); // 👈 CORRIGÉ
    }

    @Transactional
    public void deleteById(Long id) {
        Utilisateur u = utilisateurRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        notificationRepository.deleteByDestinataireId(id);
        reservationRepository.deleteByPassagerId(id);
        avisRepository.deleteByAuteurIdOrDestinataireId(id, id);
        messageRepository.deleteByExpediteurIdOrDestinataireId(id, id);
        demandeAmiRepository.deleteByExpediteurIdOrDestinataireId(id, id);

        for (Utilisateur ami : new ArrayList<>(u.getAmis())) {
            ami.getAmis().remove(u);
            utilisateurRepository.save(ami);
        }
        u.getAmis().clear();

        List<Utilisateur> tousUsers = utilisateurRepository.findAll();
        for (Utilisateur autre : tousUsers) {
            if (autre.getAmis().contains(u)) {
                autre.getAmis().remove(u);
                utilisateurRepository.save(autre);
            }
        }
        utilisateurRepository.save(u);

        utilisateurRepository.delete(u);
    }

    public String demanderResetPassword(String email) throws MessagingException {
        Utilisateur u = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Aucun compte n'est associé à cet email."));

        String token = UUID.randomUUID().toString();
        u.setResetPasswordToken(token);
        u.setResetPasswordExpiration(LocalDateTime.now().plusMinutes(15));

        utilisateurRepository.save(u);

        emailService.envoyerEmailResetPassword(u.getEmail(), token);

        return "Un email de réinitialisation a été envoyé. Le lien est valide 15 minutes.";
    }

    public String resetPassword(String token, String nouveauMotDePasse) {
        Utilisateur u = utilisateurRepository.findByResetPasswordToken(token)
                .orElseThrow(() -> new RuntimeException("Lien invalide ou déjà utilisé."));

        if (u.getResetPasswordExpiration() == null
                || u.getResetPasswordExpiration().isBefore(LocalDateTime.now())) {
            u.setResetPasswordToken(null);
            u.setResetPasswordExpiration(null);
            utilisateurRepository.save(u);
            throw new RuntimeException("Ce lien a expiré. Veuillez refaire une demande.");
        }

        u.setMotDePasse(motDePasseService.hacher(nouveauMotDePasse));
        u.setResetPasswordToken(null);
        u.setResetPasswordExpiration(null);

        utilisateurRepository.save(u);

        return "Mot de passe réinitialisé avec succès.";
    }

    public Page<UtulisateurDto> rechercherUtilisateurs(String motCle, int page, int taille) {
        if (motCle == null || motCle.isBlank()) {
            throw new RuntimeException("Le mot-clé de recherche ne peut pas être vide.");
        }

        Pageable pageable = PageRequest.of(page, taille);
        Page<Utilisateur> resultats = utilisateurRepository.rechercherParNomOuPrenom(motCle.trim(), pageable);

        return resultats.map(u -> {
            UtulisateurDto dto = toDtoComplet(u); // 👈 CORRIGÉ — avant : utulisateurmapper.toDto(u)
            dto.setMotDePasse(null);
            return dto;
        });
    }



    public String renvoyerEmailVerification(String email) {
        Utilisateur u = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Aucun compte n'est associé à cet email."));

        if (u.isEstVerifie()) {
            throw new RuntimeException("Ce compte est déjà vérifié.");
        }

        if (u.getTokenVerificationExpiration() != null) {
            LocalDateTime dateEnvoiOriginal = u.getTokenVerificationExpiration().minusHours(24);
            if (dateEnvoiOriginal.isAfter(LocalDateTime.now().minusMinutes(2))) {
                throw new RuntimeException("Un email a déjà été envoyé récemment. Veuillez patienter avant de réessayer.");
            }
        }

        String token = UUID.randomUUID().toString();
        u.setTokenVerification(token);
        u.setTokenVerificationExpiration(LocalDateTime.now().plusHours(24));
        utilisateurRepository.save(u);

        emailService.envoyerEmailVerification(u.getEmail(), token);

        return "Un nouvel email de vérification a été envoyé.";
    }

    public Utilisateur verifierEmailEtRetournerUtilisateur(String token) {
        Utilisateur u = utilisateurRepository.findByTokenVerification(token)
                .orElseThrow(() -> new RuntimeException("Token invalide ou expiré."));

        if (u.getTokenVerificationExpiration() == null
                || u.getTokenVerificationExpiration().isBefore(LocalDateTime.now())) {
            u.setTokenVerification(null);
            u.setTokenVerificationExpiration(null);
            utilisateurRepository.save(u);
            throw new RuntimeException("Ce lien de vérification a expiré. Veuillez en redemander un.");
        }

        u.setEstVerifie(true);
        u.setTokenVerification(null);
        u.setTokenVerificationExpiration(null);
        utilisateurRepository.save(u);

        notificationService.creerNotification(
                u,
                null,
                TypeNotification.COMPTE_VERIFIE,
                "Votre compte a été vérifié avec succès !"
        );

        return u;
    }

    public boolean estVerifie(String email) {
        return utilisateurRepository.findByEmail(email)
                .map(Utilisateur::isEstVerifie)
                .orElse(false);
    }

    public UtulisateurDto affiche(String email) throws Exception {
        Utilisateur u = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
        return toDtoComplet(u);
    }

    public UtulisateurDto getuserbyid(Long id) throws Exception {
        Utilisateur u = utilisateurRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
        return toDtoComplet(u);
    }

    public List<UtulisateurDto> getAllUsers() {
        return utilisateurRepository.findAll().stream()
                .map(this::toDtoComplet)
                .toList();
    }
    public String verifierEmail(String token) {
        Utilisateur u = utilisateurRepository.findByTokenVerification(token)
                .orElseThrow(() -> new RuntimeException("Token invalide ou expiré."));

        if (u.getTokenVerificationExpiration() == null
                || u.getTokenVerificationExpiration().isBefore(LocalDateTime.now())) {
            u.setTokenVerification(null);
            u.setTokenVerificationExpiration(null);
            utilisateurRepository.save(u);
            throw new RuntimeException("Ce lien de vérification a expiré. Veuillez en redemander un.");
        }

        u.setEstVerifie(true);
        u.setTokenVerification(null);
        u.setTokenVerificationExpiration(null);
        utilisateurRepository.save(u);

        notificationService.creerNotification(
                u,
                null,
                TypeNotification.COMPTE_VERIFIE,
                "Votre compte a été vérifié avec succès !"
        );

        return "Email vérifié avec succès !";
    }
    @Transactional
    public void deleteById(Long id, boolean estSuperAdmin) {
        Utilisateur u = utilisateurRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        // 👇 CORRECTION : un rôle null (compte non vérifié / ancien compte) est considéré comme USER
        Role roleCible = (u.getRole() == null) ? Role.USER : u.getRole();

        if (!estSuperAdmin && roleCible != Role.USER) {
            throw new SecurityException("Seul un SUPER_ADMIN peut supprimer un ADMIN ou un SUPER_ADMIN.");
        }

        notificationRepository.deleteByDestinataireId(id);
        reservationRepository.deleteByPassagerId(id);
        avisRepository.deleteByAuteurIdOrDestinataireId(id, id);
        messageRepository.deleteByExpediteurIdOrDestinataireId(id, id);
        demandeAmiRepository.deleteByExpediteurIdOrDestinataireId(id, id);

        for (Utilisateur ami : new ArrayList<>(u.getAmis())) {
            ami.getAmis().remove(u);
            utilisateurRepository.save(ami);
        }
        u.getAmis().clear();

        List<Utilisateur> tousUsers = utilisateurRepository.findAll();
        for (Utilisateur autre : tousUsers) {
            if (autre.getAmis().contains(u)) {
                autre.getAmis().remove(u);
                utilisateurRepository.save(autre);
            }
        }
        utilisateurRepository.save(u);

        utilisateurRepository.delete(u);
    }

}