 package com.firstapp.courvoiturage.book.entity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

 @Data
 @Builder
 @NoArgsConstructor
 @AllArgsConstructor
 public class ContactRequest {

     @NotBlank(message = "Le prénom est obligatoire")
     private String prenom;

     @NotBlank(message = "Le nom est obligatoire")
     private String nom;

     @NotBlank(message = "L'email est obligatoire")
     @Email(message = "Email invalide")
     private String email;

     private String telephone;

     @NotBlank(message = "Le sujet est obligatoire")
     private String sujet;

     @NotBlank(message = "Le message ne peut pas être vide")
     @Size(max = 3000, message = "Le message est trop long (max 3000 caractères)")
     private String message;
 }