package com.bbh.itss.coe.oneview.adapter.out.document;

import lombok.NoArgsConstructor;

import java.awt.Color;

import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
final class OfficeStyle {

    static final String CREATOR = "ITSS COE OneView";
    static final String FONT = "Calibri";
    static final String COACH_TO_COMPLETE = "[Coach to complete]";
    static final String DARK = "262626";
    static final String GREY = "595959";
    static final String MUTED = "7F7F7F";
    static final String HEADER = "404040";
    static final String LIGHT = "F2F2F2";
    static final String RULE = "BFBFBF";
    static final String WHITE = "FFFFFF";
    static final String DRAFT = "C00000";

    static Color color(String rgb) {
        return new Color(Integer.parseInt(rgb, 16));
    }

    static byte[] bytes(String rgb) {
        Color color = color(rgb);
        return new byte[]{(byte) color.getRed(), (byte) color.getGreen(), (byte) color.getBlue()};
    }
}
