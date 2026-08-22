package com.firstapp.courvoiturage.book.exeception;

public class NotificationNotFoundException extends RuntimeException {
    public NotificationNotFoundException(Long id) {
        super("Notification introuvable avec l'id : " + id);
    }
}