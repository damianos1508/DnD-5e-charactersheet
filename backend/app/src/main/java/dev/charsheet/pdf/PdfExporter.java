package dev.charsheet.pdf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.pdmodel.interactive.form.PDPushButton;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;
import org.apache.pdfbox.pdmodel.interactive.form.PDVariableText;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Fills the player's own copy of a PDF character sheet with the values of the app (ADR 14). The form stays
 * editable, but its own calculations are removed so they cannot overwrite ours, and every value is written in
 * Helvetica, which every PDF reader has.
 */
@Component
public class PdfExporter {

    private static final Logger LOG = LoggerFactory.getLogger(PdfExporter.class);
    private static final PdfTemplate TEMPLATE = PdfTemplate.load("/pdf/taendler-2.8.2.yml");
    private static final COSName HELVETICA = COSName.getPDFName("Helv");
    private static final Pattern FONT = Pattern.compile("/\\S+\\s+([\\d.]+)\\s+Tf");
    // Acrobat writes multiline text of automatic size at 12 points, too big for these boxes.
    private static final float MULTILINE_SIZE = 8;
    // Like the sheet's own automatic size, a long text gets smaller type before the extra page, but stays readable.
    private static final float SMALLEST_SIZE = 7;
    private static final float SIZE_STEP = 0.5f;
    // A line too long for its field gets type down to this size; smaller is unreadable, so its end is cut off instead.
    private static final float SMALLEST_LINE_SIZE = 5;
    // Space PDFBox keeps between a field's border and its text.
    private static final float PADDING = 2;
    private static final String CONTINUED = "(continued on the extra page)";

    private final String template;

    public PdfExporter(@Value("${charsheet.pdf.template:}") String template) {
        this.template = template;
    }

    /** False when no template is configured, so the frontend can leave out the export. */
    public boolean available() {
        return !template.isBlank() && Files.isReadable(Path.of(template));
    }

    public byte[] export(Map<String, String> values) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(Path.of(template).toFile())) {
            PDAcroForm form = pdf.getDocumentCatalog().getAcroForm();
            removeScripts(pdf.getDocumentCatalog(), form);
            PDFont font = useHelvetica(form);
            Filler filler = new Filler(form, font);
            filler.fields(values);
            filler.lists(values);
            if (!filler.missing.isEmpty()) {
                LOG.warn("The PDF template has no fields {}", filler.missing);
            }
            if (!filler.overflow.isEmpty()) {
                addExtraPages(pdf, values.getOrDefault("name", "Character"), filler.overflow);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            pdf.save(out);
            return out.toByteArray();
        }
    }

    private static void removeScripts(PDDocumentCatalog catalog, PDAcroForm form) {
        PDDocumentNameDictionary names = catalog.getNames();
        if (names != null) {
            names.setJavascript(null);
        }
        catalog.getCOSObject().removeItem(COSName.AA);
        form.getCOSObject().removeItem(COSName.CO);
        for (PDField field : form.getFieldTree()) {
            if (field instanceof PDPushButton) {
                continue; // picture buttons keep their script that asks for an image
            }
            field.getCOSObject().removeItem(COSName.AA);
            field.getWidgets().forEach(widget -> widget.getCOSObject().removeItem(COSName.AA));
        }
    }

    private static PDFont useHelvetica(PDAcroForm form) throws IOException {
        PDResources resources = form.getDefaultResources();
        if (resources == null) {
            resources = new PDResources();
            form.setDefaultResources(resources);
        }
        if (resources.getFont(HELVETICA) == null) {
            resources.put(HELVETICA, new PDType1Font(Standard14Fonts.FontName.HELVETICA));
        }
        for (PDField field : form.getFieldTree()) {
            if (field instanceof PDVariableText text) {
                boolean multiline = text instanceof PDTextField textField && textField.isMultiline();
                text.setDefaultAppearance(helvetica(text.getDefaultAppearance(), multiline));
                for (PDAnnotationWidget widget : text.getWidgets()) {
                    String own = widget.getCOSObject().getString(COSName.DA);
                    if (own != null) {
                        widget.getCOSObject().setString(COSName.DA, helvetica(own, multiline));
                    }
                }
            }
        }
        return resources.getFont(HELVETICA);
    }

    /** The same appearance in another size: "/Helv 10 Tf 0 g" becomes "/Helv 8.5 Tf 0 g". */
    static String sized(String appearance, float size) {
        Matcher font = FONT.matcher(appearance);
        return font.find()
                ? new StringBuilder(appearance).replace(font.start(1), font.end(1), points(size)).toString()
                : appearance;
    }

    private static String points(float size) {
        return size == (int) size ? String.valueOf((int) size) : String.valueOf(size);
    }

    /** The same appearance in Helvetica: "0 g /ScalaSans-Regular 7 Tf" becomes "0 g /Helv 7 Tf". */
    static String helvetica(String appearance, boolean multiline) {
        Matcher font = FONT.matcher(appearance == null ? "" : appearance);
        float size = font.find() ? Float.parseFloat(font.group(1)) : 0;
        if (size == 0 && multiline) {
            size = MULTILINE_SIZE;
        }
        String helvetica = "/Helv " + points(size) + " Tf";
        return font.reset().find() ? font.replaceFirst(Matcher.quoteReplacement(helvetica)) : helvetica + " 0 g";
    }

    /** A heading and its text on the extra page. */
    record Section(String heading, String text) {
    }

    /** Puts the values into the form and collects what does not fit. */
    private static final class Filler {

        private final PDAcroForm form;
        private final PDFont font;
        private final List<String> missing = new ArrayList<>();
        private final List<Section> overflow = new ArrayList<>();

        Filler(PDAcroForm form, PDFont font) {
            this.form = form;
            this.font = font;
        }

        /**
         * Single-line fields that share a value each show it, such as the name on two pages. Multiline fields that
         * share a value show it as one text, which flows from each field into the next.
         */
        void fields(Map<String, String> values) throws IOException {
            Map<String, List<String>> fieldsByValue = new LinkedHashMap<>();
            TEMPLATE.fields().forEach((field, value) ->
                    fieldsByValue.computeIfAbsent(value, key -> new ArrayList<>()).add(field));
            for (Map.Entry<String, List<String>> entry : fieldsByValue.entrySet()) {
                String text = values.get(entry.getKey());
                if (text == null) {
                    continue;
                }
                List<PDTextField> flowing = new ArrayList<>();
                for (String name : entry.getValue()) {
                    PDField field = field(name);
                    if (field instanceof PDTextField textField && textField.isMultiline()) {
                        flowing.add(textField);
                    } else if (field != null) {
                        set(field, text, TEMPLATE.options().get(name));
                    }
                }
                String rest = flowing.isEmpty() ? "" : text;
                for (int i = 0; i < flowing.size() && !rest.isEmpty(); i++) {
                    rest = flow(flowing.get(i), rest, i == flowing.size() - 1);
                }
                if (!rest.isEmpty()) {
                    overflow.add(new Section(heading(entry.getKey()), rest));
                }
            }
        }

        /** Item n of a list goes into the n-th row of the form, the items after the last row onto the extra page. */
        void lists(Map<String, String> values) throws IOException {
            for (Map.Entry<String, PdfTemplate.NumberedList> entry : TEMPLATE.lists().entrySet()) {
                PdfTemplate.NumberedList list = entry.getValue();
                List<String> extra = new ArrayList<>();
                for (int item = 1; values.containsKey(entry.getKey() + "." + item + ".name"); item++) {
                    String prefix = entry.getKey() + "." + item + ".";
                    if (item > list.slots().size()) {
                        extra.add(values.getOrDefault(prefix + "summary", values.get(prefix + "name")));
                        continue;
                    }
                    String row = String.valueOf(list.slots().get(item - 1));
                    for (Map.Entry<String, String> field : list.fields().entrySet()) {
                        String value = values.get(prefix + field.getValue());
                        PDField pdfField = field(field.getKey().replace("{n}", row));
                        if (value != null && pdfField != null) {
                            set(pdfField, value, TEMPLATE.options().get(field.getKey()));
                        }
                    }
                }
                if (!extra.isEmpty()) {
                    overflow.add(new Section(list.heading(), String.join("\n", extra)));
                }
            }
        }

        private PDField field(String name) {
            PDField field = form.getField(name);
            if (field == null) {
                missing.add(name);
            }
            return field;
        }

        private void set(PDField field, String value, Map<String, String> options) throws IOException {
            if (field instanceof PDCheckBox box) {
                if (PdfValues.CHECKED.equals(value)) {
                    box.check();
                }
            } else if (options != null) {
                if (options.containsKey(value)) {
                    field.setValue(options.get(value));
                }
            } else {
                String text = encodable(value.replace('\n', ' '));
                if (field instanceof PDTextField line && !line.isMultiline()) {
                    shrink(line, text);
                }
                field.setValue(text);
            }
        }

        private void shrink(PDTextField field, String text) throws IOException {
            Matcher appearance = FONT.matcher(field.getDefaultAppearance());
            float size = appearance.find() ? Float.parseFloat(appearance.group(1)) : 0;
            float width = field.getWidgets().getFirst().getRectangle().getWidth() - 2 * PADDING;
            float fitting = width * 1000 / Math.max(font.getStringWidth(text), 1);
            if (size > 0 && fitting < size) {
                resize(field, Math.max(SMALLEST_LINE_SIZE, (float) Math.floor(fitting / SIZE_STEP) * SIZE_STEP));
            }
        }

        /**
         * Shows as many lines as fit and returns the rest; the last field says where the rest went. The last field
         * first tries smaller type, so a text that only just misses still fits.
         */
        private String flow(PDTextField field, String text, boolean last) throws IOException {
            Matcher appearance = FONT.matcher(field.getDefaultAppearance());
            float size = appearance.find() ? Float.parseFloat(appearance.group(1)) : MULTILINE_SIZE;
            PDRectangle box = field.getWidgets().getFirst().getRectangle();
            float smallest = last ? Math.min(size, SMALLEST_SIZE) : size;
            for (float smaller = size; smaller >= smallest; smaller -= SIZE_STEP) {
                if (wrap(encodable(text), font, smaller, box.getWidth() - 2 * PADDING).size()
                        <= fitting(box, smaller)) {
                    resize(field, smaller);
                    field.setValue(encodable(text));
                    return "";
                }
            }
            int fitting = fitting(box, size);
            List<Line> lines = wrap(encodable(text), font, size, box.getWidth() - 2 * PADDING);
            int shown = last ? Math.max(fitting - 1, 0) : fitting;
            StringBuilder visible = new StringBuilder();
            for (Line line : lines.subList(0, shown)) {
                visible.append(line.text()).append(line.endsParagraph() ? "\n" : " ");
            }
            if (last) {
                visible.append(CONTINUED);
            }
            field.setValue(visible.toString().strip());
            StringBuilder rest = new StringBuilder();
            for (Line line : lines.subList(shown, lines.size())) {
                rest.append(line.text()).append(line.endsParagraph() ? "\n" : " ");
            }
            return rest.toString().strip();
        }

        private int fitting(PDRectangle box, float size) throws IOException {
            float leading = font.getBoundingBox().getHeight() / 1000 * size;
            return (int) ((box.getHeight() - 2 * PADDING) / leading);
        }

        private static void resize(PDTextField field, float size) {
            field.setDefaultAppearance(sized(field.getDefaultAppearance(), size));
            for (PDAnnotationWidget widget : field.getWidgets()) {
                String own = widget.getCOSObject().getString(COSName.DA);
                if (own != null) {
                    widget.getCOSObject().setString(COSName.DA, sized(own, size));
                }
            }
        }

        /** Characters Helvetica cannot show become a question mark instead of failing the whole export. */
        private String encodable(String text) {
            return PdfExporter.encodable(text, font);
        }
    }

    /** A wrapped line, and whether the text had a line break after it. */
    record Line(String text, boolean endsParagraph) {
    }

    static List<Line> wrap(String text, PDFont font, float size, float width) throws IOException {
        List<Line> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.strip().split("\\s+")) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && font.getStringWidth(longer) / 1000 * size > width) {
                    lines.add(new Line(line.toString(), false));
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(longer);
                }
            }
            lines.add(new Line(line.toString(), true));
        }
        return lines;
    }

    static String encodable(String text, PDFont font) {
        StringBuilder result = new StringBuilder();
        text.codePoints().forEach(codePoint -> {
            String character = Character.toString(codePoint);
            try {
                font.encode(character);
                result.append(character);
            } catch (IOException | IllegalArgumentException e) {
                result.append(codePoint == '\n' ? "\n" : "?");
            }
        });
        return result.toString();
    }

    /** "raceTraits" to "Race traits". */
    static String heading(String value) {
        String words = value.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase();
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    /** Appends pages with what did not fit into the form, as plain text in its order. */
    private static void addExtraPages(PDDocument pdf, String name, List<Section> sections) throws IOException {
        PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        try (ExtraPages pages = new ExtraPages(pdf)) {
            // One line: encodable keeps line breaks for the text that wraps, but a single line cannot show them.
            pages.write(bold, 14, encodable(name.replace('\n', ' ') + ", continued", bold));
            for (Section section : sections) {
                pages.gap();
                pages.write(bold, 11, encodable(section.heading(), bold));
                for (Line line : wrap(encodable(section.text(), regular), regular, 10, ExtraPages.WIDTH)) {
                    pages.write(regular, 10, line.text());
                }
            }
        }
    }

    /** Writes lines of text from the top of an A4 page down, starting a new page when one is full. */
    private static final class ExtraPages implements AutoCloseable {

        private static final float MARGIN = 50;
        static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;

        private final PDDocument pdf;
        private PDPageContentStream stream;
        private float y;

        ExtraPages(PDDocument pdf) {
            this.pdf = pdf;
        }

        void write(PDFont font, float size, String text) throws IOException {
            float leading = size * 1.3f;
            if (stream == null || y - leading < MARGIN) {
                close();
                PDPage page = new PDPage(PDRectangle.A4);
                pdf.addPage(page);
                stream = new PDPageContentStream(pdf, page);
                y = PDRectangle.A4.getHeight() - MARGIN;
            }
            y -= leading;
            stream.beginText();
            stream.setFont(font, size);
            stream.newLineAtOffset(MARGIN, y);
            stream.showText(text);
            stream.endText();
        }

        void gap() {
            y -= 8;
        }

        @Override
        public void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }
    }
}
