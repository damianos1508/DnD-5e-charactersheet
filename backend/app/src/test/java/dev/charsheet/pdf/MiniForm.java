package dev.charsheet.pdf;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.PDJavascriptNameTreeNode;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionJavaScript;
import org.apache.pdfbox.pdmodel.interactive.action.PDFormFieldAdditionalActions;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceEntry;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDComboBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;

/**
 * A one-page form with a few field names of the real template, built in the test because the real one is
 * copyrighted. Like the real one it uses a font it does not embed and calculates a field with JavaScript.
 */
public final class MiniForm {

    private static final String UNEMBEDDED_FONT = "0 g /ScalaSans-Regular 0 Tf";

    private MiniForm() {
    }

    public static Path write(Path file) throws IOException {
        try (PDDocument pdf = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            pdf.addPage(page);
            PDAcroForm form = new PDAcroForm(pdf);
            pdf.getDocumentCatalog().setAcroForm(form);
            PDResources resources = new PDResources();
            resources.put(COSName.getPDFName("Helv"), new PDType1Font(Standard14Fonts.FontName.HELVETICA));
            form.setDefaultResources(resources);

            float y = 800;
            for (String name : List.of("Charaktername_page1", "Charaktername_page2", "Volk", "StrMod", "Bonus1",
                    "Schaden1", "Schadentyp1", "Angriff1", "Angriff2", "Angriff3", "Angriff4", "Angriff5",
                    "Sprache1", "Sprache2", "SonstigeWaffen")) {
                add(form, page, new PDTextField(form), name, new PDRectangle(50, y -= 20, 150, 14));
            }
            // A fixed size, as most lines of the real sheet have.
            form.getField("SonstigeWaffen").getCOSObject().setString(COSName.DA, "0 g /ScalaSans-Regular 7 Tf");
            for (String name : List.of("Klassenmerkmale1", "Klassenmerkmale2")) {
                PDTextField box = new PDTextField(form);
                box.setMultiline(true);
                add(form, page, box, name, new PDRectangle(300, y -= 50, 120, 40));
            }
            PDComboBox attribute = new PDComboBox(form);
            attribute.setOptions(List.of(" ", "Stä", "Ges"));
            add(form, page, attribute, "Attr1", new PDRectangle(50, y -= 20, 40, 14));
            for (String name : List.of("StrProf", "SchildeProf")) {
                PDCheckBox box = new PDCheckBox(form);
                add(form, page, box, name, new PDRectangle(50, y -= 20, 10, 10));
                onOff(pdf, box.getWidgets().getFirst());
            }

            PDFormFieldAdditionalActions calculation = new PDFormFieldAdditionalActions();
            calculation.setC(new PDActionJavaScript("ModifierBerechnung();"));
            form.getField("StrMod").getCOSObject().setItem(COSName.AA, calculation);
            PDJavascriptNameTreeNode scripts = new PDJavascriptNameTreeNode();
            scripts.setNames(Map.of("ModifierBerechnung", new PDActionJavaScript("function ModifierBerechnung() {}")));
            PDDocumentNameDictionary names = new PDDocumentNameDictionary(pdf.getDocumentCatalog());
            names.setJavascript(scripts);
            pdf.getDocumentCatalog().setNames(names);

            pdf.save(file.toFile());
        }
        return file;
    }

    private static void add(PDAcroForm form, PDPage page, PDField field, String name, PDRectangle position)
            throws IOException {
        field.setPartialName(name);
        if (field instanceof PDTextField || field instanceof PDComboBox) {
            field.getCOSObject().setString(COSName.DA, UNEMBEDDED_FONT);
        }
        PDAnnotationWidget widget = field.getWidgets().getFirst();
        widget.setRectangle(position);
        widget.setPage(page);
        page.getAnnotations().add(widget);
        form.getFields().add(field);
    }

    /** A check box needs an appearance for "on" and "off", or it has no value to be checked with. */
    private static void onOff(PDDocument pdf, PDAnnotationWidget widget) {
        COSDictionary states = new COSDictionary();
        states.setItem(COSName.getPDFName("Yes"), new PDAppearanceStream(pdf));
        states.setItem(COSName.Off, new PDAppearanceStream(pdf));
        PDAppearanceDictionary appearance = new PDAppearanceDictionary();
        appearance.setNormalAppearance(new PDAppearanceEntry(states));
        widget.setAppearance(appearance);
        widget.setAppearanceState("Off");
    }
}
