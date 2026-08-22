package com.firstapp.courvoiturage.book.service;

import org.springframework.stereotype.Service;

import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.InitialDirContext;
import java.util.Hashtable;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class EmailValidationService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private static final Set<String> DOMAINES_JETABLES = Set.of(
            "mailinator.com", "yopmail.com", "guerrillamail.com",
            "tempmail.com", "10minutemail.com", "fakeinbox.com",
            "trashmail.com", "throwawaymail.com", "sharklasers.com"
    );

    public void validerOuLever(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new RuntimeException("Le format de l'email est invalide.");
        }

        String domaine = email.substring(email.indexOf('@') + 1).toLowerCase();

        if (DOMAINES_JETABLES.contains(domaine)) {
            throw new RuntimeException("Les adresses email jetables ne sont pas autorisées.");
        }

        if (!possedeMxRecord(domaine)) {
            throw new RuntimeException("Ce domaine email n'existe pas ou ne peut pas recevoir de mails.");
        }
    }

    private boolean possedeMxRecord(String domaine) {
        try {
            Hashtable<String, String> env = new Hashtable<>();
            env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
            env.put("com.sun.jndi.dns.timeout.initial", "2000"); // 👈 timeout pour pas bloquer l'app
            env.put("com.sun.jndi.dns.timeout.retries", "1");
            InitialDirContext ctx = new InitialDirContext(env);
            Attributes attrs = ctx.getAttributes(domaine, new String[]{"MX"});
            Attribute attr = attrs.get("MX");
            return attr != null && attr.size() > 0;
        } catch (NamingException e) {
            return false;
        }
    }
}