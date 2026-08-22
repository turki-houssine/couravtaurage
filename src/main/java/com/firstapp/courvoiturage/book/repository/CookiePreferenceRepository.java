package com.firstapp.courvoiturage.book.repository;
import com.firstapp.courvoiturage.book.entity.CookiePreference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CookiePreferenceRepository extends JpaRepository<CookiePreference, Long> {
    Optional<CookiePreference> findByAnonymousId(String anonymousId);
    Optional<CookiePreference> findByUserEmail(String userEmail);
}