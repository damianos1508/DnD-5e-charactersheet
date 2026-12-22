package dev.charsheet.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PdfExporterTest {

    @TempDir
    private Path folder;

    private PdfExporter exporter;

    @BeforeEach
    void setUp() throws IOException {
        exporter = new PdfExporter(MiniForm.write(folder.resolve("form.pdf")).toString());
    }

    @Test
    void fillsTextCheckBoxesAndChoicesInHelvetica() throws IOException {
        try (PDDocument pdf = export(Map.of("name", "Åsa Ŧhe Bold", "race", "High Elf",
                "save.STRENGTH.proficient", "true", "attack.1.name", "Dagger", "attack.1.ability", "STRENGTH"))) {
            PDAcroForm form = pdf.getDocumentCatalog().getAcroForm();

            assertThat(form.getField("Charaktername_page1").getValueAsString()).isEqualTo("Åsa ?he Bold");
            assertThat(form.getField("Charaktername_page2").getValueAsString()).isEqualTo("Åsa ?he Bold");
            assertThat(form.getField("Volk").getValueAsString()).isEqualTo("High Elf");
            assertThat(((PDCheckBox) form.getField("StrProf")).isChecked()).isTrue();
            assertThat(form.getField("Attr1").getValueAsString()).contains("Stä");
            assertThat(form.getField("Volk").getCOSObject().getString(COSName.DA)).isEqualTo("0 g /Helv 0 Tf");
            assertThat(pdf.getNumberOfPages()).isEqualTo(1);
        }
    }

    @Test
    void removesTheCalculationsOfTheForm() throws IOException {
        try (PDDocument pdf = export(Map.of("ability.STRENGTH.modifier", "+3"))) {
            PDAcroForm form = pdf.getDocumentCatalog().getAcroForm();

            assertThat(form.getField("StrMod").getValueAsString()).isEqualTo("+3");
            assertThat(form.getField("StrMod").getCOSObject().containsKey(COSName.AA)).isFalse();
            assertThat(pdf.getDocumentCatalog().getNames().getJavaScript()).isNull();
        }
    }

    @Test
    void continuesWhatDoesNotFitOnAnExtraPage() throws IOException {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("name", "Vex\nthe Second"); // a line break only the API lets through
        values.put("features", IntStream.rangeClosed(1, 9).mapToObj(i -> "Feature " + i)
                .collect(Collectors.joining("\n")));
        for (int i = 1; i <= 6; i++) {
            values.put("attack." + i + ".name", "Attack " + i);
            values.put("attack." + i + ".summary", "Attack " + i + " +5, 1d6");
        }

        try (PDDocument pdf = export(values)) {
            PDAcroForm form = pdf.getDocumentCatalog().getAcroForm();
            String extraPage = new PDFTextStripper().getText(pdf);

            assertThat(form.getField("Klassenmerkmale1").getValueAsString())
                    .isEqualTo("Feature 1\nFeature 2\nFeature 3");
            assertThat(form.getField("Klassenmerkmale2").getValueAsString())
                    .isEqualTo("Feature 4\nFeature 5\n(continued on the extra page)");
            assertThat(form.getField("Angriff5").getValueAsString()).isEqualTo("Attack 5");
            assertThat(pdf.getNumberOfPages()).isEqualTo(2);
            assertThat(extraPage).contains("Vex the Second, continued", "Features", "Feature 6", "Feature 9",
                    "Attacks", "Attack 6 +5, 1d6");
            assertThat(extraPage).doesNotContain("Feature 5", "Attack 5 +5");
        }
    }

    @Test
    void makesTheTypeSmallerBeforeAnExtraPage() throws IOException {
        try (PDDocument pdf = export(Map.of("features", IntStream.rangeClosed(1, 7).mapToObj(i -> "Feature " + i)
                .collect(Collectors.joining("\n"))))) {
            PDTextField last = (PDTextField) pdf.getDocumentCatalog().getAcroForm().getField("Klassenmerkmale2");

            assertThat(last.getValueAsString()).isEqualTo("Feature 4\nFeature 5\nFeature 6\nFeature 7");
            assertThat(last.getDefaultAppearance()).contains("/Helv 7.5 Tf");
            assertThat(pdf.getNumberOfPages()).isEqualTo(1);
        }
    }

    @Test
    void makesOnlyALineThatIsTooLongSmallerButKeepsItReadable() throws IOException {
        Map<String, String> sizes = Map.of("Rapiers", "/Helv 7 Tf",
                "Hand crossbows, longswords, rapiers, shortswords", "/Helv 6 Tf",
                "Hand crossbows, longswords, rapiers, shortswords, whips, nets and blowguns", "/Helv 5 Tf");
        for (Map.Entry<String, String> line : sizes.entrySet()) {
            try (PDDocument pdf = export(Map.of("otherWeapons", line.getKey()))) {
                PDTextField field = (PDTextField) pdf.getDocumentCatalog().getAcroForm().getField("SonstigeWaffen");

                assertThat(field.getValueAsString()).isEqualTo(line.getKey());
                assertThat(field.getDefaultAppearance()).contains(line.getValue());
            }
        }
    }

    @Test
    void isOnlyAvailableWithATemplate() {
        assertThat(exporter.available()).isTrue();
        assertThat(new PdfExporter("").available()).isFalse();
        assertThat(new PdfExporter(folder.resolve("missing.pdf").toString()).available()).isFalse();
    }

    @Test
    void readsRowRangesAndHeadings() {
        assertThat(PdfTemplate.slots("1-38, 42-55")).hasSize(52).startsWith(1, 2).endsWith(54, 55)
                .contains(38, 42).doesNotContain(39, 41);
        assertThat(PdfTemplate.slots("")).isEmpty();
        assertThat(PdfExporter.heading("raceTraits")).isEqualTo("Race traits");
        assertThat(PdfExporter.helvetica("0 g /ScalaSans-Regular 7 Tf", false)).isEqualTo("0 g /Helv 7 Tf");
        assertThat(PdfExporter.helvetica("0 g /ScalaSans-Regular 0 Tf", true)).isEqualTo("0 g /Helv 8 Tf");
    }

    private PDDocument export(Map<String, String> values) throws IOException {
        return Loader.loadPDF(exporter.export(values));
    }
}
