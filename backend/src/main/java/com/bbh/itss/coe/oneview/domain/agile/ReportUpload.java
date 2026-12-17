package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.Text;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.apache.commons.lang3.StringUtils.trimToNull;

public record ReportUpload(String fileName, byte[] content, String note) {

    public static final long MAX_SIZE = 20L * 1024 * 1024;
    public static final int MAX_FILE_NAME = 255;
    public static final int MAX_NOTE = 2000;
    public static final String FILE = "file";
    public static final String CHOOSE_FILE = "choose the file of the final report";
    public static final String TOO_LARGE = "is too large: a final report may take at most 20 MB";
    public static final String WRONG_TYPE = "upload a PDF, PPTX, DOCX or XLSX file";
    public static final String NAME_TOO_LONG = "has a name that is too long: it may take at most 255 bytes";
    private static final Pattern FOLDERS = Pattern.compile("^.*[/\\\\]");
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");

    public ReportUpload {
        fileName = fileName == null ? null
                : trimToNull(CONTROL.matcher(FOLDERS.matcher(fileName).replaceAll("")).replaceAll(""));
        note = trimToNull(note);
    }

    public UploadedReport checked(long assessmentId, String uploadedBy, Instant now) {
        ValidationProblems problems = new ValidationProblems();
        Optional<ReportFileType> type = ReportFileType.of(fileName);
        if (content == null || content.length == 0) {
            problems.add(FILE, CHOOSE_FILE);
        } else if (content.length > MAX_SIZE) {
            problems.add(FILE, TOO_LARGE);
        } else if (type.isEmpty()) {
            problems.add(FILE, WRONG_TYPE);
        } else if (!type.get().holds(content)) {
            problems.add(FILE, "is not a " + type.get().name() + " file");
        } else if (Text.bytes(fileName) > MAX_FILE_NAME) {
            problems.add(FILE, NAME_TOO_LONG);
        }
        problems.fits("note", note, MAX_NOTE).throwIfAny();
        return new UploadedReport(null, assessmentId, fileName, type.orElseThrow().contentType(), content.length,
                note, EmailAddress.normalised(uploadedBy), now);
    }
}
