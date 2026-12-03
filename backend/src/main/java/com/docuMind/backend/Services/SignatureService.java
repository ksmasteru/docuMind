package com.docuMind.backend.services;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Service;

import com.docuMind.backend.exception.InvalidSignatureException;
import com.docuMind.backend.exception.UserNotFoundException;
import com.docuMind.backend.model.User;
import com.docuMind.backend.model.UserSignature;
import com.docuMind.backend.repository.UserRepository;
import com.docuMind.backend.repository.UserSignatureRepository;

import jakarta.transaction.Transactional;

// The signatures (plan_notifications_registry_stock_signatures.md, §6). Each person draws theirs once in
// « Mon compte »; what they sign then keeps the id of the signature they had (stamped by SubmissionService
// when a report is sent, TaskService when it is approved, InterventionService when a workshop step is
// validated), and the PDFs show that one. The fingerprint behind a report's QR code covers its
// signature's image (ReportVerification).
@Service
public class SignatureService {
    // a drawn signature is a few kB; this leaves room for a large pad, not for a photo
    public static final int MAX_BYTES = 200 * 1024;
    static final int MAX_SIDE = 2000;
    static final int MIN_SIDE = 20;
    // fewer drawn pixels than this is an empty pad (or a dot), not a signature
    static final int MIN_INK_PIXELS = 40;

    private static final String PREFIX = "data:image/png;base64,";

    private final UserSignatureRepository signatureRepository;
    private final UserRepository userRepository;

    public SignatureService(UserSignatureRepository signatureRepository, UserRepository userRepository)
    {
        this.signatureRepository = signatureRepository;
        this.userRepository = userRepository;
    }

    // ------------------------------------------------------------------ « Mon compte »

    // the caller's current signature, empty when he has none
    @Transactional // the image is loaded lazily
    public Optional<UserSignature> current(String email)
    {
        String id = currentId(email);
        return id == null ? Optional.empty() : signatureRepository.findById(id).map(s -> { s.getImage(); return s; });
    }

    // a new drawing becomes his signature; the ones before stay with what they signed
    @Transactional
    public UserSignature save(String email, String dataUrl)
    {
        byte[] png = decodePng(dataUrl);
        User user = userRepository.findByEmail(email).orElseThrow(() -> new UserNotFoundException("no user " + email));
        UserSignature saved = signatureRepository.saveAndFlush(new UserSignature(email, png));
        user.setSignatureId(saved.getId());
        userRepository.save(user);
        return saved;
    }

    // he signs nothing from now on until he draws a new one; what he signed keeps its signature
    @Transactional
    public void clear(String email)
    {
        userRepository.findByEmail(email).ifPresent(user -> {
            user.setSignatureId(null);
            userRepository.save(user);
        });
    }

    // ------------------------------------------------------------------ for what is signed

    // the id to stamp on what this person signs now; null when he has no signature
    public String currentId(String email)
    {
        if (email == null)
            return null;
        return userRepository.findByEmail(email).map(User::getSignatureId).orElse(null);
    }

    // a stamped signature as the PDF shows it; null for none, or one that can't be found
    @Transactional
    public String dataUri(String signatureId)
    {
        if (signatureId == null)
            return null;
        return signatureRepository.findById(signatureId)
            .map(s -> PREFIX + Base64.getEncoder().encodeToString(s.getImage()))
            .orElse(null);
    }

    // the SHA-256 of a stamped signature's image, recomputed from its bytes: the fingerprint of the report
    // it signs covers it. null when it can't be found (the report then reads as altered)
    @Transactional
    public String hashOf(String signatureId)
    {
        if (signatureId == null)
            return null;
        return signatureRepository.findById(signatureId).map(s -> sha256(s.getImage())).orElse(null);
    }

    // ------------------------------------------------------------------ checking a drawing

    // "data:image/png;base64,…" → the PNG, refused (400) when it isn't one, is too large, or is empty
    static byte[] decodePng(String dataUrl)
    {
        if (dataUrl == null || !dataUrl.startsWith(PREFIX))
            throw new InvalidSignatureException("La signature doit être une image PNG (data:image/png;base64,…).");
        byte[] png;
        try {
            png = Base64.getDecoder().decode(dataUrl.substring(PREFIX.length()).getBytes(StandardCharsets.US_ASCII));
        }
        catch (IllegalArgumentException e) {
            throw new InvalidSignatureException("La signature n'a pas pu être lue.");
        }
        if (png.length > MAX_BYTES)
            throw new InvalidSignatureException("La signature est trop lourde (" + (png.length / 1024) + " ko, " + (MAX_BYTES / 1024) + " ko au plus).");
        if (png.length < 8 || (png[0] & 0xFF) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G')
            throw new InvalidSignatureException("La signature doit être une image PNG.");
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(png));
        }
        catch (IOException e) {
            image = null;
        }
        if (image == null)
            throw new InvalidSignatureException("La signature n'a pas pu être lue.");
        if (image.getWidth() > MAX_SIDE || image.getHeight() > MAX_SIDE || image.getWidth() < MIN_SIDE || image.getHeight() < MIN_SIDE)
            throw new InvalidSignatureException("La signature doit mesurer entre " + MIN_SIDE + " et " + MAX_SIDE + " pixels de côté.");
        if (inkPixels(image, MIN_INK_PIXELS) < MIN_INK_PIXELS)
            throw new InvalidSignatureException("La signature est vide : dessinez-la avant d'enregistrer.");
        return png;
    }

    // the drawn pixels (not transparent, not white), counted up to enough
    private static int inkPixels(BufferedImage image, int enough)
    {
        int ink = 0;
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
            {
                int argb = image.getRGB(x, y);
                int alpha = argb >>> 24;
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                if (alpha > 32 && (r < 200 || g < 200 || b < 200) && ++ink >= enough)
                    return ink;
            }
        return ink;
    }

    static String sha256(byte[] bytes)
    {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        }
        catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is missing from this JVM", e);
        }
    }
}
