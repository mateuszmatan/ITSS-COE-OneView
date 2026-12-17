package com.bbh.itss.coe.oneview.adapter.out.document;

import com.bbh.itss.coe.oneview.domain.agile.AssessmentReport;
import com.bbh.itss.coe.oneview.domain.agile.CategoryScore;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAnalysis;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.QuestionScore;
import com.bbh.itss.coe.oneview.domain.agile.SupportNeeds;
import org.apache.poi.sl.usermodel.ShapeType;
import org.apache.poi.sl.usermodel.StrokeStyle.LineDash;
import org.apache.poi.sl.usermodel.TableCell.BorderEdge;
import org.apache.poi.sl.usermodel.TextParagraph.TextAlign;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFLineProperties;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.poi.xddf.usermodel.chart.AxisPosition;
import org.apache.poi.xddf.usermodel.chart.ChartTypes;
import org.apache.poi.xddf.usermodel.chart.RadarStyle;
import org.apache.poi.xddf.usermodel.chart.XDDFCategoryAxis;
import org.apache.poi.xddf.usermodel.chart.XDDFChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSourcesFactory;
import org.apache.poi.xddf.usermodel.chart.XDDFNumericalDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFRadarChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFValueAxis;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFAutoShape;
import org.apache.poi.xslf.usermodel.XSLFChart;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTable;
import org.apache.poi.xslf.usermodel.XSLFTableCell;
import org.apache.poi.xslf.usermodel.XSLFTableRow;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextRun;
import org.apache.poi.xslf.usermodel.XSLFTextShape;

import java.awt.Dimension;
import java.awt.geom.Rectangle2D;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.COACH_TO_COMPLETE;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.CREATOR;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.DARK;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.DRAFT;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.FONT;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.GREY;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.HEADER;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.LIGHT;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.MUTED;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.RULE;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.WHITE;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.bytes;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.color;

final class DraftReportDeck {

    static final String RESEARCH = "Research method";
    static final String CHALLENGES = "Key Challenges & Needs";
    static final String RECOMMENDATIONS = "Recommendations for Improvement";
    static final String LEADERSHIP = "Leadership Requests & Next Steps";
    static final String METRICS = "Metrics implementation";
    static final String APPENDIX = "Appendix - results per area (";
    static final String SERIES = "Category average (0-4)";
    static final List<String> METRICS_HEADER = List.of("Group", "Implemented", "In progress",
            "Metrics with evidence");
    static final List<String> APPENDIX_HEADER = List.of("Category", "Area", "Level (0-4)", "Label",
            "I don't know");
    private static final double INCH = 72;
    private static final Dimension WIDESCREEN = new Dimension(960, 540);
    private static final double[] METRICS_WIDTHS = {3.2, 1.6, 1.6, 5.9};
    private static final double[] APPENDIX_WIDTHS = {3.4, 4.9, 1.3, 1.5, 1.2};
    private static final int ASKS = 6;
    private static final double TITLE = 26;
    private static final double HEADING = 16;
    private static final double TEXT = 13;
    private static final double NOTE = 11;
    private static final double FOOTER = 9;
    private static final double METRICS_TEXT = 11;
    private static final double APPENDIX_TEXT = 9.5;
    private static final double APPENDIX_ROW = 0.27;
    private static final double METRICS_ROW = 0.4;
    private static final double CHALLENGE_STEP = 1.8;
    private static final double BULLET_INDENT = 18;
    private static final double MAXIMUM_LEVEL = 4;
    private static final double BORDER = 0.5;

    private final AssessmentReport report;
    private XMLSlideShow show;

    DraftReportDeck(AssessmentReport report) {
        this.report = report;
    }

    byte[] write() throws IOException {
        try (XMLSlideShow created = new XMLSlideShow(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            show = created;
            created.setPageSize(WIDESCREEN);
            cover();
            research();
            summary();
            challenges();
            recommendations();
            leadership();
            if (!report.metrics().empty()) {
                metrics();
            }
            appendix();
            created.getProperties().getCoreProperties().setCreator(CREATOR);
            created.getProperties().getCoreProperties().setTitle(coverTitle() + " - DRAFT");
            created.write(out);
            return out.toByteArray();
        }
    }

    String coverTitle() {
        return "[" + report.team() + "] Agile maturity report";
    }

    private void cover() {
        XSLFSlide slide = show.createSlide();
        slide.getBackground().setFillColor(color(DARK));
        shape(slide, ShapeType.RECT, box(0, 4.2, 7.2, 2.2), HEADER, HEADER);
        line(text(slide, box(0.4, 4.35, 6.8, 0.8)), coverTitle(), 30, WHITE, false);
        line(text(slide, box(0.4, 5.1, 6.8, 0.5)), "Key findings", 18, WHITE, false);
        line(text(slide, box(0.4, 5.55, 6.8, 0.35)), AssessmentReport.DRAFT, NOTE, WHITE, false).setItalic(true);
        line(text(slide, box(0.4, 5.9, 6.8, 0.4)), "Prepared for: Agile Core Team  |  " + report.generatedOn(), NOTE,
                WHITE, false);
    }

    private void research() {
        XSLFSlide slide = frame(RESEARCH);
        Participation participation = report.participation();
        int responses = report.score().responses();
        line(text(slide, box(0.5, 1.1, 12.3, 0.7)), "The research comprised of two complementary actions - "
                + "filling in an agile assessment and interviews/observations with selected representatives of all "
                + "lines engaged in " + report.team() + " delivery.", 14, GREY, false);
        XSLFAutoShape ratio = shape(slide, ShapeType.ELLIPSE, box(5.4, 2.1, 2.5, 2.5), WHITE, DARK);
        ratio.setLineWidth(2);
        ratio.setLineDash(LineDash.DASH);
        ratio.setVerticalAlignment(VerticalAlignment.MIDDLE);
        centred(line(ratio, participation.invited() == 0 ? String.valueOf(responses) : report.responseRate(), 40,
                DARK, true));
        centred(line(ratio, "survey response ratio", 12, GREY, false));
        centred(line(ratio, "(" + responses + " responses" + (participation.invited() == 0 ? ""
                : " / " + participation.invited() + " invited") + ")", NOTE, GREY, false));
        XSLFAutoShape surveys = shape(slide, ShapeType.RECT, box(0.8, 2.9, 3.0, 0.9), LIGHT, RULE);
        centred(line(surveys, "Surveys", HEADING, DARK, true));
        centred(line(surveys, (report.startedOn() == null ? MaturityScale.NOT_AVAILABLE : report.startedOn())
                + " - " + report.generatedOn(), NOTE, GREY, false));
        XSLFTextBox note = text(slide, box(2.5, 5.2, 8.3, 1.1));
        note.setLineColor(color(RULE));
        note.setLineDash(LineDash.DASH);
        centred(line(note, "Responses were collected individually and anonymously in ITSS COE OneView; everyone "
                + "could fill in the survey at their own pace. [Coach: add information about interviews / meetings "
                + "held]", 12, GREY, false));
    }

    private void summary() {
        XSLFSlide slide = frame(report.team() + " Agile Maturity - Executive Summary");
        MaturityScore score = report.score();
        MaturityAnalysis analysis = report.analysis();
        XSLFTextParagraph overall = text(slide, box(0.5, 1.05, 6, 0.5)).addNewTextParagraph();
        run(overall, "Overall Maturity: ", 18, DARK, false);
        run(overall, report.overallLabel() + " (" + MaturityScale.score(score.overall()) + ")", 18, DARK, true);
        XSLFTextParagraph satisfaction = text(slide, box(0.5, 1.5, 7, 0.5)).addNewTextParagraph();
        run(satisfaction, "Work Satisfaction: ", 18, DARK, false);
        run(satisfaction, MaturityScale.score(score.satisfaction()) + "/5", 18, DARK, true);
        run(satisfaction, "   category averages " + MaturityScale.score(score.lowestCategory()) + "-"
                + MaturityScale.score(score.highestCategory()), 12, GREY, false);
        radar(slide, score.categories());
        shape(slide, ShapeType.RECT, box(7.9, 1.0, 5.0, 5.9), LIGHT, LIGHT);
        line(text(slide, box(8.1, 1.1, 4.6, 0.4)), "Strengths", HEADING, DARK, true);
        bullets(text(slide, box(8.1, 1.5, 4.6, 2.1)), orCoach(analysis.strengthList()), TEXT);
        line(text(slide, box(8.1, 3.8, 4.6, 0.4)), "Key Gaps", HEADING, DARK, true);
        bullets(text(slide, box(8.1, 4.2, 4.6, 2.4)), orCoach(analysis.gapList()), TEXT);
    }

    private void radar(XSLFSlide slide, List<CategoryScore> categories) {
        XSLFChart chart = show.createChart();
        slide.addChart(chart, emu(box(0.4, 2.0, 7.2, 4.9)));
        chart.setAutoTitleDeleted(true);
        String[] names = categories.stream().map(category -> category.category().name()).toArray(String[]::new);
        Double[] averages = categories.stream()
                .map(category -> category.average() == null ? 0.0 : MaturityScale.rounded(category.average()))
                .toArray(Double[]::new);
        int last = Math.max(1, names.length);
        XDDFDataSource<String> labels = XDDFDataSourcesFactory.fromArray(names,
                chart.formatRange(new CellRangeAddress(1, last, 0, 0)), 0);
        XDDFNumericalDataSource<Double> values = XDDFDataSourcesFactory.fromArray(averages,
                chart.formatRange(new CellRangeAddress(1, last, 1, 1)), 1);
        XDDFCategoryAxis axis = chart.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis scale = chart.createValueAxis(AxisPosition.LEFT);
        scale.setMinimum(0);
        scale.setMaximum(MAXIMUM_LEVEL);
        scale.setMajorUnit(1);
        XDDFRadarChartData data = (XDDFRadarChartData) chart.createData(ChartTypes.RADAR, axis, scale);
        data.setStyle(RadarStyle.MARKER);
        XDDFChartData.Series series = data.addSeries(labels, values);
        series.setTitle(SERIES, chart.setSheetTitle(SERIES, 1));
        series.setLineProperties(new XDDFLineProperties(new XDDFSolidFillProperties(XDDFColor.from(bytes(DARK)))));
        chart.plot(data);
    }

    private void challenges() {
        XSLFSlide slide = frame(CHALLENGES);
        List<MaturityAnalysis.Challenge> challenges = report.analysis().challenges();
        for (int index = 0; index < challenges.size(); index++) {
            MaturityAnalysis.Challenge challenge = challenges.get(index);
            line(text(slide, box(0.5, 1.2 + index * CHALLENGE_STEP, 7.5, 0.4)), challenge.title(), HEADING, DARK,
                    true);
            line(text(slide, box(0.5, 1.6 + index * CHALLENGE_STEP, 7.5, 1.2)), challenge.text(), TEXT, GREY, false);
        }
        shape(slide, ShapeType.RECT, box(8.4, 1.0, 4.5, 5.9), LIGHT, LIGHT);
        line(text(slide, box(8.6, 1.1, 4.1, 0.4)), "What the team asks for", HEADING, DARK, true);
        List<String> asks = report.score().supportTopics().stream()
                .filter(topic -> !SupportNeeds.NONE.equals(topic.name()))
                .limit(ASKS)
                .map(topic -> topic.name() + " - " + MaturityScale.share(topic.share()))
                .toList();
        bullets(text(slide, box(8.6, 1.6, 4.1, 2.6)), asks.isEmpty() ? List.of("No specific requests") : asks, TEXT);
        if (!report.analysis().uncertainty().isEmpty()) {
            line(text(slide, box(8.6, 4.3, 4.1, 2.4)), report.analysis().uncertainty(), NOTE, GREY, false);
        }
    }

    private void recommendations() {
        XSLFSlide slide = frame(RECOMMENDATIONS);
        line(text(slide, box(5.6, 1.1, 7.2, 0.4)), "Action Suggestions", HEADING, DARK, true);
        bullets(text(slide, box(5.6, 1.6, 7.2, 5.0)), orCoach(report.analysis().recommendations()), TEXT);
        circle(slide, "Low hanging fruits", HEADER, 0.6, 1.4);
        circle(slide, "Highest needs", GREY, 2.2, 3.0);
        circle(slide, "Coach focus areas [to complete]", MUTED, 0.9, 4.4);
    }

    private void circle(XSLFSlide slide, String label, String fill, double x, double y) {
        XSLFAutoShape circle = shape(slide, ShapeType.ELLIPSE, box(x, y, 2.6, 2.6), fill, WHITE);
        circle.setVerticalAlignment(VerticalAlignment.MIDDLE);
        centred(line(circle, label, TEXT, WHITE, true));
    }

    private void leadership() {
        XSLFSlide slide = frame(LEADERSHIP);
        shape(slide, ShapeType.RECT, box(0.5, 1.1, 12.3, 3.2), LIGHT, LIGHT);
        centred(line(text(slide, box(0.7, 1.2, 11.9, 0.4)), "Leadership Asks (draft - validate with the team)",
                HEADING, DARK, true));
        bullets(text(slide, box(1.0, 1.7, 11.3, 2.5)), orCoach(report.analysis().leadershipAsks()), TEXT);
        line(text(slide, box(0.5, 4.7, 12.3, 0.5)), "Expected outcomes: " + COACH_TO_COMPLETE, 14, DARK, true);
    }

    private void metrics() {
        XSLFSlide slide = frame(METRICS);
        table(slide, METRICS_HEADER, report.metrics().groups(), METRICS_WIDTHS, METRICS_TEXT, METRICS_ROW);
    }

    private void appendix() {
        List<List<String>> rows = new ArrayList<>();
        for (CategoryScore category : report.score().categories()) {
            for (QuestionScore question : category.questions()) {
                rows.add(List.of(category.category().name(), question.question().shortName(),
                        MaturityScale.score(question.average()), AssessmentReport.label(question.label()),
                        MaturityScale.share(question.unknownShare())));
            }
        }
        int half = (rows.size() + 1) / 2;
        table(frame(APPENDIX + "1/2)"), APPENDIX_HEADER, rows.subList(0, half), APPENDIX_WIDTHS, APPENDIX_TEXT,
                APPENDIX_ROW);
        table(frame(APPENDIX + "2/2)"), APPENDIX_HEADER, rows.subList(half, rows.size()), APPENDIX_WIDTHS,
                APPENDIX_TEXT, APPENDIX_ROW);
    }

    private XSLFSlide frame(String title) {
        XSLFSlide slide = show.createSlide();
        slide.getBackground().setFillColor(color(WHITE));
        shape(slide, ShapeType.RECT, box(0, 0, 13.33, 0.12), DARK, DARK);
        line(text(slide, box(0.5, 0.3, 12.3, 0.7)), title, TITLE, DARK, false);
        line(text(slide, box(0.5, 7.0, 8, 0.3)), AssessmentReport.DRAFT, FOOTER, DRAFT, false).setItalic(true);
        return slide;
    }

    private static void table(XSLFSlide slide, List<String> header, List<List<String>> rows, double[] widths,
                              double size, double height) {
        XSLFTable table = slide.createTable();
        table.setAnchor(box(0.5, 1.1, 12.3, height * (rows.size() + 1)));
        row(table, header, size, height, true);
        rows.forEach(values -> row(table, values, size, height, false));
        for (int column = 0; column < widths.length; column++) {
            table.setColumnWidth(column, widths[column] * INCH);
        }
    }

    private static void row(XSLFTable table, List<String> values, double size, double height, boolean header) {
        XSLFTableRow row = table.addRow();
        row.setHeight(height * INCH);
        for (String value : values) {
            XSLFTableCell cell = row.addCell();
            cell.clearText();
            cell.setFillColor(color(header ? HEADER : WHITE));
            for (BorderEdge edge : BorderEdge.values()) {
                cell.setBorderColor(edge, color(RULE));
                cell.setBorderWidth(edge, BORDER);
            }
            for (String text : value.split("\n", -1)) {
                run(cell.addNewTextParagraph(), text, size, header ? WHITE : DARK, header);
            }
        }
    }

    private static XSLFAutoShape shape(XSLFSlide slide, ShapeType type, Rectangle2D anchor, String fill,
                                       String line) {
        XSLFAutoShape shape = slide.createAutoShape();
        shape.setShapeType(type);
        shape.setAnchor(anchor);
        shape.setFillColor(color(fill));
        shape.setLineColor(color(line));
        shape.clearText();
        return shape;
    }

    private static XSLFTextBox text(XSLFSlide slide, Rectangle2D anchor) {
        XSLFTextBox box = slide.createTextBox();
        box.setAnchor(anchor);
        box.setWordWrap(true);
        box.setVerticalAlignment(VerticalAlignment.TOP);
        box.clearText();
        return box;
    }

    private static XSLFTextRun line(XSLFTextShape shape, String text, double size, String color, boolean bold) {
        return run(shape.addNewTextParagraph(), text, size, color, bold);
    }

    private static void bullets(XSLFTextShape shape, List<String> items, double size) {
        for (String item : items) {
            XSLFTextParagraph paragraph = shape.addNewTextParagraph();
            paragraph.setBullet(true);
            paragraph.setLeftMargin(BULLET_INDENT);
            paragraph.setIndent(-BULLET_INDENT);
            run(paragraph, item, size, DARK, false);
        }
    }

    private static XSLFTextRun run(XSLFTextParagraph paragraph, String text, double size, String color,
                                   boolean bold) {
        XSLFTextRun run = paragraph.addNewTextRun();
        run.setText(text);
        run.setFontFamily(FONT);
        run.setFontSize(size);
        run.setFontColor(color(color));
        run.setBold(bold);
        return run;
    }

    private static void centred(XSLFTextRun run) {
        run.getParagraph().setTextAlign(TextAlign.CENTER);
    }

    private static List<String> orCoach(List<String> items) {
        return items.isEmpty() ? List.of(COACH_TO_COMPLETE) : items;
    }

    private static Rectangle2D box(double x, double y, double width, double height) {
        return new Rectangle2D.Double(x * INCH, y * INCH, width * INCH, height * INCH);
    }

    private static Rectangle2D emu(Rectangle2D points) {
        return new Rectangle2D.Double(Units.toEMU(points.getX()), Units.toEMU(points.getY()),
                Units.toEMU(points.getWidth()), Units.toEMU(points.getHeight()));
    }
}
