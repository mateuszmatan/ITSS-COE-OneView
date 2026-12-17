package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryMode;

public record AgileSettingsView(AgileSettings settings, DeliveryMode deliveryMode) {
}
