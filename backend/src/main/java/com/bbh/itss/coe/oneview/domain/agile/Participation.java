package com.bbh.itss.coe.oneview.domain.agile;

public record Participation(int invited, int responded) {

    public static final Participation NONE = new Participation(0, 0);
    private static final int PERCENT = 100;

    public Double rate() {
        return invited == 0 ? null : MaturityScale.percent((double) responded / invited);
    }

    public double share() {
        return invited == 0 ? 0 : (double) responded / invited;
    }

    public boolean reached(int thresholdPercent) {
        return invited > 0 && (long) responded * PERCENT >= (long) thresholdPercent * invited;
    }

    public int needed(int thresholdPercent) {
        long required = ((long) thresholdPercent * invited + PERCENT - 1) / PERCENT;
        return (int) Math.max(0, required - responded);
    }
}
