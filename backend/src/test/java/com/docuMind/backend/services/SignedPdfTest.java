package com.docuMind.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import javax.imageio.ImageIO;

import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import com.docuMind.backend.model.ExpertiseDossier;
import com.docuMind.backend.model.ExpertiseReportV2;
import com.docuMind.backend.model.SubmissionReport;
import com.docuMind.backend.model.SubmissionReport.ReportRow;
import com.docuMind.backend.model.SubmissionReport.Review;
import com.docuMind.backend.model.SubmissionReport.Signatures;

// The drawn signatures in the four PDFs that print them (plan_notifications_registry_stock_signatures.md,
// §6): each is rendered signed and unsigned, with the real templates and fonts, and the signed one has
// its signature images. Without Spring or a database; the PDFs land in target/pdf-preview/ to look at.
class SignedPdfTest {

    private static final Path OUT = Path.of("target", "pdf-preview");
    private static final String AUTHOR = signature(new Color(0x10, 0x22, 0x3f));
    private static final String REVIEWER = signature(new Color(0x1a, 0x75, 0xbc));

    @Test
    void theChecklistsVisaShowsTheAuthorsAndTheReviewersSignatures() throws IOException
    {
        SubmissionReport report = new SubmissionReport("Checklist du pont roulant", "Inspection", 1, null,
                "8e8c5c3e-1f2a-4b6c-9d0e-123456789abc", "MP1", "12/10/2026", "Hicham Essaquy", "12/10/2026 10:30",
                "CONFORME", null, List.of(new ReportRow(1, "Affichage de la charge MAX", null, false, "bon", null, null)),
                List.of(), null, null, new Review("APPROVED", "Karim Manager", "13/10/2026 09:00", null, List.of()));

        byte[] unsigned = service().render(report);
        byte[] signed = service().render(report.withSignatures(new Signatures(AUTHOR, REVIEWER)));
        save("checklist-signed.pdf", signed);

        assertEquals(images(unsigned) + 2, images(signed), "the author's and the reviewer's");
        assertTrue(text(signed).contains("Validé électroniquement par Karim Manager le 13/10/2026 09:00"), "the approval line stays");
    }

    @Test
    void theControlSheetsBoxShowsItsAuthorsSignature() throws IOException
    {
        SubmissionReport report = new SubmissionReport("Fiche de contrôle usinage", "Inspection", 1, null,
                "8e8c5c3e-1f2a-4b6c-9d0e-123456789abc", "PHB2-0412", "06/10/2026", "Sara Alami", "06/10/2026 14:32",
                "CONFORME", null, List.of(row(1, "Identification : Type de pièce", "Roue")), List.of(), null,
                new SubmissionReport.Paper("EN-PFD-MIC-01", "2.0", "29/03/2024", true));

        byte[] unsigned = service().render(report);
        byte[] signed = service().render(report.withSignatures(new Signatures(AUTHOR, null)));
        save("control-sheet-signed.pdf", signed);

        assertEquals(images(unsigned) + 1, images(signed));
        assertTrue(text(signed).contains("Responsable qualité"), "the box");
    }

    @Test
    void theV2ReportAndTheFinalFileShowTheirSignatures() throws IOException
    {
        SubmissionPdfService service = service();
        SubmissionReport report = new SubmissionReport("Rapport d'expertise V2 démontage", "Inspection", 1, null,
                "43c75b1a-7d1e-4c2b-9a51-0f6b2c1d9e88", "23AP08", "22/02/2024", "Hicham Essaquy", "22/02/2024 16:00",
                "CONFORME", "RAS", List.of(row(1, "Informations générales : Client", "OCP S.A"),
                        row(2, "Informations générales : Type", "ME300-400")), List.of(), null, null);
        ExpertiseReportV2.Trace trace = new ExpertiseReportV2.Trace("AT-00005", "Démontage + expertise", 1, 1,
                "Responsable atelier", "23/02/2024", "9", null, "21/11/2026 18:00", false);
        SubmissionReport signedReport = report.withSignatures(new Signatures(AUTHOR, REVIEWER));

        byte[] unsigned = service.render(report, trace);
        byte[] signed = service.render(signedReport, trace);
        save("expertise-v2-signed.pdf", signed);
        // « Rédigé par » and « Vérifié par »
        assertEquals(images(unsigned) + 2, images(signed));

        ExpertiseReportV2 dismantling = ExpertiseReportV2.of(signedReport, service.drawings(), trace);
        byte[] dossierUnsigned = service.renderDossier(dossier(dismantling, null));
        byte[] dossierSigned = service.renderDossier(dossier(dismantling, REVIEWER));
        save("dossier-signed.pdf", dossierSigned);
        // the « Validation du dossier » box of the Responsable atelier
        assertEquals(images(dossierUnsigned) + 1, images(dossierSigned));
    }

    // ------------------------------------------------------------------ helpers

    private static ExpertiseDossier dossier(ExpertiseReportV2 dismantling, String leadSignature)
    {
        return new ExpertiseDossier("AT-00005", "23AP08", "ME300-400", "OCP S.A", "21/11/2026 18:00",
                "19 · Dossier final + livraison", "Pompe remise en état", null, "reuse",
                List.of(new ExpertiseReportV2.Field("Client", "OCP S.A")), dismantling.summary().tiles(),
                null, null, List.of(), List.of(), null, List.of(), List.of(), null, dismantling, null,
                List.of(), List.of(),
                List.of(new ExpertiseDossier.Signature("Responsable atelier", "Karim", "23/02/2024", leadSignature)));
    }

    private static ReportRow row(int position, String label, String value)
    {
        return new ReportRow(position, label, null, false, value, null, null, List.of(), "TEXT", null, List.of(), null);
    }

    // what spring-boot-starter-thymeleaf configures, minus the application context (SubmissionPdfServiceTest)
    private static SubmissionPdfService service()
    {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return new SubmissionPdfService(engine);
    }

    // a drawn signature as the pad sends it: a transparent PNG with one stroke
    private static String signature(Color ink)
    {
        BufferedImage image = new BufferedImage(400, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(ink);
        g.setStroke(new BasicStroke(4));
        g.drawLine(10, 90, 150, 20);
        g.drawLine(150, 20, 390, 80);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        }
        catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
    }

    // the images drawn on the pages, every page counted
    private static int images(byte[] pdf) throws IOException
    {
        int count = 0;
        try (PDDocument document = PDDocument.load(pdf)) {
            for (PDPage page : document.getPages())
            {
                PDResources resources = page.getResources();
                for (COSName name : resources.getXObjectNames())
                    if (resources.getXObject(name) instanceof PDImageXObject)
                        count++;
            }
        }
        return count;
    }

    private static String text(byte[] pdf) throws IOException
    {
        try (PDDocument document = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
        }
    }

    private static void save(String name, byte[] pdf) throws IOException
    {
        Files.createDirectories(OUT);
        Files.write(OUT.resolve(name), pdf);
    }
}
