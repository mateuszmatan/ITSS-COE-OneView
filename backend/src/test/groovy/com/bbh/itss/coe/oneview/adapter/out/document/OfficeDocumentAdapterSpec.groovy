package com.bbh.itss.coe.oneview.adapter.out.document

import com.bbh.itss.coe.oneview.domain.agile.AdxSample
import com.bbh.itss.coe.oneview.domain.agile.AssessmentReport
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.ReportSample
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.Sheet
import org.apache.poi.xddf.usermodel.chart.XDDFRadarChartData
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFShape
import org.apache.poi.xslf.usermodel.XSLFSlide
import org.apache.poi.xslf.usermodel.XSLFTable
import org.apache.poi.xslf.usermodel.XSLFTextShape
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import spock.lang.Shared
import spock.lang.Specification

import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.DOCX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.PPTX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.XLSX

class OfficeDocumentAdapterSpec extends Specification {

    static final List<String> CATEGORIES = ['Value Delivery', 'Adaptability & Responsiveness to Change',
                                            'Team Empowerment', 'Organizational & Leadership Support',
                                            'Technical Excellence', 'Continuous Improvements']

    @Shared
    OfficeDocumentAdapter adapter = new OfficeDocumentAdapter()
    @Shared
    AssessmentReport report = ReportSample.report()
    @Shared
    AssessmentReport withMetrics = ReportSample.report(metrics: ReportSample.METRICS)

    def "the workbook holds the processed data in the sheets of the mockup and nothing per respondent"() {
        when:
        def workbook = workbook(report)

        then:
        (0..<workbook.numberOfSheets).collect { workbook.getSheetName(it) } ==
                ['Matrix', 'Dictionary', 'Areas pointed by team', 'All comments', 'Participation']
        workbook.properties.coreProperties.creator == 'ITSS COE OneView'
        workbook.forceFormulaRecalculation
    }

    def "the matrix shows the team, the levels of maturity and the counts with formulas that score them"() {
        given:
        def matrix = workbook(report).getSheet('Matrix')

        expect:
        text(matrix, 0, 0) == 'TEAM NAME:'
        text(matrix, 0, 1) == 'ADX'
        MaturityScale.score(matrix.getRow(0).getCell(4).numericCellValue) == '3.52'
        matrix.getRow(1).getCell(1).numericCellValue == 21d
        matrix.getRow(1).getCell(4).numericCellValue == 25d
        MaturityScale.score(matrix.getRow(2).getCell(1).numericCellValue) == '2.23'
        text(matrix, 2, 2) == 'Defined'
        text(matrix, 4, 0) == 'LEVELS OF MATURITY'
        (5..9).collect { text(matrix, it, 1) } == ['NON-EXISTENT', 'JUST STARTED / initial',
                                                   'DEFINED / Agile process in place',
                                                   'MATURING / Developing in agile manner',
                                                   'SEASONED / Agile applied']
        matrix.getRow(11).collect { it.stringCellValue } == ProcessedDataWorkbook.MATRIX_HEADER
        matrix.paneInformation.horizontalSplitPosition == 12
        matrix.lastRowNum == 11 + 38

        and: 'the first area of Value Delivery'
        def first = matrix.getRow(12)
        first.getCell(0).stringCellValue == 'VALUE DELIVERY'
        first.getCell(1).stringCellValue == 'Business value measurement'
        (2..7).collect { first.getCell(it).numericCellValue as int }.sum() == 21
        first.getCell(8).cellType == CellType.FORMULA
        first.getCell(8).cellFormula == 'IFERROR((D13+2*E13+3*F13+4*G13)/SUM(C13:G13),"")'
        MaturityScale.score(first.getCell(8).numericCellValue) == '2.07'
        first.getCell(9).stringCellValue == 'Defined'
        MaturityScale.share(first.getCell(10).numericCellValue) == '29%'
        first.getCell(11).cellFormula == 'IFERROR(AVERAGE(I13:I18),"")'
        MaturityScale.score(first.getCell(11).numericCellValue) == '2.21'
        first.getCell(12).stringCellValue == 'Defined'

        and: 'Continuous Improvements starts in the last four rows'
        matrix.getRow(46).getCell(0).stringCellValue == 'CONTINUOUS IMPROVEMENTS'
        MaturityScale.score(matrix.getRow(46).getCell(11).numericCellValue) == '1.79'
        matrix.getRow(46).getCell(12).stringCellValue == 'Just started'
    }

    def "the label formulas use the limits of the questions and of the categories"() {
        expect:
        ProcessedDataWorkbook.levelFormula('I13', MaturityScale.QUESTION_LIMITS) ==
                'IF(I13="","n/a",IF(I13<0.6,"Non-existent",IF(I13<1.6,"Just started",IF(I13<2.6,"Defined",' +
                'IF(I13<3.6,"Maturing","Seasoned")))))'
        ProcessedDataWorkbook.levelFormula('L13', MaturityScale.CATEGORY_LIMITS) ==
                'IF(L13="","n/a",IF(L13<0.8,"Non-existent",IF(L13<1.8,"Just started",IF(L13<2.8,"Defined",' +
                'IF(L13<3.8,"Maturing","Seasoned")))))'
    }

    def "the dictionary lists the level texts of every area and the support and comments are anonymous lists"() {
        given:
        def workbook = workbook(report)
        def dictionary = workbook.getSheet('Dictionary')
        def areas = workbook.getSheet('Areas pointed by team')
        def comments = workbook.getSheet('All comments')

        expect:
        dictionary.getRow(0).collect { it.stringCellValue } == ['CATEGORY', 'AREA', '0', '1', '2', '3', '4', '']
        dictionary.lastRowNum == 38
        text(dictionary, 1, 0) == 'VALUE DELIVERY'
        (2..7).collect { text(dictionary, 1, it) } == ['Not at all', 'Rarely', 'Sometimes', 'Mostly', 'Always',
                                                       "I don't know"]

        and:
        areas.getRow(0).collect { it.stringCellValue } ==
                [ProcessedDataWorkbook.SUPPORT_QUESTION, 'Answer', 'Share of respondents']
        text(areas, 1, 0) == 'No/Not sure'
        areas.getRow(1).getCell(1) == null
        MaturityScale.share(areas.getRow(1).getCell(2).numericCellValue) == '38%'
        text(areas, 2, 0) == 'Requirements gathering and refinement'
        text(areas, 2, 1) == 'Business side communication (purpose, goals, feedback)'
        areas.lastRowNum == 1 + 5 + 3 + 3 + 2 + 2 + 2 + 1

        and:
        comments.getRow(0).collect { it.stringCellValue } == ['Section', 'Comment']
        (1..3).collect { text(comments, it, 0) } == ['Value Delivery', 'Organizational & Leadership Support',
                                                     'Technical Excellence']
        text(comments, 2, 1) == '39. test env issue'
    }

    def "a workbook for a reader without the review permission has no comment sheet and no free text of the support question"() {
        given:
        def workbook = workbook(ReportSample.report(texts: false))
        def areas = workbook.getSheet('Areas pointed by team')

        expect:
        workbook.getSheet('All comments') == null
        areas.lastRowNum == 8
        (1..8).every { areas.getRow(it).getCell(1) == null }
        text(areas, 2, 0) == 'Requirements gathering and refinement'
        MaturityScale.share(areas.getRow(2).getCell(2).numericCellValue) == '24%'
    }

    def "participation is summed up without naming anybody"() {
        given:
        def participation = workbook(report).getSheet('Participation')

        expect:
        (1..7).collect { text(participation, it, 0) } == ['Invited', 'Responded', 'Response rate',
                                                          'Required participation', 'Started on', 'Due on',
                                                          'Generated on']
        participation.getRow(1).getCell(1).numericCellValue == 25d
        participation.getRow(2).getCell(1).numericCellValue == 21d
        participation.getRow(3).getCell(1).numericCellValue == 0.84d
        participation.getRow(4).getCell(1).numericCellValue == 0.7d
        (5..7).collect { text(participation, it, 1) } == ['2026-11-30', '2026-12-20', '2026-12-16']
    }

    def "without comments the sheet says so and without invitations the rate is not available"() {
        given:
        def quiet = ReportSample.report(score: MaturityScore.of(AdxSample.questionnaire(), []),
                participation: Participation.NONE)

        when:
        def workbook = workbook(quiet)

        then:
        text(workbook.getSheet('All comments'), 1, 1) == 'No comments'
        text(workbook.getSheet('Participation'), 3, 1) == 'n/a'
        text(workbook.getSheet('Matrix'), 2, 2) == 'n/a'
        workbook.getSheet('Matrix').getRow(12).getCell(9).stringCellValue == 'n/a'
        workbook.getSheet('Matrix').getRow(12).getCell(12).stringCellValue == 'n/a'
    }

    def "linked metrics get a sheet of their own"() {
        when:
        def metrics = workbook(withMetrics).getSheet('Metrics implementation')

        then:
        metrics.getRow(0).collect { it.stringCellValue } == ['Group', 'ID', 'Metric', 'Status', 'Evidence (links)',
                                                             'Current value', 'Last update']
        metrics.lastRowNum == 2
        metrics.getRow(1).collect { it.stringCellValue } == ReportSample.METRICS.rows()[0]
        metrics.paneInformation.horizontalSplitPosition == 1
        metrics.workbook.getSheetIndex(metrics) == metrics.workbook.numberOfSheets - 1
        metrics.workbook.getSheetName(metrics.workbook.numberOfSheets - 2) == 'Participation'
    }

    def "the summary brief is a draft with the analysis, the category table and room for the coach"() {
        when:
        byte[] brief = adapter.render(DOCX, report)
        def document = new XWPFDocument(new ByteArrayInputStream(brief))
        def paragraphs = document.paragraphs*.text.findAll { it }
        def cells = document.tables.collect { table -> table.rows.collect { row -> row.tableCells*.text } }
        String title = document.properties.coreProperties.title

        then:
        paragraphs[0] == 'ADX summary brief'
        paragraphs[1] == 'DRAFT - generated automatically, needs coach review'
        paragraphs[2] == 'Generated from the survey results on 2026-12-16.'
        paragraphs[3] == 'Responses: 21 of 25 invited (84%)'
        paragraphs[4] == 'Overview'
        paragraphs[5] == report.analysis().overview()
        paragraphs.containsAll(['General satisfaction:', report.analysis().satisfaction(), report.analysis().support(),
                                'Strengths', report.analysis().strengths(), report.analysis().uncertainty(),
                                'Low hanging fruits:', 'The highest needs:', 'Category results', 'Coach observations',
                                SummaryBrief.OBSERVATIONS_PLACEHOLDER])
        report.analysis().highestNeeds().every { paragraphs.contains('•  ' + it) }
        !paragraphs.contains('Metrics implementation')

        and:
        cells.size() == 1
        cells[0] == [['Category', 'Average (0-4)', 'Level', "I don't know"],
                                                      ['Value Delivery', '2.21', 'Defined', '31%'],
                                                      ['Adaptability & Responsiveness to Change', '2.55', 'Defined', '7%'],
                                                      ['Team Empowerment', '2.54', 'Defined', '15%'],
                                                      ['Organizational & Leadership Support', '2.22', 'Defined', '22%'],
                                                      ['Technical Excellence', '2.09', 'Defined', '21%'],
                                                      ['Continuous Improvements', '1.79', 'Just started', '21%']]
        part(brief, 'word/document.xml').contains('<w:pgSz w:w="11906" w:h="16838"/>')
        title == 'ADX summary brief - DRAFT'
    }

    def "the summary brief lists the linked metrics and asks the coach for the fruits when there are none"() {
        given:
        def empty = ReportSample.report(score: MaturityScore.of(AdxSample.questionnaire(), []),
                participation: Participation.NONE,
                metrics: ReportSample.METRICS)

        when:
        def paragraphs = new XWPFDocument(new ByteArrayInputStream(adapter.render(DOCX, empty))).paragraphs*.text

        then:
        paragraphs.contains('Responses: 0')
        paragraphs.contains('[Coach to complete]')
        paragraphs.contains('Metrics implementation')
        paragraphs.contains('•  Code Review Time - implemented (current: 4.5 h); evidence: Review board, Jira')
        paragraphs.indexOf('The highest needs:') < paragraphs.indexOf('Metrics implementation')
        paragraphs.indexOf('Metrics implementation') < paragraphs.indexOf('Category results')
    }

    def "the draft deck has the slides of the mockup, each marked as a draft"() {
        when:
        def deck = deck(report)
        def titles = deck.slides.collect { texts(it)[0] }

        then:
        deck.pageSize.width == 960
        deck.pageSize.height == 540
        titles == ['[ADX] Agile maturity report', 'Research method', 'ADX Agile Maturity - Executive Summary',
                   'Key Challenges & Needs', 'Recommendations for Improvement', 'Leadership Requests & Next Steps',
                   'Appendix - results per area (1/2)', 'Appendix - results per area (2/2)']
        deck.slides.every { texts(it).contains(AssessmentReport.DRAFT) }
        texts(deck.slides[0]).contains('Prepared for: Agile Core Team  |  2026-12-16')
        texts(deck.slides[1]).containsAll(['84%', 'survey response ratio', '(21 responses / 25 invited)', 'Surveys',
                                           '2026-11-30 - 2026-12-16'])
        texts(deck.slides[2]).containsAll(['Overall Maturity: Defined (2.23)', 'Strengths', 'Key Gaps',
                                           'Work progress synchronization', 'Work in progress limits (1.29)'])
        texts(deck.slides[3]).containsAll(report.analysis().challenges()*.title())
        texts(deck.slides[3]).contains('Requirements gathering and refinement - 24%')
        texts(deck.slides[4]).containsAll(['Action Suggestions', 'Low hanging fruits', 'Highest needs',
                                           'Coach focus areas [to complete]'] + report.analysis().recommendations())
        texts(deck.slides[5]).contains('Expected outcomes: [Coach to complete]')
        deck.properties.coreProperties.creator == 'ITSS COE OneView'
    }

    def "the executive summary carries a radar chart of the category averages"() {
        when:
        def charts = deck(report).charts

        then:
        charts.size() == 1
        def radar = charts[0].chartSeries[0] as XDDFRadarChartData
        def series = radar.getSeries(0)
        (0..<series.categoryData.pointCount).collect { series.categoryData.getPointAt(it) } == CATEGORIES
        (0..<series.valuesData.pointCount).collect { series.valuesData.getPointAt(it) } ==
                [2.21d, 2.55d, 2.54d, 2.22d, 2.09d, 1.79d]
    }

    def "the appendix splits the results of the 38 areas over two tables and metrics get a slide of their own"() {
        when:
        def deck = deck(withMetrics)
        def tables = deck.slides.collect { slide -> slide.shapes.findAll { it instanceof XSLFTable } }.flatten()

        then:
        deck.slides.size() == 9
        texts(deck.slides[5])[0] == 'Leadership Requests & Next Steps'
        texts(deck.slides[7])[0] == 'Appendix - results per area (1/2)'
        texts(deck.slides[6])[0] == 'Metrics implementation'
        tables.size() == 3
        rows(tables[0]) == [DraftReportDeck.METRICS_HEADER] + ReportSample.METRICS.groups()
        rows(tables[1]).size() == 20
        rows(tables[1])[0] == DraftReportDeck.APPENDIX_HEADER
        rows(tables[1])[1] == ['Value Delivery', 'Business value measurement', '2.07', 'Defined', '29%']
        rows(tables[2]).size() == 20
        rows(tables[2])[19][0] == 'Continuous Improvements'
    }

    private XSSFWorkbook workbook(AssessmentReport subject) {
        new XSSFWorkbook(new ByteArrayInputStream(adapter.render(XLSX, subject)))
    }

    private XMLSlideShow deck(AssessmentReport subject) {
        new XMLSlideShow(new ByteArrayInputStream(adapter.render(PPTX, subject)))
    }

    private static String part(byte[] packaged, String name) {
        new ZipInputStream(new ByteArrayInputStream(packaged)).withCloseable { ZipInputStream zip ->
            for (ZipEntry entry = zip.nextEntry; entry != null; entry = zip.nextEntry) {
                if (entry.name == name) {
                    return new String(zip.readAllBytes(), 'UTF-8')
                }
            }
            null
        }
    }

    private static String text(Sheet sheet, int row, int column) {
        Row line = sheet.getRow(row)
        line?.getCell(column)?.stringCellValue
    }

    private static List<String> texts(XSLFSlide slide) {
        slide.shapes.findAll { XSLFShape shape -> shape instanceof XSLFTextShape }
                .collectMany { XSLFTextShape shape -> shape.textParagraphs*.text }
                .findAll { it }
    }

    private static List<List<String>> rows(XSLFTable table) {
        table.rows.collect { row -> row.cells.collect { it.text } }
    }
}
