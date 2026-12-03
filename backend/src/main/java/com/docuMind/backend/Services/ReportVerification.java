package com.docuMind.backend.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.docuMind.backend.model.CheckListAnswer;
import com.docuMind.backend.model.CheckListSubmission;
import com.docuMind.backend.model.CheckPoint;
import com.docuMind.backend.model.CheckReport;

// What makes a printed report checkable:
//   - a random code per report, printed with a QR code of its verification URL
//   - a fingerprint of the report's content, taken when it's sent and recomputed on each check
// A QR code can't stop anyone editing a PDF: it sends whoever holds the paper to the server's
// copy, which they can't edit, to compare with what they read.
@Component
public class ReportVerification {

    // Crockford's base32: no I, L, O or U, so a code read off paper can't be mistyped between
    // look-alikes (normalize maps them back)
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    // 16 characters × 5 bits = 80 random bits: not guessable, even without the rate limit
    public static final int CODE_LENGTH = 16;

    private final SecureRandom random = new SecureRandom();

    // a stamped signature → the SHA-256 of its image (SignatureService.hashOf), set by Spring. Built by
    // hand (the tests), there is none: a signed report's signature then reads as missing
    private Function<String, String> signatureHash = id -> null;

    @Autowired(required = false)
    void setSignatureService(SignatureService signatures)
    {
        this.signatureHash = signatures::hashOf;
    }

    // where the QR codes point: the frontend's /verify/{code} page
    private final String baseUrl;

    // VERIFY_BASE_URL first, then the frontend's own URL (FRONT_END_URL), else local Vite.
    // A printed QR code keeps this URL forever: it must be an address that lasts.
    public ReportVerification(@Value("${app.verify.base-url:}") String baseUrl,
                              @Value("${app.cors.frontend-url:}") String frontendUrl)
    {
        String url = !baseUrl.isBlank() ? baseUrl : !frontendUrl.isBlank() ? frontendUrl : "http://localhost:5173";
        this.baseUrl = url.replaceAll("/+$", "");
    }

    public String newCode()
    {
        char[] code = new char[CODE_LENGTH];
        for (int i = 0; i < CODE_LENGTH; i++)
            code[i] = ALPHABET[random.nextInt(ALPHABET.length)];
        return new String(code);
    }

    // "7K3F9QXM2B4C8DHN" → "7K3F-9QXM-2B4C-8DHN", as printed and shown
    public static String format(String code)
    {
        return String.join("-", code.split("(?<=\\G.{4})"));
    }

    // what someone typed or scanned → the stored code, or null if it can't be one.
    // Dashes, spaces and case don't matter; O → 0 and I / L → 1 like Crockford's base32.
    public static String normalize(String input)
    {
        if (input == null)
            return null;
        String code = input.toUpperCase().replaceAll("[\\s-]", "")
                .replace('O', '0').replace('I', '1').replace('L', '1');
        return code.matches("[0-9A-HJKMNP-TV-Z]{" + CODE_LENGTH + "}") ? code : null;
    }

    public String urlFor(String code)
    {
        return baseUrl + "/verify/" + format(code);
    }

    // SHA-256 over the report's content, in a fixed order. Each value is written with its length
    // ("5:hello", "-" for null) so no two different reports can produce the same text.
    // submittedAt counts to the second: the database keeps microseconds, the JVM may have more.
    public String fingerprint(CheckListSubmission submission)
    {
        String signature = submission.getAuthorSignatureId() == null ? null : signatureHash.apply(submission.getAuthorSignatureId());
        return fingerprint(submission, signature);
    }

    // signatureHash: the SHA-256 of the author's signature image. A report sent without a signature adds
    // nothing, so its text is exactly the one of before signatures and every report already printed still
    // checks as authentic. A signed one adds it: another image, or a missing one, reads as altered.
    String fingerprint(CheckListSubmission submission, String signatureHash)
    {
        StringBuilder text = new StringBuilder("v1|");
        field(text, submission.getTemplate().getId());
        field(text, submission.getEquipment());
        field(text, submission.getInspectionDate() == null ? null : submission.getInspectionDate().toString());
        field(text, submission.getUserId());
        field(text, submission.getStatus().name());
        field(text, submission.getRemarks());
        field(text, submission.getTaskId());
        field(text, submission.getExtraParts());
        field(text, submission.getSubmittedAt() == null ? null : String.valueOf(submission.getSubmittedAt().getEpochSecond()));
        submission.getAnswers().stream()
                .sorted(Comparator.comparingInt((CheckListAnswer a) -> a.getItem().getPosition())
                        .thenComparing(a -> a.getItem().getId()))
                .forEach(a -> {
                    field(text, a.getItem().getId());
                    field(text, a.getValue());
                    field(text, a.getComment());
                });
        // the renamed parts and the manager's version (2026-12): only when there are, so every report already
        // printed keeps its fingerprint
        if (submission.getPartNames() != null)
            field(text, "parts:" + submission.getPartNames());
        if (submission.getEditedBy() != null)
            field(text, "editedBy:" + submission.getEditedBy() + "|" + submission.getPreviousSubmissionId());
        if (submission.getAuthorSignatureId() != null)
        {
            field(text, "signature");
            field(text, signatureHash);
        }
        return sha256(text.toString());
    }

    // The same for a check report (levée de doute): what its PDF prints, the points' twin readings and
    // limits included (they live on its points, which never change once the check is sent).
    // "c1|" so a check's text can never be read as a checklist's.
    public String fingerprint(CheckReport report, Map<String, CheckPoint> points)
    {
        StringBuilder text = new StringBuilder("c1|");
        field(text, report.getTaskId());
        field(text, String.valueOf(report.getAlertNumber()));
        field(text, report.getTechnicianEmail());
        field(text, String.valueOf(report.getRound()));
        field(text, String.valueOf(report.getSubmittedAt().getEpochSecond()));
        field(text, name(report.getArrivalState()));
        field(text, name(report.getVerdict()));
        field(text, name(report.getFalseAlarmCause()));
        field(text, name(report.getInconclusiveReason()));
        field(text, String.valueOf(report.isUrgentStop()));
        field(text, report.getComment());
        field(text, report.getCanHandle() == null ? null : report.getCanHandle().toString());
        field(text, report.getHandleMessage());
        field(text, report.getEstimatedHours() == null ? null : report.getEstimatedHours().toString());
        field(text, report.getPartsNeeded());
        field(text, name(report.getCannotHandleReason()));
        field(text, report.getCannotHandleComment());
        for (CheckReport.Result r : report.getResults()) {
            CheckPoint point = points.get(r.getPointId());
            field(text, r.getPointId());
            field(text, r.getLabel());
            field(text, name(r.getKind()));
            field(text, r.getUnit());
            field(text, name(r.getResult()));
            field(text, r.getReading() == null ? null : r.getReading().toString());
            field(text, r.getComment());
            field(text, String.join(",", r.getPhotos()));
            field(text, point == null || point.getTwinValue() == null ? null : point.getTwinValue().toString());
            field(text, point == null || point.getWarnLimit() == null ? null : point.getWarnLimit().toString());
            field(text, point == null || point.getCritLimit() == null ? null : point.getCritLimit().toString());
        }
        for (CheckReport.Section section : report.getSections()) {
            field(text, section.getTitle());
            field(text, section.getComment());
            field(text, String.join(",", section.getPhotos()));
        }
        return sha256(text.toString());
    }

    private static String sha256(String text)
    {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is missing from this JVM", e);
        }
    }

    private static String name(Enum<?> value)
    {
        return value == null ? null : value.name();
    }

    private static void field(StringBuilder text, String value)
    {
        if (value == null)
            text.append("-|");
        else
            text.append(value.length()).append(':').append(value).append('|');
    }
}
