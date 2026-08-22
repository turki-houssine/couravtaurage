package com.firstapp.courvoiturage.book.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class CguPdfService {

    private static final float MARGE = 50;
    private static final float LARGEUR_UTILE = PDRectangle.A4.getWidth() - 2 * MARGE;
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();

    // Contenu des CGU — garde ça synchronisé avec le frontend (cgu.component.ts)
    private record Section(String titre, List<String> paragraphes, List<String> points) {}

    private List<Section> getSections() {
        List<Section> sections = new ArrayList<>();

        sections.add(new Section("1. Objet et acceptation", List.of(
                "Covoiturage TN est une plateforme de mise en relation entre conducteurs disposant de places libres et passagers souhaitant effectuer le même trajet. Les présentes conditions générales d'utilisation (CGU) encadrent l'accès et l'usage du site et de l'application.",
                "En créant un compte, en publiant un trajet ou en réservant une place, vous acceptez sans réserve l'intégralité des CGU. Si vous n'acceptez pas ces règles, vous devez cesser d'utiliser la plateforme."
        ), List.of()));

        sections.add(new Section("2. Compte utilisateur", List.of(
                "L'inscription est réservée aux personnes majeures. Vous vous engagez à fournir des informations exactes, à jour, et à conserver la confidentialité de vos identifiants."
        ), List.of(
                "Un seul compte par personne physique.",
                "Le numéro de téléphone et l'email doivent être vérifiables.",
                "Toute usurpation d'identité entraîne la suppression immédiate du compte.",
                "Vous êtes responsable de toute activité effectuée depuis votre compte."
        )));

        sections.add(new Section("3. Trajets et réservations", List.of(
                "Le conducteur définit librement l'itinéraire, l'horaire, le nombre de places et la participation aux frais. Le passager réserve une place et reçoit une confirmation lorsque le conducteur accepte la demande.",
                "Une réservation « en attente » n'est pas garantie : elle devient ferme uniquement au statut « confirmée ». Chaque partie doit respecter le lieu et l'heure de rendez-vous convenus."
        ), List.of(
                "Le conducteur doit disposer d'un permis valide et d'une assurance en cours.",
                "Le véhicule doit être en bon état de fonctionnement et conforme au contrôle technique.",
                "Les bagages autorisés sont indiqués dans l'annonce du trajet."
        )));

        sections.add(new Section("4. Participation aux frais et paiement", List.of(
                "Le covoiturage est un partage de frais et non une activité de transport rémunéré. Le montant demandé par le conducteur doit rester proportionné aux coûts réels du trajet (carburant, péage, usure).",
                "Le total affiché sur la réservation correspond au prix par place multiplié par le nombre de places réservées. Aucun frais caché n'est ajouté après confirmation."
        ), List.of()));

        sections.add(new Section("5. Annulation et absence", List.of(
                "Passager comme conducteur peuvent annuler depuis l'espace « Mes réservations ». L'autre partie est notifiée immédiatement et le motif est enregistré sur la réservation."
        ), List.of(
                "Annulation par le passager : la place est remise à disposition sur le trajet.",
                "Annulation par le conducteur : le passager est prévenu et peut rechercher un autre trajet.",
                "Annulation automatique : lorsqu'un trajet n'est pas confirmé avant l'heure de départ.",
                "Les annulations répétées et non justifiées peuvent limiter l'accès à la plateforme."
        )));

        sections.add(new Section("6. Règles de bonne conduite", List.of(
                "La confiance est au cœur du covoiturage. Tout comportement dangereux, discriminatoire, harcelant ou frauduleux est interdit et peut faire l'objet d'un signalement depuis la fiche du trajet."
        ), List.of(
                "Respect des horaires et du lieu de rendez-vous.",
                "Interdiction de transporter des marchandises illicites.",
                "Les avis publiés doivent être sincères et liés à un trajet réellement effectué."
        )));

        sections.add(new Section("7. Responsabilité de la plateforme", List.of(
                "Covoiturage TN agit uniquement comme intermédiaire technique. La plateforme n'est ni conducteur, ni transporteur, et n'est pas partie au contrat de covoiturage conclu entre les membres.",
                "Nous mettons en œuvre des moyens raisonnables pour vérifier les profils et assurer la disponibilité du service, sans pouvoir garantir l'exactitude de toutes les informations publiées par les membres."
        ), List.of()));

        sections.add(new Section("8. Modification, résiliation et litiges", List.of(
                "Les CGU peuvent être modifiées pour suivre l'évolution du service ou de la réglementation. Les membres sont informés des changements substantiels par email ou notification dans l'application.",
                "Vous pouvez supprimer votre compte à tout moment depuis vos paramètres. En cas de litige, une solution amiable est recherchée via notre service support avant toute action judiciaire. Le droit tunisien est applicable."
        ), List.of()));

        return sections;
    }

    public byte[] genererPdf() {
        try (PDDocument document = new PDDocument()) {
            PdfWriter writer = new PdfWriter(document);

            writer.newPage();
            writer.writeTitle("Conditions d'utilisation");
            writer.writeSubtitle("Version 2.1 — dernière mise à jour : août 2026 — Covoiturage TN");
            writer.spacer(20);

            for (Section s : getSections()) {
                writer.writeSectionTitle(s.titre());
                for (String p : s.paragraphes()) {
                    writer.writeParagraph(p);
                }
                for (String point : s.points()) {
                    writer.writeBullet(point);
                }
                writer.spacer(12);
            }

            writer.close();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();

        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la génération du PDF", e);
        }
    }

    // ---- petite classe interne pour gérer pagination + retour à la ligne ----
    private static class PdfWriter {
        private final PDDocument document;
        private PDPage page;
        private PDPageContentStream stream;
        private float y;

        PdfWriter(PDDocument document) throws IOException {
            this.document = document;
        }

        void newPage() throws IOException {
            if (stream != null) stream.close();
            page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = HAUTEUR_PAGE - MARGE;
        }

        void ensureSpace(float needed) throws IOException {
            if (y - needed < MARGE) newPage();
        }

        void writeTitle(String text) throws IOException {
            ensureSpace(30);
            stream.beginText();
            stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 20);
            stream.newLineAtOffset(MARGE, y);
            stream.showText(text);
            stream.endText();
            y -= 28;
        }

        void writeSubtitle(String text) throws IOException {
            ensureSpace(16);
            stream.beginText();
            stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
            stream.newLineAtOffset(MARGE, y);
            stream.showText(text);
            stream.endText();
            y -= 16;
        }

        void writeSectionTitle(String text) throws IOException {
            ensureSpace(24);
            stream.beginText();
            stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 13);
            stream.newLineAtOffset(MARGE, y);
            stream.showText(text);
            stream.endText();
            y -= 20;
        }

        void writeParagraph(String text) throws IOException {
            writeWrapped(text, 11, MARGE, LARGEUR_UTILE);
            y -= 8;
        }

        void writeBullet(String text) throws IOException {
            writeWrapped("• " + text, 11, MARGE + 10, LARGEUR_UTILE - 10);
        }

        void spacer(float amount) {
            y -= amount;
        }

        private void writeWrapped(String text, float fontSize, float x, float maxWidth) throws IOException {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            List<String> lines = wrapText(text, font, fontSize, maxWidth);

            for (String line : lines) {
                ensureSpace(fontSize + 4);
                stream.beginText();
                stream.setFont(font, fontSize);
                stream.newLineAtOffset(x, y);
                stream.showText(line);
                stream.endText();
                y -= (fontSize + 4);
            }
        }

        private List<String> wrapText(String text, PDType1Font font, float fontSize, float maxWidth) throws IOException {
            List<String> lines = new ArrayList<>();
            String[] words = text.split(" ");
            StringBuilder current = new StringBuilder();

            for (String word : words) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                float width = font.getStringWidth(candidate) / 1000 * fontSize;
                if (width > maxWidth && !current.isEmpty()) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(candidate);
                }
            }
            if (!current.isEmpty()) lines.add(current.toString());
            return lines;
        }

        void close() throws IOException {
            if (stream != null) stream.close();
        }
    }
}