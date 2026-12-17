package com.bbh.itss.coe.oneview.adapter.out.document;

import com.bbh.itss.coe.oneview.domain.agile.AssessmentReport;
import com.bbh.itss.coe.oneview.domain.agile.CategoryScore;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAnalysis;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTable.XWPFBorderType;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.List;

import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.COACH_TO_COMPLETE;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.CREATOR;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.DARK;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.DRAFT;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.FONT;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.GREY;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.HEADER;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.MUTED;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.RULE;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.WHITE;

final class SummaryBrief {

    static final String OBSERVATIONS_PLACEHOLDER =
            "[Add observations from team ceremonies, interviews and context that the survey does not capture]";
    static final List<String> TABLE_HEADER = List.of("Category", "Average (0-4)", "Level", "I don't know");
    private static final String BULLET = "•  ";
    private static final int[] COLUMN_WIDTHS = {4600, 1400, 1600, 1400};
    private static final String TABLE_WIDTH = "9000";
    private static final long A4_WIDTH = 11906;
    private static final long A4_HEIGHT = 16838;
    private static final long MARGIN = 1134;
    private static final long HEADER_DISTANCE = 708;
    private static final int TITLE_POINTS = 18;
    private static final int SECTION_POINTS = 14;
    private static final int SUBSECTION_POINTS = 12;
    private static final int BODY_POINTS = 11;
    private static final int SMALL_POINTS = 10;
    private static final int AFTER = 120;
    private static final int AFTER_TITLE = 200;
    private static final int AFTER_BULLET = 60;
    private static final int BEFORE_SECTION = 240;
    private static final int BEFORE_SUBSECTION = 160;
    private static final int INDENT = 360;
    private static final int HANGING = 240;
    private static final int RULE_SIZE = 4;

    private final AssessmentReport report;
    private XWPFDocument document;

    SummaryBrief(AssessmentReport report) {
        this.report = report;
    }

    byte[] write() throws IOException {
        try (XWPFDocument created = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document = created;
            content();
            page();
            created.getProperties().getCoreProperties().setCreator(CREATOR);
            created.getProperties().getCoreProperties().setTitle(report.team() + " summary brief - DRAFT");
            created.write(out);
            return out.toByteArray();
        }
    }

    private void content() {
        MaturityAnalysis analysis = report.analysis();
        Participation participation = report.participation();
        paragraph(report.team() + " summary brief", new Format(true, false, DARK, TITLE_POINTS, 0, AFTER_TITLE));
        paragraph(AssessmentReport.DRAFT, new Format(false, true, DRAFT, SMALL_POINTS, 0, AFTER));
        paragraph("Generated from the survey results on " + report.generatedOn() + ".",
                new Format(false, false, GREY, SMALL_POINTS, 0, AFTER));
        paragraph("Responses: " + participation.responded() + (participation.invited() == 0 ? ""
                        : " of " + participation.invited() + " invited (" + report.responseRate() + ")"),
                new Format(false, false, GREY, SMALL_POINTS, 0, AFTER));
        section("Overview");
        body(analysis.overview());
        subsection("General satisfaction:");
        body(analysis.satisfaction());
        body(analysis.support());
        section("Strengths");
        body(analysis.strengths());
        if (!analysis.uncertainty().isEmpty()) {
            body(analysis.uncertainty());
        }
        subsection("Low hanging fruits:");
        if (analysis.lowHanging().isEmpty()) {
            body(COACH_TO_COMPLETE);
        } else {
            analysis.lowHanging().forEach(this::bullet);
        }
        section("The highest needs:");
        analysis.highestNeeds().forEach(this::bullet);
        if (!report.metrics().empty()) {
            section("Metrics implementation");
            report.metrics().lines().forEach(this::bullet);
        }
        section("Category results");
        table();
        section("Coach observations");
        paragraph(OBSERVATIONS_PLACEHOLDER, new Format(false, true, MUTED, BODY_POINTS, 0, AFTER));
    }

    private void table() {
        List<CategoryScore> categories = report.score().categories();
        XWPFTable table = document.createTable(categories.size() + 1, TABLE_HEADER.size());
        table.setWidth(TABLE_WIDTH);
        table.removeLeftBorder();
        table.removeRightBorder();
        table.removeInsideVBorder();
        table.setTopBorder(XWPFBorderType.SINGLE, RULE_SIZE, 0, RULE);
        table.setBottomBorder(XWPFBorderType.SINGLE, RULE_SIZE, 0, RULE);
        table.setInsideHBorder(XWPFBorderType.SINGLE, RULE_SIZE, 0, RULE);
        XWPFTableRow head = table.getRow(0);
        for (int column = 0; column < TABLE_HEADER.size(); column++) {
            XWPFTableCell cell = head.getCell(column);
            cell.setColor(HEADER);
            cell(cell, column, TABLE_HEADER.get(column), true, WHITE);
        }
        for (int index = 0; index < categories.size(); index++) {
            CategoryScore category = categories.get(index);
            XWPFTableRow row = table.getRow(index + 1);
            List<String> values = List.of(category.category().name(), MaturityScale.score(category.average()),
                    AssessmentReport.label(category.label()), MaturityScale.share(category.unknownShare()));
            for (int column = 0; column < values.size(); column++) {
                cell(row.getCell(column), column, values.get(column), false, DARK);
            }
        }
    }

    private static void cell(XWPFTableCell cell, int column, String text, boolean bold, String color) {
        cell.setWidth(String.valueOf(COLUMN_WIDTHS[column]));
        XWPFParagraph paragraph = cell.getParagraphs().get(0);
        paragraph.setSpacingAfter(0);
        run(paragraph, text, new Format(bold, false, color, SMALL_POINTS, 0, 0));
    }

    private void page() {
        CTSectPr section = document.getDocument().getBody().addNewSectPr();
        CTPageSz size = section.addNewPgSz();
        size.setW(BigInteger.valueOf(A4_WIDTH));
        size.setH(BigInteger.valueOf(A4_HEIGHT));
        CTPageMar margin = section.addNewPgMar();
        margin.setTop(BigInteger.valueOf(MARGIN));
        margin.setRight(BigInteger.valueOf(MARGIN));
        margin.setBottom(BigInteger.valueOf(MARGIN));
        margin.setLeft(BigInteger.valueOf(MARGIN));
        margin.setHeader(BigInteger.valueOf(HEADER_DISTANCE));
        margin.setFooter(BigInteger.valueOf(HEADER_DISTANCE));
        margin.setGutter(BigInteger.ZERO);
    }

    private void section(String text) {
        paragraph(text, new Format(true, false, DARK, SECTION_POINTS, BEFORE_SECTION, AFTER));
    }

    private void subsection(String text) {
        paragraph(text, new Format(true, false, GREY, SUBSECTION_POINTS, BEFORE_SUBSECTION, AFTER));
    }

    private void body(String text) {
        paragraph(text, new Format(false, false, DARK, BODY_POINTS, 0, AFTER));
    }

    private void bullet(String text) {
        XWPFParagraph paragraph = paragraph(BULLET + text, new Format(false, false, DARK, BODY_POINTS, 0,
                AFTER_BULLET));
        paragraph.setIndentationLeft(INDENT);
        paragraph.setIndentationHanging(HANGING);
    }

    private XWPFParagraph paragraph(String text, Format format) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBefore(format.before());
        paragraph.setSpacingAfter(format.after());
        run(paragraph, text, format);
        return paragraph;
    }

    private static void run(XWPFParagraph paragraph, String text, Format format) {
        XWPFRun run = paragraph.createRun();
        run.setText(text);
        run.setFontFamily(FONT);
        run.setFontSize(format.points());
        run.setBold(format.bold());
        run.setItalic(format.italic());
        run.setColor(format.color());
    }

    private record Format(boolean bold, boolean italic, String color, int points, int before, int after) {
    }
}
