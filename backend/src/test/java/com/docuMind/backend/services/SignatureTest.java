package com.docuMind.backend.services;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.docuMind.backend.exception.InvalidSignatureException;
import com.docuMind.backend.model.CheckListAnswer;
import com.docuMind.backend.model.CheckListItem;
import com.docuMind.backend.model.CheckListSubmission;
import com.docuMind.backend.model.CheckListTemplate;
import com.docuMind.backend.model.enums.SubmissionStatus;

// The drawn signatures (plan_notifications_registry_stock_signatures.md, §6): what a drawing must be to be
// kept, and how a signed report's fingerprint covers it while an unsigned one keeps its old fingerprint.
// Without Spring or a database.
class SignatureTest {

    // ------------------------------------------------------------------ the drawing

    @Test
    void aDrawnPngIsKeptAsItIs() throws IOException
    {
        byte[] png = drawing(300, 100, true);
        assertArrayEquals(png, SignatureService.decodePng(dataUrl(png)));
    }

    @Test
    void anythingElseIsRefused() throws IOException
    {
        assertThrows(InvalidSignatureException.class, () -> SignatureService.decodePng(null));
        // not a PNG data URL
        assertThrows(InvalidSignatureException.class, () -> SignatureService.decodePng("data:image/jpeg;base64,AAAA"));
        assertThrows(InvalidSignatureException.class, () -> SignatureService.decodePng("data:image/png;base64,%%%"));
        // a JPEG behind a PNG prefix
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        BufferedImage rgb = new BufferedImage(300, 100, BufferedImage.TYPE_INT_RGB);
        ImageIO.write(rgb, "jpg", jpeg);
        assertThrows(InvalidSignatureException.class, () -> SignatureService.decodePng(dataUrl(jpeg.toByteArray())));
        // an empty pad
        assertThrows(InvalidSignatureException.class, () -> SignatureService.decodePng(dataUrl(drawing(300, 100, false))));
        // too small, too large
        assertThrows(InvalidSignatureException.class, () -> SignatureService.decodePng(dataUrl(drawing(10, 10, true))));
        assertThrows(InvalidSignatureException.class, () -> SignatureService.decodePng(dataUrl(drawing(2500, 100, true))));
        byte[] heavy = new byte[SignatureService.MAX_BYTES + 1];
        System.arraycopy(drawing(300, 100, true), 0, heavy, 0, 8);
        assertThrows(InvalidSignatureException.class, () -> SignatureService.decodePng(dataUrl(heavy)));
    }

    // ------------------------------------------------------------------ the fingerprint

    // The fingerprint of the report below as ReportVerification computed it before signatures existed
    // (git HEAD of 2026-11-21): an unsigned report must keep it, or every report already printed would
    // read as altered.
    private static final String UNSIGNED_BEFORE = "9faa843be9586f882aab6cdf1ed9a98ffa1fc09e83bcc28e23145ef2ccb78dac";

    @Test
    void anUnsignedReportKeepsTheFingerprintItHadBeforeSignatures()
    {
        ReportVerification verification = new ReportVerification("", "");
        assertEquals(UNSIGNED_BEFORE, verification.fingerprint(submission(null)));
        assertEquals(UNSIGNED_BEFORE, verification.fingerprint(submission(null), "ignored without a signature"));
    }

    @Test
    void aSignedReportsFingerprintCoversItsSignature()
    {
        ReportVerification verification = new ReportVerification("", "");
        String signed = verification.fingerprint(submission("sig-1"), "aaaa");
        assertNotEquals(UNSIGNED_BEFORE, signed, "signing changes it");
        assertEquals(signed, verification.fingerprint(submission("sig-1"), "aaaa"), "same signature, same fingerprint");
        assertNotEquals(signed, verification.fingerprint(submission("sig-1"), "bbbb"), "another image");
        assertNotEquals(signed, verification.fingerprint(submission("sig-1"), null), "a missing image");
        // built by hand there is no SignatureService: the image reads as missing, never as unsigned
        assertNotEquals(UNSIGNED_BEFORE, verification.fingerprint(submission("sig-1")));
    }

    // ------------------------------------------------------------------ helpers

    // a PNG of width × height, transparent, with a stroke drawn across when inked
    private static byte[] drawing(int width, int height, boolean inked) throws IOException
    {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        if (inked)
        {
            Graphics2D g = image.createGraphics();
            g.setColor(new Color(0x10, 0x22, 0x3f));
            g.setStroke(new BasicStroke(3));
            g.drawLine(2, height / 2, width - 2, height / 3);
            g.dispose();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static String dataUrl(byte[] png)
    {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png);
    }

    // the same report as ReportVerificationTest's, signed with signatureId (null: unsigned)
    static CheckListSubmission submission(String signatureId)
    {
        CheckListTemplate template = new CheckListTemplate();
        template.setId("template-1");
        CheckListSubmission submission = new CheckListSubmission();
        submission.setTemplate(template);
        submission.setEquipment("MP1");
        submission.setInspectionDate(LocalDate.of(2026, 10, 6));
        submission.setUserId("tech@phova.ma");
        submission.setStatus(SubmissionStatus.CONFORME);
        submission.setRemarks("Pont");
        submission.setAnswers(List.of(answer(1, "I1", "bon", "RAS"), answer(2, "I2", "500", null)));
        submission.setAuthorSignatureId(signatureId);
        return submission;
    }

    private static CheckListAnswer answer(int position, String itemId, String value, String comment)
    {
        CheckListItem item = new CheckListItem();
        item.setId(itemId);
        item.setPosition(position);
        CheckListAnswer answer = new CheckListAnswer();
        answer.setItem(item);
        answer.setValue(value);
        answer.setComment(comment);
        return answer;
    }
}
