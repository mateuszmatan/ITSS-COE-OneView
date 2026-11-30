package com.bbh.itss.coe.oneview.application.automation;

/** Whether OneView reached a system as its generic user, in words an administrator can act on. */
public record ConnectionCheck(boolean ok, String message) {
}
