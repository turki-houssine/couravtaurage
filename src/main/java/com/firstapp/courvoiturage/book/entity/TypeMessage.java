package com.firstapp.courvoiturage.book.entity;

public enum TypeMessage {
    TEXTE,
    VOCAL,
    IMAGE,  // photo envoyée via Cloudinary (mediaUrl)
    VIDEO,  // vidéo envoyée via Cloudinary (mediaUrl)
    APPEL   // trace d'un appel vocal/vidéo dans la conversation
}
