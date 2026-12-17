package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.Instant

import static java.nio.charset.StandardCharsets.US_ASCII

class ReportUploadSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final byte[] PDF = '%PDF-1.7 final report'.getBytes(US_ASCII)
    static final byte[] ZIP = [0x50, 0x4B, 0x03, 0x04, 0x14, 0x00] as byte[]

    def "an upload of #name is kept as #type with its size, note and uploader"() {
        given:
        def upload = new ReportUpload(name, content, '  Agreed with the team  ')

        when:
        def report = upload.checked(7L, ' Coach@BBH.com ', NOW)

        then:
        report == new UploadedReport(null, 7L, stored, type, content.length, 'Agreed with the team', 'coach@bbh.com',
                NOW)

        where:
        name                                  | content || stored                  | type
        'Final report.pdf'                    | PDF     || 'Final report.pdf'      | 'application/pdf'
        'C:\\Users\\coach\\Final report.PPTX' | ZIP     || 'Final report.PPTX'     | ReportDocument.PPTX
        '/home/coach/brief.docx'              | ZIP     || 'brief.docx'            | ReportDocument.DOCX
        ' scores\t.xlsx '                     | ZIP     || 'scores.xlsx'           | ReportDocument.XLSX
    }

    def "the file of the report is refused when #reason"() {
        when:
        new ReportUpload(name, content, null).checked(7L, 'coach@bbh.com', NOW)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('file', message)]

        where:
        reason                       | name                        | content                                       || message
        'there is none'              | null                        | null                                          || 'choose the file of the final report'
        'it is empty'                | 'report.pdf'                | new byte[0]                                   || 'choose the file of the final report'
        'it is larger than 20 MB'    | 'report.pdf'                | new byte[(ReportUpload.MAX_SIZE + 1) as int]|| 'is too large: a final report may take at most 20 MB'
        'it has another type'        | 'report.txt'                | PDF                                           || 'upload a PDF, PPTX, DOCX or XLSX file'
        'it has no name'             | null                        | PDF                                           || 'upload a PDF, PPTX, DOCX or XLSX file'
        'its content is no PDF'      | 'report.pdf'                | ZIP                                           || 'is not a PDF file'
        'its content is no package'  | 'report.pptx'               | PDF                                           || 'is not a PPTX file'
        'its name is too long'       | 'r' * 252 + '.pdf'          | PDF                                           || 'has a name that is too long: it may take at most 255 bytes'
    }

    def "a file of exactly 20 MB is taken"() {
        given:
        byte[] content = new byte[ReportUpload.MAX_SIZE as int]
        System.arraycopy(PDF, 0, content, 0, PDF.length)

        expect:
        new ReportUpload('large.pdf', content, null).checked(7L, 'coach@bbh.com', NOW).size() == ReportUpload.MAX_SIZE
    }

    def "a note longer than 2000 bytes is refused"() {
        when:
        new ReportUpload('report.pdf', PDF, 'n' * 2001).checked(7L, 'coach@bbh.com', NOW)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('note', 'is too long: it may take at most 2000 bytes')]
    }

    def "the type of a file is told by its extension and its first bytes"() {
        expect:
        ReportFileType.of(name) == Optional.ofNullable(type)
        type == null || type.holds(content) == holds

        where:
        name          | content           || type                 | holds
        'a.pdf'       | PDF               || ReportFileType.PDF   | true
        'a.Pdf'       | ZIP               || ReportFileType.PDF   | false
        'a.xlsx'      | ZIP               || ReportFileType.XLSX  | true
        'a.docx'      | [0x50] as byte[]  || ReportFileType.DOCX  | false
        'a.pptx'      | null              || ReportFileType.PPTX  | false
        'a.doc'       | ZIP               || null                 | false
        null          | ZIP               || null                 | false
    }

    def "the newest report comes first and reports of the same instant by their id"() {
        given:
        def older = new UploadedReport(1L, 7L, 'a.pdf', 'application/pdf', 1, null, 'coach@bbh.com', NOW)
        def newer = new UploadedReport(2L, 7L, 'b.pdf', 'application/pdf', 1, null, 'coach@bbh.com', NOW.plusSeconds(5))
        def sameInstant = new UploadedReport(3L, 7L, 'c.pdf', 'application/pdf', 1, null, 'coach@bbh.com', NOW)

        expect:
        [older, newer, sameInstant].sort(false, UploadedReport.NEWEST_FIRST) == [newer, sameInstant, older]
    }
}
