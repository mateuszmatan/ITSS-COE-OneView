package com.bbh.itss.coe.oneview.adapter.out.document;

import com.bbh.itss.coe.oneview.domain.agile.AgileReference;
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentReport;
import com.bbh.itss.coe.oneview.domain.agile.CategoryScore;
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;
import com.bbh.itss.coe.oneview.domain.agile.MaturityLevel;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.QuestionScore;
import com.bbh.itss.coe.oneview.domain.agile.ScoredComment;
import com.bbh.itss.coe.oneview.domain.agile.SupportTopicCount;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFFormulaEvaluator;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.CREATOR;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.FONT;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.HEADER;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.LIGHT;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.RULE;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.WHITE;
import static com.bbh.itss.coe.oneview.adapter.out.document.OfficeStyle.bytes;

final class ProcessedDataWorkbook {

    static final String MATRIX = "Matrix";
    static final String DICTIONARY = "Dictionary";
    static final String AREAS = "Areas pointed by team";
    static final String COMMENTS = "All comments";
    static final String PARTICIPATION = "Participation";
    static final String METRICS = "Metrics implementation";
    static final String NO_COMMENTS = "No comments";
    static final String SUPPORT_QUESTION =
            "Do you find any areas in which you/your team could use some support?";
    static final List<String> MATRIX_HEADER = List.of("CATEGORY", "AREA", "Non-Existent (0)", "Initial (1)",
            "Agile Processes in Place (2)", "Developing in an Agile Manner (3)", "Agile Applied (4)",
            "Lack of knowledge", "CURRENT LEVEL (0-4)", "Level", "% of unknown", "CATEGORY AVERAGE (0-4)",
            "Category level");
    static final int MATRIX_HEADER_ROW = 11;
    private static final String DONT_KNOW = "I don't know";
    private static final int[] MATRIX_WIDTHS = {34, 52, 12, 12, 14, 16, 12, 12, 14, 14, 12, 16, 16};
    private static final int[] DICTIONARY_WIDTHS = {26, 36, 40, 40, 40, 40, 40, 12};
    private static final int[] AREAS_WIDTHS = {34, 90, 18};
    private static final int[] COMMENTS_WIDTHS = {36, 110};
    private static final int[] PARTICIPATION_WIDTHS = {30, 20};
    private static final int[] METRICS_WIDTHS = {26, 8, 40, 14, 70, 18, 14};
    private static final List<String> METRICS_HEADER = List.of("Group", "ID", "Metric", "Status",
            "Evidence (links)", "Current value", "Last update");
    private static final int COUNT_COLUMN = 2;
    private static final int AVERAGE_COLUMN = 8;
    private static final int LABEL_COLUMN = 9;
    private static final int UNKNOWN_COLUMN = 10;
    private static final int CATEGORY_AVERAGE_COLUMN = 11;
    private static final int CATEGORY_LABEL_COLUMN = 12;
    private static final int LEVELS_ROW = 4;
    private static final int CHARACTER_WIDTH = 256;
    private static final short TITLE_POINTS = 12;
    private static final double PERCENT = 100.0;

    private final AssessmentReport report;
    private XSSFWorkbook workbook;
    private XSSFCellStyle header;
    private XSSFCellStyle wrapped;
    private XSSFCellStyle percent;
    private XSSFCellStyle number;
    private XSSFCellStyle title;
    private XSSFCellStyle group;

    ProcessedDataWorkbook(AssessmentReport report) {
        this.report = report;
    }

    byte[] write() throws IOException {
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook = book;
            styles();
            matrix();
            dictionary();
            areas();
            if (report.texts()) {
                comments();
            }
            participation();
            if (!report.metrics().empty()) {
                metrics();
            }
            XSSFFormulaEvaluator.evaluateAllFormulaCells(book);
            book.setForceFormulaRecalculation(true);
            book.getProperties().getCoreProperties().setCreator(CREATOR);
            book.getProperties().getCoreProperties().setTitle(report.fileName(DocumentKind.XLSX)
                    .replaceFirst("\\.xlsx$", ""));
            book.write(out);
            return out.toByteArray();
        }
    }

    private void styles() {
        XSSFFont white = workbook.createFont();
        white.setBold(true);
        white.setFontName(FONT);
        white.setColor(color(WHITE));
        header = workbook.createCellStyle();
        header.setFont(white);
        header.setFillForegroundColor(color(HEADER));
        header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        header.setWrapText(true);
        header.setVerticalAlignment(VerticalAlignment.CENTER);
        wrapped = workbook.createCellStyle();
        wrapped.setWrapText(true);
        wrapped.setVerticalAlignment(VerticalAlignment.TOP);
        percent = workbook.createCellStyle();
        percent.setDataFormat(workbook.createDataFormat().getFormat("0%"));
        number = workbook.createCellStyle();
        number.setDataFormat(workbook.createDataFormat().getFormat("0.00"));
        XSSFFont bold = workbook.createFont();
        bold.setBold(true);
        bold.setFontName(FONT);
        bold.setFontHeightInPoints(TITLE_POINTS);
        title = workbook.createCellStyle();
        title.setFont(bold);
        group = workbook.createCellStyle();
        group.setFillForegroundColor(color(LIGHT));
        group.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        group.setWrapText(true);
        group.setVerticalAlignment(VerticalAlignment.TOP);
        group.setBorderBottom(BorderStyle.THIN);
        group.setBottomBorderColor(color(RULE));
    }

    private void matrix() {
        MaturityScore score = report.score();
        Participation participation = report.participation();
        XSSFSheet sheet = sheet(MATRIX, MATRIX_WIDTHS);
        Row first = sheet.createRow(0);
        text(first, 0, "TEAM NAME:", title);
        text(first, 1, report.team(), title);
        text(first, 3, "General satisfaction with current way of working (1-5)", title);
        number(first, 4, score.satisfaction(), number);
        Row second = sheet.createRow(1);
        text(second, 0, "Responses:", null);
        number(second, 1, (double) score.responses(), null);
        text(second, 3, "Invited:", null);
        number(second, 4, participation.invited() == 0 ? null : (double) participation.invited(), null);
        Row third = sheet.createRow(2);
        text(third, 0, "Overall maturity (0-4):", null);
        number(third, 1, score.overall(), number);
        text(third, 2, report.overallLabel(), null);
        text(sheet.createRow(LEVELS_ROW), 0, "LEVELS OF MATURITY", title);
        for (MaturityLevel level : AgileReference.LEVELS) {
            Row row = sheet.createRow(LEVELS_ROW + 1 + level.level());
            number(row, 0, (double) level.level(), null);
            text(row, 1, level.name(), null);
            text(row, 2, level.description(), wrapped);
        }
        header(sheet.createRow(MATRIX_HEADER_ROW), MATRIX_HEADER);
        sheet.createFreezePane(0, MATRIX_HEADER_ROW + 1);
        int next = MATRIX_HEADER_ROW + 1;
        for (CategoryScore category : score.categories()) {
            if (!category.questions().isEmpty()) {
                next = category(sheet, next, category);
            }
        }
    }

    private int category(XSSFSheet sheet, int start, CategoryScore category) {
        int firstLine = start + 1;
        int lastLine = start + category.questions().size();
        int index = start;
        for (QuestionScore question : category.questions()) {
            Row row = sheet.createRow(index);
            int line = index + 1;
            if (index == start) {
                text(row, 0, category.category().name().toUpperCase(Locale.ROOT), group);
            }
            text(row, 1, question.question().title(), wrapped);
            for (int level = 0; level < question.counts().size(); level++) {
                number(row, COUNT_COLUMN + level, (double) question.counts().get(level), null);
            }
            formula(row, AVERAGE_COLUMN, "IFERROR((D" + line + "+2*E" + line + "+3*F" + line + "+4*G" + line
                    + ")/SUM(C" + line + ":G" + line + "),\"\")", number);
            formula(row, LABEL_COLUMN, levelFormula("I" + line, MaturityScale.QUESTION_LIMITS), null);
            formula(row, UNKNOWN_COLUMN, "IFERROR(H" + line + "/SUM(C" + line + ":H" + line + "),0)", percent);
            if (index == start) {
                formula(row, CATEGORY_AVERAGE_COLUMN, "IFERROR(AVERAGE(I" + firstLine + ":I" + lastLine + "),\"\")",
                        number);
                formula(row, CATEGORY_LABEL_COLUMN, levelFormula("L" + line, MaturityScale.CATEGORY_LIMITS), null);
            }
            index++;
        }
        return index;
    }

    static String levelFormula(String cell, List<Double> limits) {
        StringBuilder formula = new StringBuilder("IF(" + cell + "=\"\",\"" + MaturityScale.NOT_AVAILABLE + "\",");
        for (int level = 0; level < limits.size(); level++) {
            formula.append("IF(").append(cell).append('<').append(limits.get(level)).append(",\"")
                    .append(AgileReference.level(level).label()).append("\",");
        }
        formula.append('"').append(AgileReference.level(limits.size()).label()).append('"');
        formula.append(")".repeat(limits.size() + 1));
        return formula.toString();
    }

    private void dictionary() {
        XSSFSheet sheet = sheet(DICTIONARY, DICTIONARY_WIDTHS);
        header(sheet.createRow(0), List.of("CATEGORY", "AREA", "0", "1", "2", "3", "4", ""));
        int index = 1;
        for (CategoryScore category : report.score().categories()) {
            boolean first = true;
            for (QuestionScore question : category.questions()) {
                Row row = sheet.createRow(index++);
                if (first) {
                    text(row, 0, category.category().name().toUpperCase(Locale.ROOT), null);
                    first = false;
                }
                AgileQuestion asked = question.question();
                text(row, 1, asked.title(), null);
                for (int level = 0; level < asked.levels().size(); level++) {
                    text(row, 2 + level, asked.levels().get(level), wrapped);
                }
                text(row, 2 + AgileQuestion.LEVELS, DONT_KNOW, null);
            }
        }
    }

    private void areas() {
        XSSFSheet sheet = sheet(AREAS, AREAS_WIDTHS);
        header(sheet.createRow(0), List.of(SUPPORT_QUESTION, "Answer", "Share of respondents"));
        int index = 1;
        for (SupportTopicCount topic : report.score().supportTopics()) {
            if (topic.texts().isEmpty() || !report.texts()) {
                Row row = sheet.createRow(index++);
                text(row, 0, topic.name(), null);
                number(row, 2, topic.share(), percent);
                continue;
            }
            boolean first = true;
            for (String answer : topic.texts()) {
                Row row = sheet.createRow(index++);
                text(row, 1, answer, wrapped);
                if (first) {
                    text(row, 0, topic.name(), null);
                    number(row, 2, topic.share(), percent);
                    first = false;
                }
            }
        }
    }

    private void comments() {
        XSSFSheet sheet = sheet(COMMENTS, COMMENTS_WIDTHS);
        header(sheet.createRow(0), List.of("Section", "Comment"));
        List<ScoredComment> comments = report.score().comments();
        if (comments.isEmpty()) {
            text(sheet.createRow(1), 1, NO_COMMENTS, null);
            return;
        }
        int index = 1;
        for (ScoredComment comment : comments) {
            Row row = sheet.createRow(index++);
            text(row, 0, comment.category(), null);
            text(row, 1, comment.text(), wrapped);
        }
    }

    private void participation() {
        Participation participation = report.participation();
        XSSFSheet sheet = sheet(PARTICIPATION, PARTICIPATION_WIDTHS);
        header(sheet.createRow(0), List.of("Participation", "Value"));
        Row invited = sheet.createRow(1);
        text(invited, 0, "Invited", null);
        number(invited, 1, (double) participation.invited(), null);
        Row responded = sheet.createRow(2);
        text(responded, 0, "Responded", null);
        number(responded, 1, (double) participation.responded(), null);
        Row rate = sheet.createRow(3);
        text(rate, 0, "Response rate", null);
        if (participation.invited() == 0) {
            text(rate, 1, MaturityScale.NOT_AVAILABLE, null);
        } else {
            number(rate, 1, participation.share(), percent);
        }
        Row required = sheet.createRow(4);
        text(required, 0, "Required participation", null);
        number(required, 1, report.assessment().thresholdPercent() / PERCENT, percent);
        date(sheet.createRow(5), "Started on", report.startedOn());
        date(sheet.createRow(6), "Due on", report.assessment().dueOn());
        date(sheet.createRow(7), "Generated on", report.generatedOn());
    }

    private void metrics() {
        XSSFSheet sheet = sheet(METRICS, METRICS_WIDTHS);
        header(sheet.createRow(0), METRICS_HEADER);
        sheet.createFreezePane(0, 1);
        int index = 1;
        for (List<String> values : report.metrics().rows()) {
            Row row = sheet.createRow(index++);
            for (int column = 0; column < values.size(); column++) {
                text(row, column, values.get(column), column == 4 ? wrapped : null);
            }
        }
    }

    private XSSFSheet sheet(String name, int[] widths) {
        XSSFSheet sheet = workbook.createSheet(name);
        for (int column = 0; column < widths.length; column++) {
            sheet.setColumnWidth(column, widths[column] * CHARACTER_WIDTH);
        }
        return sheet;
    }

    private void header(Row row, List<String> titles) {
        for (int column = 0; column < titles.size(); column++) {
            text(row, column, titles.get(column), header);
        }
    }

    private void date(Row row, String label, LocalDate date) {
        text(row, 0, label, null);
        text(row, 1, date == null ? MaturityScale.NOT_AVAILABLE : date.toString(), null);
    }

    private static XSSFColor color(String rgb) {
        return new XSSFColor(bytes(rgb), null);
    }

    private static void text(Row row, int column, String value, XSSFCellStyle style) {
        if (value == null) {
            return;
        }
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }

    private static void number(Row row, int column, Double value, XSSFCellStyle style) {
        if (value == null || value.isNaN()) {
            return;
        }
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }

    private static void formula(Row row, int column, String formula, XSSFCellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellFormula(formula);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }
}
