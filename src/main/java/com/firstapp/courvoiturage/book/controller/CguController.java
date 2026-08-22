package com.firstapp.courvoiturage.book.cgu;

import com.firstapp.courvoiturage.book.DTO.CguAcceptanceDto;
import com.firstapp.courvoiturage.book.service.CguAcceptanceService;
import com.firstapp.courvoiturage.book.service.CguPdfService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cgu")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class CguController {

    private final CguAcceptanceService acceptanceService;
    private final CguPdfService pdfService;

    @GetMapping("/statut")
    public ResponseEntity<CguAcceptanceDto> getStatut(@RequestParam(required = false) String anonymousId) {
        return ResponseEntity.ok(acceptanceService.getStatut(anonymousId));
    }

    @PostMapping("/accepter")
    public ResponseEntity<CguAcceptanceDto> accepter(
            @RequestBody CguAcceptanceDto dto,
            HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        return ResponseEntity.ok(acceptanceService.accepter(dto.getAnonymousId(), ip));
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> telechargerPdf() {
        byte[] pdf = pdfService.genererPdf();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(
                ContentDisposition.inline().filename("CGU-Covoiturage-TN-v2.1.pdf").build()
        );

        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}